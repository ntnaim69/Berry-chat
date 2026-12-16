package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import com.example.model.EncodedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object MediaCodecHelper {
    const val MAX_AVATAR_BASE64_CHARS = 110_000
    const val MAX_CHAT_IMAGE_BASE64_CHARS = 340_000
    const val MAX_RAW_FILE_BYTES = 250_000L
    const val MAX_VOICE_BASE64_CHARS = 360_000
    const val MAX_VOICE_SECONDS = 45

    suspend fun encodeImageUri(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        maxBase64Chars: Int,
    ): Result<EncodedMedia> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected image.")
            val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("Unsupported image format.")

            var targetDim = maxDimension
            var encodedBytes = ByteArray(0)
            var base64 = ""
            var success = false

            while (targetDim >= 120 && !success) {
                val scaled = scaleDown(original, targetDim)
                var quality = 86
                while (quality >= 35) {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    encodedBytes = out.toByteArray()
                    base64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
                    if (base64.length <= maxBase64Chars) {
                        success = true
                        break
                    }
                    quality -= 12
                }
                if (scaled !== original) scaled.recycle()
                targetDim = (targetDim * 0.72f).roundToInt()
            }
            original.recycle()

            if (!success) {
                error("Image is still too large after compression. Try a smaller photo.")
            }

            EncodedMedia(
                base64 = base64,
                mimeType = "image/jpeg",
                fileName = "photo_${System.currentTimeMillis()}.jpg",
                sizeBytes = encodedBytes.size.toLong(),
            )
        }
    }

    suspend fun encodeFileUri(
        context: Context,
        uri: Uri,
    ): Result<EncodedMedia> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val meta = queryFileMeta(context, uri)
            if (meta.second > MAX_RAW_FILE_BYTES) {
                error("File exceeds 240 KB direct-chat limit.")
            }
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RAW_FILE_BYTES) {
                        error("File exceeds 240 KB direct-chat limit.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: error("Unable to read selected file.")

            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length > MAX_CHAT_IMAGE_BASE64_CHARS + 30_000) {
                error("File exceeds 240 KB direct-chat limit.")
            }
            val mime = resolver.getType(uri)?.take(80) ?: "application/octet-stream"
            EncodedMedia(
                base64 = base64,
                mimeType = mime,
                fileName = meta.first.take(120),
                sizeBytes = bytes.size.toLong(),
            )
        }
    }

    suspend fun writeBase64ToUri(
        context: Context,
        base64: String,
        targetUri: Uri,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            context.contentResolver.openOutputStream(targetUri)?.use { it.write(bytes) }
                ?: error("Unable to open destination file.")
        }
    }

    private fun scaleDown(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun queryFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = "attachment_${System.currentTimeMillis()}"
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }
}

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> = runCatching {
        cancel()
        val file = File(context.cacheDir, "berry_voice_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16_000)
            setAudioEncodingBitRate(24_000)
            setMaxDuration(MediaCodecHelper.MAX_VOICE_SECONDS * 1000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        outputFile = file
        startedAtMs = System.currentTimeMillis()
    }

    suspend fun stopAndEncode(): Result<Pair<EncodedMedia, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val mr = recorder ?: error("Not recording.")
            val file = outputFile ?: error("Missing recording file.")
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L)
                .toInt()
                .coerceIn(1, MediaCodecHelper.MAX_VOICE_SECONDS)
            try {
                mr.stop()
            } finally {
                runCatching { mr.release() }
                recorder = null
            }
            val bytes = file.readBytes()
            file.delete()
            outputFile = null
            if (bytes.isEmpty()) error("Voice clip was empty.")
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length > MediaCodecHelper.MAX_VOICE_BASE64_CHARS) {
                error("Voice note is too large. Try keeping it under 45 seconds.")
            }
            EncodedMedia(
                base64 = base64,
                mimeType = "audio/mp4",
                fileName = "voice_${System.currentTimeMillis()}.m4a",
                sizeBytes = bytes.size.toLong(),
            ) to elapsedSec
        }.onFailure {
            cancel()
        }
    }

    fun cancel() {
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        recorder = null
        outputFile?.let { runCatching { it.delete() } }
        outputFile = null
    }
}

class VoicePlayerHelper(private val context: Context) {
    private var player: MediaPlayer? = null
    private var tempFile: File? = null

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    fun togglePlay(messageId: String, base64: String, onError: (String) -> Unit) {
        if (_playingMessageId.value == messageId) {
            stop()
            return
        }
        stop()
        runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val file = File(context.cacheDir, "berry_play_${System.currentTimeMillis()}.m4a")
            FileOutputStream(file).use { it.write(bytes) }
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                start()
            }
            player = mp
            tempFile = file
            _playingMessageId.value = messageId
        }.onFailure {
            stop()
            onError("Could not play voice message.")
        }
    }

    fun stop() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
        tempFile?.let { runCatching { it.delete() } }
        tempFile = null
        _playingMessageId.value = null
    }
}
