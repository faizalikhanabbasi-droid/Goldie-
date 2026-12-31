package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AttachmentKind(val badge: String) {
    IMAGE("Photo"),
    VIDEO("Video"),
    FILE("File")
}

data class PendingAttachment(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val kind: AttachmentKind,
    val sizeBytes: Long = 0L,
    val previewBitmap: Bitmap? = null,
    val textExcerpt: String? = null,
    val durationMs: Long? = null
) {
    fun sizeLabel(): String = formatBytes(sizeBytes)
    fun durationLabel(): String? {
        val ms = durationMs ?: return null
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

object AttachmentHelper {
    private const val MAX_IMAGE_DIM = 1024
    private const val MAX_TEXT_CHARS = 12_000

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "html", "htm", "css", "js", "ts", "jsx", "tsx",
        "json", "xml", "csv", "kt", "java", "py", "dart", "c", "cpp",
        "h", "yaml", "yml", "ini", "gradle", "kts", "sh", "sql", "log"
    )

    suspend fun loadAttachment(
        context: Context,
        uri: Uri,
        kindHint: AttachmentKind? = null
    ): PendingAttachment? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val resolvedKind = kindHint ?: when {
                mime.startsWith("image/") -> AttachmentKind.IMAGE
                mime.startsWith("video/") -> AttachmentKind.VIDEO
                else -> AttachmentKind.FILE
            }

            when (resolvedKind) {
                AttachmentKind.IMAGE -> {
                    val bmp = decodeScaledBitmap(context, uri, MAX_IMAGE_DIM)
                    PendingAttachment(
                        uriString = uri.toString(),
                        displayName = displayName,
                        mimeType = mime,
                        kind = AttachmentKind.IMAGE,
                        sizeBytes = sizeBytes,
                        previewBitmap = bmp
                    )
                }

                AttachmentKind.VIDEO -> {
                    var duration: Long? = null
                    var frame: Bitmap? = null
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        duration = retriever
                            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull()
                        val rawFrame = retriever.getFrameAtTime(
                            1_000_000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        ) ?: retriever.frameAtTime
                        frame = rawFrame?.let { scaleDown(it, MAX_IMAGE_DIM) }
                    } catch (_: Exception) {
                        // Video metadata extraction failed gracefully
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Exception) {
                        }
                    }
                    PendingAttachment(
                        uriString = uri.toString(),
                        displayName = displayName,
                        mimeType = mime,
                        kind = AttachmentKind.VIDEO,
                        sizeBytes = sizeBytes,
                        previewBitmap = frame,
                        durationMs = duration
                    )
                }

                AttachmentKind.FILE -> {
                    val isReadableText = mime.startsWith("text/") ||
                        mime == "application/json" ||
                        mime == "application/xml" ||
                        mime == "application/javascript" ||
                        ext in TEXT_EXTENSIONS
                    val excerpt = if (isReadableText) {
                        resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            val buf = CharArray(MAX_TEXT_CHARS)
                            val read = reader.read(buf)
                            if (read > 0) String(buf, 0, read) else null
                        }
                    } else null
                    PendingAttachment(
                        uriString = uri.toString(),
                        displayName = displayName,
                        mimeType = mime,
                        kind = AttachmentKind.FILE,
                        sizeBytes = sizeBytes,
                        textExcerpt = excerpt
                    )
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_IMAGE_DIM
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0) return@withContext null

            var sampleSize = 1
            while (width / sampleSize > maxDimension * 2 || height / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null
            scaleDown(raw, maxDimension)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(src: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(src.width, src.height)
        if (largest <= maxDimension) return src
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        if (scaled !== src) src.recycle()
        return scaled
    }

    fun compressForDisplay(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        return out.toByteArray()
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
