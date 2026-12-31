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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/**
 * OpenAI-compatible client for on-device llama-server / Ollama.
 * Powers Skydive Live IDE streaming, screen understanding, agentic phone actions,
 * professional app/website studios, deep research and natural offline chat.
 */
class LocalOpenAiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val activeCalls = CopyOnWriteArrayList<Call>()

    fun cancel() {
        activeCalls.forEach { runCatching { it.cancel() } }
        activeCalls.clear()
    }

    suspend fun isAvailable(endpoint: String): Boolean = withContext(Dispatchers.IO) {
        val base = normalizeEndpoint(endpoint) ?: return@withContext false
        var call: Call? = null
        try {
            val request = Request.Builder().url("$base/v1/models").get().build()
            call = client.newCall(request)
            track(call)
            call.execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        } finally {
            call?.let { activeCalls.remove(it) }
        }
    }

    /** Single-shot completion — ideal for JSON planning, summaries and structured reports. */
    suspend fun chatOnce(
        endpoint: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.25,
        maxTokens: Int = 900,
        readTimeoutSeconds: Long = 120L
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeEndpoint(endpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid local AI endpoint: $endpoint"))
        val payload = JSONObject()
            .put("model", "local")
            .put("temperature", temperature)
            .put("max_tokens", maxTokens)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt))
            )
            .toString()
        val request = Request.Builder()
            .url("$base/v1/chat/completions")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        var call: Call? = null
        try {
            call = client.newBuilder().readTimeout(readTimeoutSeconds, TimeUnit.SECONDS).build()
                .newCall(request)
            track(call)
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Local LLM HTTP ${response.code} — check llama-server")
                    )
                }
                val body = response.body?.string().orEmpty()
                val content = JSONObject(body)
                    .optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content").orEmpty()
                if (content.isBlank()) {
                    Result.failure(IllegalStateException("Local LLM returned an empty response"))
                } else {
                    Result.success(content.trim())
                }
            }
        } catch (ce: CancellationException) {
            call?.cancel()
            throw ce
        } catch (e: Exception) {
            call?.cancel()
            Log.w("LocalOpenAiService", "Local LLM chatOnce failed", e)
            Result.failure(e)
        } finally {
            call?.let { activeCalls.remove(it) }
        }
    }

    /** Streaming text completion for live chat replies. */
    suspend fun streamText(
        endpoint: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.35,
        maxTokens: Int = 700,
        onPartial: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeEndpoint(endpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid local AI endpoint: $endpoint"))
        val payload = JSONObject()
            .put("model", "local")
            .put("stream", true)
            .put("temperature", temperature)
            .put("max_tokens", maxTokens)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt))
            )
            .toString()
        val request = Request.Builder()
            .url("$base/v1/chat/completions")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        var call: Call? = null
        try {
            call = client.newCall(request)
            track(call)
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Local LLM HTTP ${response.code} — check llama-server")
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
                        JSONObject(data).optJSONArray("choices")?.optJSONObject(0)
                            ?.optJSONObject("delta")?.optString("content").orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    if (delta.isNotEmpty()) {
                        sb.append(delta)
                        onPartial(sb.toString())
                    }
                }
                val text = cleanText(sb.toString())
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Local LLM returned empty text"))
                } else {
                    Result.success(text)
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
            call?.let { activeCalls.remove(it) }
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
            track(call)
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
            call?.let { activeCalls.remove(it) }
        }
    }

    private fun track(call: Call) {
        activeCalls.add(call)
        if (activeCalls.size > 8) activeCalls.removeAt(0)
    }

    private fun normalizeEndpoint(endpoint: String): String? {
        val base = endpoint.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) return null
        return base
    }

    companion object {
        /** Strip code fences from model output while preserving raw code/JSON/HTML. */
        fun cleanText(raw: String): String = raw.trim()
            .removePrefix("```json").removePrefix("```html").removePrefix("```kotlin")
            .removePrefix("```").removeSuffix("```").trim()
    }
}
