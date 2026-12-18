package com.example.data

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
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
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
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

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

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
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        return PeerConnectionFactory.builder()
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
            am.mode = AudioManager.MODE_IN_COMMUNICATION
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
                    am.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enabled
            }
            _isSpeakerOn.value = enabled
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
                    val vt = stream?.videoTracks?.firstOrNull()
                    if (vt != null) _remoteVideoTrack.value = vt
                }
                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(dataChannel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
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
        }
        val aSource = pcf.createAudioSource(audioConstraints)
        val aTrack = pcf.createAudioTrack("berry_audio_0", aSource).apply { setEnabled(true) }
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
            _localVideoTrack.value = vTrack
            _isCameraEnabled.value = true
            pc.addTrack(vTrack, listOf("berry_stream"))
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
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideo.toString()))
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

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        localAudioTrack?.setEnabled(!next)
    }

    fun toggleSpeaker() {
        applySpeaker(!_isSpeakerOn.value)
    }

    fun toggleCamera() {
        val track = _localVideoTrack.value ?: return
        val next = !_isCameraEnabled.value
        _isCameraEnabled.value = next
        track.setEnabled(next)
    }

    fun switchCamera() {
        runCatching { videoCapturer?.switchCamera(null) }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        pendingRemoteCandidates.clear()
        _remoteVideoTrack.value = null
        _localVideoTrack.value = null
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
        runCatching { eglBase.release() }
        if (audioConfigured) {
            audioManager?.let { am ->
                runCatching {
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
