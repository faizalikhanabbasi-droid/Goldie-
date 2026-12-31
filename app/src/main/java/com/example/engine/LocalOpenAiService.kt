package com.example.engine

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * OpenAI-compatible SSE client for on-device llama-server / Ollama.
 * Powers the Skydive Live IDE with a real local LLM stream (no cloud / API key needed).
 */
class LocalOpenAiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var activeCall: Call? = null

    fun cancel() {
        activeCall?.cancel()
        activeCall = null
    }

    suspend fun isAvailable(endpoint: String): Boolean = withContext(Dispatchers.IO) {
        val base = normalizeEndpoint(endpoint) ?: return@withContext false
        try {
            val request = Request.Builder().url("$base/v1/models").get().build()
            val call = client.newCall(request)
            activeCall = call
            call.execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        } finally {
            activeCall = null
        }
    }

    suspend fun streamWebsiteHtml(
        endpoint: String,
        idea: String,
        existingHtml: String?,
        stylePreset: String,
        userName: String,
        onPartial: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeEndpoint(endpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid local AI endpoint: $endpoint"))
        val prompt = SkydivePrompt.buildWebsitePrompt(idea, existingHtml, stylePreset, userName)
        val messages = JSONArray()
            .put(
                JSONObject()
                    .put("role", "system")
                    .put("content", "You are Skydive Live IDE, an expert frontend engineer. Return ONLY raw complete HTML5, starting with <!DOCTYPE html> and ending with </html>. No markdown, no commentary.")
            )
            .put(JSONObject().put("role", "user").put("content", prompt))
        val payload = JSONObject()
            .put("model", "local")
            .put("messages", messages)
            .put("stream", true)
            .put("temperature", 0.35)
            .put("max_tokens", 4096)
            .toString()

        val request = Request.Builder()
            .url("$base/v1/chat/completions")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        var call: Call? = null
        try {
            call = client.newCall(request)
            activeCall = call
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Local LLM HTTP ${response.code} — check that llama-server is running")
                    )
                }
                val source: BufferedSource = response.body?.source()
                    ?: return@withContext Result.failure(IllegalStateException("Empty local LLM response"))
                val sb = StringBuilder()
                while (true) {
                    ensureActive()
                    val line = source.readUtf8Line() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val data = trimmed.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isEmpty()) continue
                    val delta = try {
                        val json = JSONObject(data)
                        val choices = json.optJSONArray("choices")
                        val content = choices?.optJSONObject(0)?.optJSONObject("delta")?.optString("content")
                        content.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    if (delta.isNotEmpty()) {
                        sb.append(delta)
                        onPartial(SkydivePrompt.cleanHtmlChunk(sb.toString()))
                    }
                }
                val finalHtml = SkydivePrompt.cleanHtmlChunk(sb.toString())
                    .removeSuffix("```")
                    .trim()
                if (finalHtml.isBlank()) {
                    Result.failure(IllegalStateException("Local LLM returned empty HTML"))
                } else {
                    Result.success(finalHtml)
                }
            }
        } catch (ce: CancellationException) {
            call?.cancel()
            throw ce
        } catch (e: Exception) {
            call?.cancel()
            Log.e("LocalOpenAiService", "Local LLM streaming failed", e)
            Result.failure(e)
        } finally {
            activeCall = null
        }
    }

    private fun normalizeEndpoint(endpoint: String): String? {
        val base = endpoint.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) return null
        return base
    }
}
