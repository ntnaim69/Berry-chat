package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.model.EncodedVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object VideoMediaHelper {
    const val MAX_RAW_VIDEO_BYTES = 2_500_000L
    const val INLINE_MAX_CHARS = 360_000
    const val CHUNK_CHARS = 300_000
    const val MAX_CHUNKS = 16
    const val MAX_THUMB_CHARS = 48_000

    suspend fun encodeVideoUri(context: Context, uri: Uri): Result<EncodedVideo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val (fileName, reportedSize) = queryMeta(context, uri)
                if (reportedSize > MAX_RAW_VIDEO_BYTES) {
                    error("Video exceeds the 2.5 MB chat limit. Please pick a shorter clip.")
                }

                val rawBytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16_384)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_RAW_VIDEO_BYTES) {
                            error("Video exceeds the 2.5 MB chat limit. Please pick a shorter clip.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: error("Unable to read selected video.")

                if (rawBytes.isEmpty()) error("Selected video file is empty.")

                val (thumbBase64, durationSec) = extractThumbnailAndDuration(context, uri)
                val fullBase64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)

                val inlineBase64: String?
                val chunks: List<String>
                if (fullBase64.length <= INLINE_MAX_CHARS) {
                    inlineBase64 = fullBase64
                    chunks = emptyList()
                } else {
                    val split = fullBase64.chunked(CHUNK_CHARS)
                    if (split.size > MAX_CHUNKS) {
                        error("Video is too large after encoding. Please choose a shorter clip.")
                    }
                    inlineBase64 = null
                    chunks = split
                }

                val mime = resolver.getType(uri)?.take(80) ?: "video/mp4"
                EncodedVideo(
                    inlineBase64 = inlineBase64,
                    chunks = chunks,
                    thumbBase64 = thumbBase64,
                    mimeType = mime,
                    fileName = fileName.take(120),
                    sizeBytes = rawBytes.size.toLong(),
                    durationSec = durationSec.coerceIn(1, 600),
                )
            }
        }

    suspend fun decodeChunksToCacheFile(
        context: Context,
        messageId: String,
        inlineBase64: String?,
        chunks: List<String>,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeId = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val cached = File(context.cacheDir, "berry_vid_$safeId.mp4")
            if (cached.exists() && cached.length() > 0L) {
                return@runCatching cached
            }

            val joined = buildString {
                if (!inlineBase64.isNullOrEmpty()) {
                    append(inlineBase64)
                } else {
                    chunks.forEach { append(it) }
                }
            }
            if (joined.isEmpty()) error("Video payload is unavailable.")

            val bytes = Base64.decode(joined, Base64.DEFAULT)
            if (bytes.isEmpty()) error("Could not decode video data.")

            val tmp = File(context.cacheDir, "berry_vid_${safeId}_tmp.mp4")
            FileOutputStream(tmp).use { it.write(bytes) }
            if (!tmp.renameTo(cached)) {
                tmp.copyTo(cached, overwrite = true)
                tmp.delete()
            }
            cached
        }
    }

    private fun extractThumbnailAndDuration(context: Context, uri: Uri): Pair<String, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 1_000L
            val durationSec = ((durationMs + 500L) / 1000L).toInt().coerceIn(1, 600)

            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            val thumb = frame?.let { compressThumb(it) }.orEmpty()
            frame?.recycle()
            thumb to durationSec
        } catch (_: Exception) {
            "" to 1
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun compressThumb(source: Bitmap): String {
        var dim = 320
        while (dim >= 120) {
            val largest = max(source.width, source.height)
            val scaled = if (largest <= dim) {
                source
            } else {
                val ratio = dim.toFloat() / largest.toFloat()
                Bitmap.createScaledBitmap(
                    source,
                    (source.width * ratio).roundToInt().coerceAtLeast(1),
                    (source.height * ratio).roundToInt().coerceAtLeast(1),
                    true,
                )
            }
            var quality = 76
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (b64.length <= MAX_THUMB_CHARS) {
                    if (scaled !== source) scaled.recycle()
                    return b64
                }
                quality -= 14
            }
            if (scaled !== source) scaled.recycle()
            dim = (dim * 0.72f).roundToInt()
        }
        return ""
    }

    private fun queryMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = "video_${System.currentTimeMillis()}.mp4"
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
