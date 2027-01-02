package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Direct Gemini Developer API client using a user-supplied API key (AI Studio key).
 * Works without app/google-services.json / Firebase, so cloud AI can be enabled
 * right inside Goldy Settings on any APK build.
 */
class GeminiApiKeyService(context: Context) {

    private val prefs = context.getSharedPreferences("goldy_settings", Context.MODE_PRIVATE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun apiKey(): String = prefs.getString(KEY_API_KEY, "").orEmpty().trim()

    fun hasKey(): Boolean = apiKey().isNotEmpty()

    fun maskedKey(): String {
        val key = apiKey()
        return when {
            key.length <= 8 -> "••••"
            else -> "${key.take(4)}••••${key.takeLast(4)}"
        }
    }

    suspend fun testKey(): Result<String> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (key.isEmpty()) return@withContext Result.failure(IllegalStateException("No Gemini API key saved yet."))
        val testModels = listOf(PUBLIC_CHAT_PRIMARY, CHAT_PRIMARY, PUBLIC_CHAT_FALLBACK).distinct()
        var lastError: Exception? = null
        for (model in testModels) {
            try {
                val body = JSONObject().put("contents", JSONArray().put(
                    JSONObject().put("role", "user").put("parts", JSONArray().put(
                        JSONObject().put("text", "Reply with exactly: Goldy ready")
                    ))
                )).put("generation_config", JSONObject().put("max_output_tokens", 32))
                val response = execute(
                    url = "$BASE_URL/models/$model:generateContent",
                    key = key,
                    body = body.toString()
                )
                val text = extractText(response)
                if (text.isNotBlank()) return@withContext Result.success("Connected ($model) • ${text.take(60)}")
                lastError = IllegalStateException("Key accepted, but $model returned no text.")
            } catch (e: Exception) {
                val friendly = friendlyError(e)
                lastError = friendly
                if (!isRetryable(friendly)) return@withContext Result.failure(friendly)
            }
        }
        Result.failure(lastError ?: IllegalStateException("Could not verify Gemini API key."))
    }

