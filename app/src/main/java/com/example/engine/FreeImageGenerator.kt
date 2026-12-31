package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.Base64
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Free, anonymous, zero-billing text-to-image generation via AI Horde (community GPUs,
 * public anonymous apikey 0000000000) plus instant offline artistic photo style filters.
 */
object FreeImageGenerator {
    private const val TAG = "FreeImageGenerator"
    private const val HORDE_BASE = "https://aihorde.net/api/v2"
    private const val ANON_KEY = "0000000000"
    private const val CLIENT_AGENT = "GoldyAssistant:1.0:android-client"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_POLL_ATTEMPTS = 28
    private const val POLL_INTERVAL_MS = 3_000L

    suspend fun generateImage(prompt: String): Result<Bitmap> = withContext(Dispatchers.IO) {
        val clean = prompt.trim()
        if (clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter an image prompt first."))
        }
        try {
            val jobId = submitHordeJob(clean)
            val completed = waitForHordeCompletion(jobId)
            if (!completed) {
                return@withContext Result.failure(
                    IllegalStateException("Free community GPU queue is busy right now. Please try again in a minute.")
                )
            }
            val bitmap = fetchHordeResultBitmap(jobId)
            Result.success(bitmap)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "AI Horde image generation failed", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Free image generation failed. Please try again shortly."
                )
            )
        }
    }

    private fun submitHordeJob(prompt: String): String {
        val payload = JSONObject().apply {
            put("prompt", "$prompt, high quality, detailed")
            put("params", JSONObject().apply {
                put("steps", 20)
                put("width", 512)
                put("height", 512)
                put("n", 1)
                put("cfg_scale", 7.0)
            })
            put("nsfw", false)
            put("censor_nsfw", true)
            put("r2", true)
            put("slow_workers", true)
        }

        val (code, body) = httpRequest(
            urlStr = "$HORDE_BASE/generate/async",
            method = "POST",
            jsonBody = payload.toString()
        )
        if (code == 429) {
            throw IllegalStateException("Free image queue rate limit reached. Wait ~30 seconds and try again.")
        }
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
            throw IllegalStateException(
                msg.ifBlank { "Free image server returned HTTP $code. Please try again shortly." }
            )
        }
        val id = JSONObject(body).optString("id").trim()
        if (id.isEmpty()) {
            throw IllegalStateException("Free image server did not return a job ID.")
        }
        return id
    }

    private suspend fun waitForHordeCompletion(jobId: String): Boolean {
        repeat(MAX_POLL_ATTEMPTS) {
            delay(POLL_INTERVAL_MS)
            val (code, body) = httpRequest(
                urlStr = "$HORDE_BASE/generate/check/$jobId",
                method = "GET"
            )
            if (code == 404) {
                throw IllegalStateException("Free image job expired in queue. Please try again.")
            }
            if (code in 200..299 && body.isNotBlank()) {
                val json = JSONObject(body)
                if (json.optBoolean("faulted", false)) {
                    throw IllegalStateException("Free image worker failed on this prompt. Try a slightly different description.")
                }
                if (!json.optBoolean("is_possible", true)) {
                    throw IllegalStateException("No free GPU worker is currently available for this request. Try again shortly.")
                }
                if (json.optBoolean("done", false)) {
                    return true
                }
            }
        }
        return false
    }

    private fun fetchHordeResultBitmap(jobId: String): Bitmap {
        val (code, body) = httpRequest(
            urlStr = "$HORDE_BASE/generate/status/$jobId",
            method = "GET"
        )
        if (code !in 200..299 || body.isBlank()) {
            throw IllegalStateException("Could not download completed image (HTTP $code).")
        }
        val generations = JSONObject(body).optJSONArray("generations")
            ?: throw IllegalStateException("No image was returned by the free worker.")
        if (generations.length() == 0) {
            throw IllegalStateException("Completed job contained no image.")
        }
        val first = generations.getJSONObject(0)
        if (first.optBoolean("censored", false)) {
            throw IllegalStateException("Prompt was filtered by the free community safety filter. Please try another description.")
        }
        val imgField = first.optString("img").trim()
        if (imgField.isEmpty()) {
            throw IllegalStateException("Completed job returned an empty image field.")
        }
        val bytes = if (imgField.startsWith("http://") || imgField.startsWith("https://")) {
            downloadBytes(imgField)
        } else {
            Base64.decode(imgField, Base64.DEFAULT)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("Could not decode the generated image.")
    }

    private fun httpRequest(
        urlStr: String,
        method: String,
        jsonBody: String? = null
    ): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection)
            ?: throw IllegalStateException("Could not open HTTPS connection.")
        return try {
            conn.requestMethod = method
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("apikey", ANON_KEY)
            conn.setRequestProperty("Client-Agent", CLIENT_AGENT)
            conn.setRequestProperty("User-Agent", "GoldyAssistant/1.0 (Android)")
            if (jsonBody != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadBytes(urlStr: String): ByteArray {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection)
            ?: throw IllegalStateException("Could not open image download URL.")
        return try {
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.setRequestProperty("User-Agent", "GoldyAssistant/1.0 (Android)")
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Failed to fetch generated image (HTTP ${conn.responseCode}).")
            }
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Instant, offline, zero-billing artistic style transform for user photos.
     */
    fun applyArtisticStyle(source: Bitmap, stylePreset: String): Bitmap {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val lower = stylePreset.lowercase()
        val matrix = ColorMatrix()
        when {
            lower.contains("noir") || lower.contains("mono") || lower.contains("sketch") || lower.contains("black") -> {
                matrix.setSaturation(0f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.35f, 0f, 0f, 0f, -35f,
                            0f, 1.35f, 0f, 0f, -35f,
                            0f, 0f, 1.35f, 0f, -35f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            lower.contains("cyber") || lower.contains("neon") -> {
                matrix.setSaturation(1.65f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.15f, 0f, 0.2f, 0f, -12f,
                            0f, 0.95f, 0.25f, 0f, 0f,
                            0.2f, 0.1f, 1.35f, 0f, 12f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            lower.contains("gold") || lower.contains("warm") || lower.contains("vintage") || lower.contains("retro") -> {
                matrix.setSaturation(0.75f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.2f, 0.15f, 0f, 0f, 10f,
                            0.05f, 1.05f, 0.05f, 0f, 4f,
                            0f, 0.05f, 0.72f, 0f, -12f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            lower.contains("anime") || lower.contains("cartoon") || lower.contains("vibrant") || lower.contains("pop") -> {
                matrix.setSaturation(1.85f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.18f, 0f, 0f, 0f, -10f,
                            0f, 1.18f, 0f, 0f, -10f,
                            0f, 0f, 1.18f, 0f, -10f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            else -> {
                matrix.setSaturation(1.25f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.12f, 0f, 0f, 0f, -8f,
                            0f, 1.08f, 0f, 0f, -6f,
                            0f, 0f, 1.16f, 0f, -4f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
        }

        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, 0f, 0f, paint)

        val washPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when {
            lower.contains("noir") && lower.contains("gold") -> {
                washPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    Color.argb(45, 212, 175, 55),
                    Color.argb(20, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), washPaint)
            }
            lower.contains("cyber") || lower.contains("neon") -> {
                washPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    Color.argb(42, 0, 229, 255),
                    Color.argb(42, 255, 0, 170),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), washPaint)
            }
        }
        return output
    }
}
