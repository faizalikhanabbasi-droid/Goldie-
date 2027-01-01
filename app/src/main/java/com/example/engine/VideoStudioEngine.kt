@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.media.MediaScannerConnection
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.RgbMatrix
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.common.audio.AudioProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Real on-device video editing with Android Media3 Transformer:
 * trim, speed change, mute, and cinematic color grades (Vivid/Cinema/Anime/Ghibli/Cyber/Noir/Retro).
 * No native FFmpeg needed — Google-grade hardware codecs on the phone.
 */
object VideoStudioEngine {

    data class VideoMeta(val durationMs: Long, val width: Int, val height: Int)

    enum class Grade(val label: String) {
        ORIGINAL("Original"), VIVID("Vivid"),
        CINEMA("Cinema"), ANIME("Anime"), GHIBLI("Ghibli"),
        CYBER("Cyber"), NOIR("Noir"), RETRO("Retro")
    }

    data class EditOptions(
        val startMs: Long = 0L,
        val endMs: Long = -1L,
        val speed: Float = 1f,
        val mute: Boolean = false,
        val grade: Grade = Grade.ORIGINAL
    )

    /** Custom RgbMatrix: saturation + per-channel gains + offsets. Matrix is column-major (OpenGL). */
    class GradeRgbMatrix(
        private val saturation: Float = 1f,
        private val gainR: Float = 1f,
        private val gainG: Float = 1f,
        private val gainB: Float = 1f,
        private val offsetR: Float = 0f,
        private val offsetG: Float = 0f,
        private val offsetB: Float = 0f
    ) : RgbMatrix {
        private val matrix: FloatArray

        init {
            val lr = 0.2126f
            val lg = 0.7152f
            val lb = 0.0722f
            // Row-major affine 4x4 for OpenGL column-major
            val rowMajor = floatArrayOf(
                gainR * ((1f - saturation) * lr + saturation), gainR * (1f - saturation) * lg, gainR * (1f - saturation) * lb, offsetR,
                gainG * (1f - saturation) * lr, gainG * ((1f - saturation) * lg + saturation), gainG * (1f - saturation) * lb, offsetG,
                gainB * (1f - saturation) * lr, gainB * (1f - saturation) * lg, gainB * ((1f - saturation) * lb + saturation), offsetB,
                0f, 0f, 0f, 1f
            )
            matrix = FloatArray(16) { i ->
                val col = i / 4
                val row = i % 4
                rowMajor[row * 4 + col]
            }
        }

        override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = matrix
    }

    fun meta(context: Context, uri: Uri): VideoMeta? {
        return try {
            val r = MediaMetadataRetriever()
            r.setDataSource(context, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            r.release()
            if (w > 0 && h > 0) VideoMeta(dur, w, h) else null
        } catch (e: Exception) {
            null
        }
    }

    fun extractFrame(context: Context, uri: Uri, atMs: Long): Bitmap? {
        return try {
            val r = MediaMetadataRetriever()
            r.setDataSource(context, uri)
            val bmp = r.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            r.release()
            bmp
        } catch (e: Exception) {
            null
        }
    }

    fun gradeEffects(grade: Grade): List<Effect> {
        val list = mutableListOf<Effect>()
        when (grade) {
            Grade.VIVID -> {
                list.add(GradeRgbMatrix(saturation = 1.35f))
                list.add(Contrast(0.18f))
            }
            Grade.CINEMA -> {
                list.add(GradeRgbMatrix(saturation = 0.85f))
                list.add(Contrast(0.15f))
            }
            Grade.ANIME -> {
                list.add(GradeRgbMatrix(saturation = 1.5f))
                list.add(Contrast(0.2f))
            }
            Grade.GHIBLI -> {
                list.add(GradeRgbMatrix(saturation = 1.18f))
                list.add(Contrast(0.08f))
            }
            Grade.CYBER -> {
                list.add(GradeRgbMatrix(saturation = 1.4f, gainR = 1.08f, gainB = 1.12f))
                list.add(Contrast(0.1f))
            }
            Grade.NOIR -> {
                list.add(GradeRgbMatrix(saturation = 0f))
                list.add(Contrast(0.28f))
            }
            Grade.RETRO -> {
                list.add(GradeRgbMatrix(saturation = 0.8f))
                list.add(Contrast(-0.12f))
                list.add(Brightness(-0.03f))
            }
            Grade.ORIGINAL -> {}
        }
        return list
    }

    suspend fun editVideo(
        context: Context,
        uri: Uri,
        options: EditOptions,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        editVideoInternal(context, uri, options, onProgress)
    }

    private suspend fun editVideoInternal(
        context: Context,
        uri: Uri,
        options: EditOptions,
        onProgress: (Int) -> Unit
    ): Result<File> {
        try {
            val m = meta(context, uri)
            if (m == null) return Result.failure(IllegalStateException("Could not read video metadata."))
            val startMs = if (options.startMs < 0) 0L else options.startMs
            val endMs = if (options.endMs < 0 || options.endMs >= m.durationMs) m.durationMs else options.endMs
            if (endMs <= startMs) {
                return Result.failure(IllegalStateException("Invalid trim range."))
            }

            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(outDir, "Goldy_Video_${System.currentTimeMillis()}.mp4")
            if (outFile.exists()) outFile.delete()

            val itemBuilder = MediaItem.Builder().setUri(uri)
            if (endMs > startMs) {
                itemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs)
                        .setEndPositionMs(endMs)
                        .build()
                )
            }
            val item = itemBuilder.build()

            val editedBuilder = EditedMediaItem.Builder(item)
            val speedProvider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = options.speed
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
            }
            editedBuilder.setSpeed(speedProvider)
            if (options.mute) editedBuilder.setRemoveAudio(true)
            val effects = gradeEffects(options.grade)
            if (effects.isNotEmpty()) {
                editedBuilder.setEffects(Effects(emptyList<AudioProcessor>(), effects))
            }
            val edited = editedBuilder.build()

            var done: Result<File>? = null
            var failure: Throwable? = null
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    done = Result.success(outFile)
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    failure = exportException ?: IllegalStateException("Export failed.")
                }
            }
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(listener)
                .build()
            transformer.start(edited, outFile.absolutePath)

            val holder = ProgressHolder()
            while (done == null && failure == null) {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(holder.progress)
                }
                delay(150)
            }
            if (failure != null) return Result.failure(failure!!)
            if (done == null) return Result.failure(IllegalStateException("Export finished without result."))
            return done!!
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    fun saveToGallery(context: Context, file: File): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Goldy")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create MediaStore video URI")
                val out = resolver.openOutputStream(uri) ?: throw IllegalStateException("Could not open output stream")
                file.inputStream().use { src ->
                    out.use { output -> src.copyTo(output) }
                }
                val update = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, update, null, null)
                Result.success("Movies/Goldy/${file.name}")
            } else {
                val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val dir = File(base, "Goldy").apply { mkdirs() }
                val dest = File(dir, file.name)
                dest.writeBytes(file.readBytes())
                val paths = arrayOf(dest.absolutePath)
                val mime = arrayOf("video/mp4")
                @Suppress("DEPRECATION")
                MediaScannerConnection.scanFile(context, paths, mime, null)
                Result.success(dest.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareIntent(context: Context, file: File, mimeType: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
