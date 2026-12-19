package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.os.Build
import com.example.model.IceCandidateDoc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.RtpTransceiver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

class WebRtcCallManager(private val appContext: Context) {

    companion object {
        private val factoryInitialized = AtomicBoolean(false)
        private val STUN_SERVERS = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302",
        )
    }

    val eglBase: EglBase = EglBase.create()

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeaker: Boolean = false
    private var audioConfigured = false
    private var audioFocusRequest: AudioFocusRequest? = null

    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSender: RtpSender? = null

    // Screen share resources
    private var screenCapturer: VideoCapturer? = null
    private var screenTextureHelper: SurfaceTextureHelper? = null
    private var screenVideoSource: VideoSource? = null
    private var screenVideoTrack: VideoTrack? = null
    private var savedCameraTrack: VideoTrack? = null

    private val pendingRemoteCandidates = CopyOnWriteArrayList<IceCandidate>()
    private val remoteDescriptionSet = AtomicBoolean(false)
    private val released = AtomicBoolean(false)

    private val _connectionState = MutableStateFlow("Connecting…")
    val connectionState: StateFlow<String> = _connectionState.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(false)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _isScreenSharing = MutableStateFlow(false)
    val isScreenSharing: StateFlow<Boolean> = _isScreenSharing.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private fun ensureFactory(): PeerConnectionFactory {
        factory?.let { return it }
        if (factoryInitialized.compareAndSet(false, true)) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions(),
            )
        }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val adm = JavaAudioDeviceModule.builder(appContext)
            .setAudioAttributes(audioAttrs)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .setUseStereoInput(false)
            .setUseStereoOutput(false)
            .createAudioDeviceModule()
        audioDeviceModule = adm

        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        return PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
            .also { factory = it }
    }

    private fun setupAudio(speakerDefault: Boolean) {
        val am = audioManager ?: return
        if (!audioConfigured) {
            previousAudioMode = am.mode
            @Suppress("DEPRECATION")
            previousSpeaker = am.isSpeakerphoneOn
            audioConfigured = true
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                )
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isMicrophoneMute = false
            applySpeaker(speakerDefault)
        }
    }

    private fun applySpeaker(enabled: Boolean) {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    val speaker = am.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speaker != null) am.setCommunicationDevice(speaker)
                } else {
                    val earpiece = am.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                    if (earpiece != null) {
                        am.setCommunicationDevice(earpiece)
                    } else {
                        am.clearCommunicationDevice()
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enabled
            }
            _isSpeakerOn.value = enabled
        }
    }

    private fun handleRemoteMediaTrack(track: org.webrtc.MediaStreamTrack?) {
        when (track) {
            is AudioTrack -> {
                runCatching {
                    track.setEnabled(true)
                    track.setVolume(1.0)
                }
            }
            is VideoTrack -> {
                runCatching { track.setEnabled(true) }
                _remoteVideoTrack.value = track
            }
        }
    }

    private fun createPeerConnection(
        isVideo: Boolean,
        onIceCandidate: (candidate: String, sdpMid: String, sdpMLineIndex: Int) -> Unit,
        onError: (String) -> Unit,
    ): PeerConnection? {
        val pcf = runCatching { ensureFactory() }.getOrElse {
            onError("Could not initialize call engine: ${it.message}")
            return null
        }

        val iceServers = STUN_SERVERS.map {
            PeerConnection.IceServer.builder(it).createIceServer()
        }
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = pcf.createPeerConnection(
            config,
            object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    _connectionState.value = when (newState) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> "Connected"
                        PeerConnection.IceConnectionState.CHECKING -> "Connecting…"
                        PeerConnection.IceConnectionState.DISCONNECTED -> "Reconnecting…"
                        PeerConnection.IceConnectionState.FAILED -> "Connection failed"
                        PeerConnection.IceConnectionState.CLOSED -> "Call ended"
                        else -> "Connecting…"
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !released.get()) {
                        onIceCandidate(candidate.sdp, candidate.sdpMid.orEmpty(), candidate.sdpMLineIndex)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onAddStream(stream: MediaStream?) {
                    stream?.audioTracks?.forEach { handleRemoteMediaTrack(it) }
                    stream?.videoTracks?.firstOrNull()?.let { handleRemoteMediaTrack(it) }
                }

                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(dataChannel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    handleRemoteMediaTrack(receiver?.track())
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    handleRemoteMediaTrack(transceiver?.receiver?.track())
                }
            },
        ) ?: run {
            onError("Could not start peer connection.")
            return null
        }

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
        }
        val aSource = pcf.createAudioSource(audioConstraints)
        val aTrack = pcf.createAudioTrack("berry_audio_0", aSource).apply {
            setEnabled(true)
            setVolume(1.0)
        }
        audioSource = aSource
        localAudioTrack = aTrack
        pc.addTrack(aTrack, listOf("berry_stream"))

        if (isVideo) {
            attachCameraTrack(pcf, pc)
        } else {
            _isCameraEnabled.value = false
        }

        peerConnection = pc
        return pc
    }

    private fun attachCameraTrack(pcf: PeerConnectionFactory, pc: PeerConnection) {
        val capturer = createCameraCapturer() ?: return
        runCatching {
            val helper = SurfaceTextureHelper.create("BerryCaptureThread", eglBase.eglBaseContext)
            val vSource = pcf.createVideoSource(capturer.isScreencast)
            capturer.initialize(helper, appContext, vSource.capturerObserver)
            capturer.startCapture(640, 480, 24)
            val vTrack = pcf.createVideoTrack("berry_video_0", vSource).apply { setEnabled(true) }
            surfaceTextureHelper = helper
            videoSource = vSource
            videoCapturer = capturer
            savedCameraTrack = vTrack
            _localVideoTrack.value = vTrack
            _isCameraEnabled.value = true
            videoSender = pc.addTrack(vTrack, listOf("berry_stream"))
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator: CameraEnumerator = if (Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(true)
        }
        val devices = runCatching { enumerator.deviceNames }.getOrNull().orEmpty()
        val front = devices.firstOrNull { enumerator.isFrontFacing(it) }
        val chosen = front ?: devices.firstOrNull() ?: return null
        return runCatching { enumerator.createCapturer(chosen, null) as? CameraVideoCapturer }.getOrNull()
    }

    private fun mediaConstraints(isVideo: Boolean) = MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        if (!isVideo) {
            optional.add(MediaConstraints.KeyValuePair("DtlsSrtpKeyAgreement", "true"))
        }
    }

    fun startAsCaller(
        isVideo: Boolean,
        onOfferReady: (String) -> Unit,
        onIceCandidate: (candidate: String, sdpMid: String, sdpMLineIndex: Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (released.get()) return
        setupAudio(speakerDefault = isVideo)
        val pc = createPeerConnection(isVideo, onIceCandidate, onError) ?: return
        pc.createOffer(
            object : SimpleSdpObserver() {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (sdp == null || released.get()) return
                    pc.setLocalDescription(
                        object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                if (!released.get()) onOfferReady(sdp.description)
                            }
                            override fun onSetFailure(error: String?) {
                                onError("Failed to prepare call offer.")
                            }
                        },
                        sdp,
                    )
                }
                override fun onCreateFailure(error: String?) {
                    onError("Failed to create call offer.")
                }
            },
            mediaConstraints(isVideo),
        )
    }

    fun startAsCallee(
        isVideo: Boolean,
        offerSdp: String,
        onAnswerReady: (String) -> Unit,
        onIceCandidate: (candidate: String, sdpMid: String, sdpMLineIndex: Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (released.get()) return
        setupAudio(speakerDefault = isVideo)
        val pc = createPeerConnection(isVideo, onIceCandidate, onError) ?: return
        val remote = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(
            object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    remoteDescriptionSet.set(true)
                    drainPendingCandidates()
                    pc.createAnswer(
                        object : SimpleSdpObserver() {
                            override fun onCreateSuccess(sdp: SessionDescription?) {
                                if (sdp == null || released.get()) return
                                pc.setLocalDescription(
                                    object : SimpleSdpObserver() {
                                        override fun onSetSuccess() {
                                            if (!released.get()) onAnswerReady(sdp.description)
                                        }
                                        override fun onSetFailure(error: String?) {
                                            onError("Failed to prepare call answer.")
                                        }
                                    },
                                    sdp,
                                )
                            }
                            override fun onCreateFailure(error: String?) {
                                onError("Failed to create call answer.")
                            }
                        },
                        mediaConstraints(isVideo),
                    )
                }
                override fun onSetFailure(error: String?) {
                    onError("Failed to join call.")
                }
            },
            remote,
        )
    }

    fun setRemoteAnswer(answerSdp: String) {
        if (released.get() || remoteDescriptionSet.get()) return
        val pc = peerConnection ?: return
        val remote = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(
            object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    remoteDescriptionSet.set(true)
                    drainPendingCandidates()
                }
            },
            remote,
        )
    }

    fun addRemoteIceCandidate(doc: IceCandidateDoc) {
        if (released.get() || doc.candidate.isBlank()) return
        val ice = IceCandidate(doc.sdpMid, doc.sdpMLineIndex, doc.candidate)
        if (remoteDescriptionSet.get()) {
            runCatching { peerConnection?.addIceCandidate(ice) }
        } else {
            pendingRemoteCandidates.add(ice)
        }
    }

    private fun drainPendingCandidates() {
        val pc = peerConnection ?: return
        val copy = pendingRemoteCandidates.toList()
        pendingRemoteCandidates.clear()
        copy.forEach { runCatching { pc.addIceCandidate(it) } }
    }

    fun startScreenShare(projectionData: Intent, onError: (String) -> Unit = {}) {
        if (released.get() || _isScreenSharing.value) return
        val pcf = factory ?: return
        val pc = peerConnection ?: return
        runCatching {
            ScreenShareService.start(appContext)
            val helper = SurfaceTextureHelper.create("BerryScreenShareThread", eglBase.eglBaseContext)
            val capturer = ScreenCapturerAndroid(
                projectionData,
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopScreenShare()
                    }
                },
            )
            val source = pcf.createVideoSource(true)
            capturer.initialize(helper, appContext, source.capturerObserver)
            val dm = appContext.resources.displayMetrics
            val width = (dm.widthPixels.coerceAtMost(720) / 2) * 2
            val height = (dm.heightPixels.coerceAtMost(1280) / 2) * 2
            capturer.startCapture(width.coerceAtLeast(360), height.coerceAtLeast(640), 15)

            val track = pcf.createVideoTrack("berry_screen_0", source).apply { setEnabled(true) }
            screenTextureHelper = helper
            screenCapturer = capturer
            screenVideoSource = source
            screenVideoTrack = track

            if (videoSender != null) {
                savedCameraTrack = _localVideoTrack.value
                videoSender?.setTrack(track, false)
            } else {
                videoSender = pc.addTrack(track, listOf("berry_stream"))
            }
            _localVideoTrack.value = track
            _isScreenSharing.value = true
        }.onFailure { err ->
            stopScreenShare()
            onError(err.message ?: "Could not start screen sharing.")
        }
    }

    fun stopScreenShare() {
        val wasSharing = _isScreenSharing.value
        _isScreenSharing.value = false
        runCatching { screenCapturer?.stopCapture() }
        runCatching { screenCapturer?.dispose() }
        screenCapturer = null
        runCatching { screenTextureHelper?.dispose() }
        screenTextureHelper = null
        runCatching { screenVideoSource?.dispose() }
        screenVideoSource = null
        screenVideoTrack = null
        ScreenShareService.stop(appContext)

        if (wasSharing && !released.get()) {
            val restoreTrack = savedCameraTrack
            if (restoreTrack != null) {
                runCatching {
                    videoSender?.setTrack(restoreTrack, false)
                    _localVideoTrack.value = restoreTrack
                }
            } else {
                _localVideoTrack.value = null
            }
        }
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        localAudioTrack?.setEnabled(!next)
        audioDeviceModule?.setMicrophoneMute(next)
    }

    fun toggleSpeaker() {
        applySpeaker(!_isSpeakerOn.value)
    }

    fun toggleCamera() {
        if (_isScreenSharing.value) return
        val track = _localVideoTrack.value ?: return
        val next = !_isCameraEnabled.value
        _isCameraEnabled.value = next
        track.setEnabled(next)
    }

    fun switchCamera() {
        if (_isScreenSharing.value) return
        runCatching { videoCapturer?.switchCamera(null) }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        stopScreenShare()
        pendingRemoteCandidates.clear()
        _remoteVideoTrack.value = null
        _localVideoTrack.value = null
        savedCameraTrack = null
        videoSender = null
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        localAudioTrack = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        runCatching { factory?.dispose() }
        factory = null
        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null
        runCatching { eglBase.release() }
        if (audioConfigured) {
            audioManager?.let { am ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                        audioFocusRequest = null
                    } else {
                        @Suppress("DEPRECATION")
                        am.abandonAudioFocus(null)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        am.clearCommunicationDevice()
                    } else {
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = previousSpeaker
                    }
                    am.mode = previousAudioMode
                }
            }
            audioConfigured = false
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