    suspend fun generateText(
        systemInstruction: String?,
        prompt: String,
        primaryModel: String,
        fallbackModel: String,
        primaryLevel: String = "MINIMAL",
        fallbackLevel: String = "LOW",
        maxOutputTokens: Int = 2048,
        bitmap: Bitmap? = null,
        onPartial: ((String) -> Unit)? = null,
        timeoutMs: Long = 14_000L
    ): Result<String> {
        val key = apiKey()
        if (key.isEmpty()) return Result.failure(IllegalStateException("Gemini API key is not set."))
        val models = listOf(
            primaryModel to primaryLevel,
            fallbackModel to fallbackLevel,
            PUBLIC_CHAT_PRIMARY to "LOW",
            PUBLIC_CHAT_FALLBACK to "LOW"
        ).distinctBy { it.first }
        var lastError: Exception? = null
        for ((index, entry) in models.withIndex()) {
            val (model, thinkingLevel) = entry
            try {
                val text = withTimeout(if (index == 0) timeoutMs else timeoutMs + 4_000L) {
                    streamGenerate(
                        key = key,
                        model = model,
                        systemInstruction = systemInstruction,
                        prompt = prompt,
                        thinkingLevel = thinkingLevel,
                        maxOutputTokens = maxOutputTokens,
                        bitmap = bitmap,
                        onPartial = onPartial
                    )
                }
                if (text.isNotBlank()) return Result.success(text)
                lastError = IllegalStateException("Empty response from $model")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "REST model $model timed out, trying fallback")
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                lastError = friendlyError(e)
                if (!isRetryable(e)) return Result.failure(lastError)
                Log.w(TAG, "REST model $model failed, trying fallback", e)
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Gemini API request failed."))
    }

    suspend fun synthesizeSpeech(
        text: String,
        voiceName: String,
        stylePrompt: String,
        timeoutMs: Long = 6_000L
    ): Result<Pair<ByteArray, String>> {
        val key = apiKey()
        if (key.isEmpty()) return Result.failure(IllegalStateException("Gemini API key is not set."))
        val requestText = "$stylePrompt Say ONLY this exact line:\n\"$text\""
        val content = JSONObject().put("role", "user").put("parts", JSONArray().put(
            JSONObject().put("text", requestText)
        ))
        var lastError: Exception? = null
        for (model in TTS_MODELS) {
            try {
                val body = JSONObject()
                    .put("contents", JSONArray().put(content))
                    .put("generation_config", JSONObject()
                        .put("response_modalities", JSONArray().put("AUDIO"))
                        .put("speech_config", JSONObject().put("voice_config", JSONObject().put(
                            "prebuilt_voice_config", JSONObject().put("voice_name", voiceName)
                        )))
                    )
                val response = withTimeout(timeoutMs) {
                    execute("$BASE_URL/models/$model:generateContent", key, body.toString())
                }
                val part = inlinePart(response, "audio")
                if (part != null) {
                    val bytes = Base64.decode(part.optString("data"), Base64.DEFAULT)
                    val mime = part.optString("mime_type").ifBlank { "audio/L16;codec=pcm;rate=24000" }
                    if (bytes.isNotEmpty()) return Result.success(bytes to mime)
                }
                lastError = IllegalStateException("TTS model $model returned no audio.")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                lastError = friendlyError(e)
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Gemini TTS unavailable."))
    }

    suspend fun generateImage(
        prompt: String,
        inputBitmap: Bitmap? = null,
        timeoutMs: Long = 45_000L
    ): Result<Bitmap> {
        val key = apiKey()
        if (key.isEmpty()) return Result.failure(IllegalStateException("Gemini API key is not set."))
        return withContext(Dispatchers.IO) {
            try {
                val parts = JSONArray()
                if (inputBitmap != null) {
                    parts.put(JSONObject().put("inline_data", JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", encodeBitmap(inputBitmap))))
                }
                parts.put(JSONObject().put("text", prompt))
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                    .put("generation_config", JSONObject()
                        .put("response_modalities", JSONArray().put("IMAGE")))
                val response = withTimeout(timeoutMs) {
                    execute("$BASE_URL/models/$IMAGE_MODEL:generateContent", key, body.toString())
                }
                val part = inlinePart(response, "image")
                    ?: return@withContext Result.failure(IllegalStateException("No image was returned by Gemini."))
                val bytes = Base64.decode(part.optString("data"), Base64.DEFAULT)
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bitmap != null) Result.success(bitmap)
                else Result.failure(IllegalStateException("Could not decode generated image."))
            } catch (e: TimeoutCancellationException) {
                Result.failure(IllegalStateException("Image generation timed out. Please try again."))
            } catch (e: Exception) {
                Result.failure(friendlyError(e))
            }
        }
    }

    private suspend fun streamGenerate(
        key: String,
        model: String,
        systemInstruction: String?,
        prompt: String,
        thinkingLevel: String,
        maxOutputTokens: Int,
        bitmap: Bitmap?,
        onPartial: ((String) -> Unit)?
    ): String = withContext(Dispatchers.IO) {
        val parts = JSONArray()
        if (bitmap != null) {
            parts.put(JSONObject().put("inline_data", JSONObject()
                .put("mime_type", "image/jpeg")
                .put("data", encodeBitmap(bitmap))))
        }
        parts.put(JSONObject().put("text", prompt))
        val genConfig = JSONObject().put("max_output_tokens", maxOutputTokens)
        when {
            model.contains("gemini-3") || model.contains("gemini-4") -> {
                genConfig.put("thinking_config", JSONObject().put("thinking_level", thinkingLevel))
            }
            model.contains("gemini-2.5") -> {
                val budget = when (thinkingLevel.uppercase()) {
                    "HIGH" -> 4096
                    "MEDIUM" -> 1536
                    "LOW" -> 512
                    else -> 0
                }
                genConfig.put("thinking_config", JSONObject().put("thinking_budget", budget))
            }
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generation_config", genConfig)
        if (!systemInstruction.isNullOrBlank()) {
            body.put("system_instruction", JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", systemInstruction))
            ))
        }
        val sb = StringBuilder()
        if (onPartial == null) {
            val response = execute("$BASE_URL/models/$model:generateContent", key, body.toString())
            val text = extractText(response)
            if (text.isNotBlank()) onPartial?.invoke(text)
            return@withContext text
        }
        val request = Request.Builder()
            .url("$BASE_URL/models/$model:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", key)
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw apiException(response.code, response.body?.string().orEmpty())
            val reader = response.body?.byteStream()?.bufferedReader(Charsets.UTF_8)
                ?: throw IOException("Empty response stream")
            reader.useLines { lines ->
                for (line in lines) {
                    currentCoroutineContext().ensureActive()
                    if (!line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload.isEmpty() || payload == "[DONE]") continue
                    val delta = extractText(JSONObject(payload), trim = false)
                    if (delta.isNotEmpty()) {
                        sb.append(delta)
                        onPartial.invoke(sb.toString())
                    }
                }
            }
        }
        sb.toString().trim()
    }

    private fun execute(url: String, key: String, body: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", key)
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw apiException(resp.code, raw)
            return JSONObject(raw)
        }
    }

    private fun apiException(code: Int, raw: String): Exception {
        val detail = runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault(raw)
        val message = detail.ifBlank { "HTTP $code" }
        return when (code) {
            400, 401, 403 -> IllegalStateException("Gemini API key rejected ($code): ${message.take(180)}")
            429 -> IllegalStateException("Gemini rate limit / quota reached: ${message.take(140)}")
            else -> IOException("Gemini API HTTP $code: ${message.take(180)}")
        }
    }

    private fun friendlyError(e: Exception): Exception = when {
        e is IOException && e.message?.contains("Failed to connect", ignoreCase = true) == true ->
            IOException("Cannot reach Gemini API. Check your internet connection.")
        e.message?.contains("API key rejected", ignoreCase = true) == true -> e
        else -> e
    }

    private fun isRetryable(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return e is IOException || "404" in msg || "429" in msg || "503" in msg || "504" in msg ||
            "not found" in msg || "not supported" in msg || "quota" in msg ||
            "timeout" in msg || "exceeded" in msg
    }

    private fun extractText(response: JSONObject, trim: Boolean = true): String {
        val candidates = response.optJSONArray("candidates") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(i)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
            for (j in 0 until parts.length()) {
                val text = parts.optJSONObject(j)?.optString("text").orEmpty()
                if (text.isNotEmpty()) sb.append(text)
            }
        }
        return if (trim) sb.toString().trim() else sb.toString()
    }

    private fun inlinePart(response: JSONObject, kind: String): JSONObject? {
        val candidates = response.optJSONArray("candidates") ?: return null
        for (i in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(i)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
            for (j in 0 until parts.length()) {
                val part = parts.optJSONObject(j)?.optJSONObject("inline_data") ?: continue
                if (part.optString("mime_type").contains(kind, ignoreCase = true) && part.has("data")) return part
            }
        }
        return null
    }

    private fun encodeBitmap(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private companion object {
        const val TAG = "GeminiApiKeyService"
        const val KEY_API_KEY = "gemini_api_key"
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val PUBLIC_CHAT_PRIMARY = "gemini-2.5-flash"
        const val PUBLIC_CHAT_FALLBACK = "gemini-2.0-flash"
        const val CHAT_PRIMARY = "gemini-3.5-flash-lite"
        const val CHAT_FALLBACK = "gemini-4-hydrogen"
        const val IMAGE_MODEL = "gemini-nano-banana-2.1"
        val TTS_MODELS = listOf(
            "gemini-2.5-flash-preview-tts",
            "gemini-3.8-flash-lite-tts",
            "gemini-3.8-flash-tts"
        )
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
