package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.local.SkillEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAiService(private val context: Context) {

    private fun createModel(modelName: String, level: ThinkingLevel, systemText: String, maxTokens: Int = 2048): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemText) }
        )

    private val generalSystemPrompt =
        "You are Goldy, a helpful, respectful, crisp personal voice assistant."

    // Lazy initialization per Firebase AI Logic contract
    private val primaryChatModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; use LOW.
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, generalSystemPrompt, 2048)
    }

    private val fallbackChatModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, generalSystemPrompt, 2048)
    }

    private val primaryCodeModel by lazy {
        createModel(
            "gemini-4-hydrogen",
            ThinkingLevel.LOW,
            "You are Goldy Builder. Output clean, complete, runnable code with zero fluff or extra preamble.",
            4096
        )
    }

    private val fallbackCodeModel by lazy {
        createModel(
            "gemini-3.5-flash-lite",
            ThinkingLevel.MINIMAL,
            "You are Goldy Builder. Output clean, complete, runnable code with zero fluff or extra preamble.",
            4096
        )
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateAssistantReply(
        query: String,
        userName: String,
        language: AssistantLanguage,
        enabledSkills: List<SkillEntity>,
        onPartial: ((String) -> Unit)? = null
    ): Result<String> {
        val langInstruction = when (language) {
            AssistantLanguage.ENGLISH -> "Reply in clear, natural English."
            AssistantLanguage.HINDI -> "Reply in natural Hindi using Devanagari script (हिन्दी)."
            AssistantLanguage.HINGLISH -> "Reply in natural, friendly Hinglish (Hindi written in English Roman script mixed with English)."
        }
        val skillsContext = enabledSkills.take(8).joinToString("\n") {
            "- ${it.name}: ${it.instructions.take(180)}"
        }
        val prompt = """
            Always address the user by name: $userName.
            $langInstruction
            Keep voice replies concise (2-4 clear sentences unless detailed output is requested).
            Active skills:
            $skillsContext

            User request from $userName:
            $query
        """.trimIndent()

        return try {
            val text = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onPartial?.invoke(sb.toString())
                    }
                }
                sb.toString().trim()
            }
            if (text.isBlank()) Result.failure(IllegalStateException("Empty AI response."))
            else Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini chat generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateAppCode(
        idea: String,
        framework: String,
        userName: String
    ): Result<String> {
        val prompt = """
            Build a clean, complete single-file starter screen for this mobile app idea for $userName.
            Framework: $framework
            App Idea: $idea
            Include clear comments, state management, Material/modern dark styling (#060608 background, white text, #E6C36B subtle accent), and interactive controls.
            Output ONLY the source code (no markdown preamble or trailing explanation).
        """.trimIndent()
        return generateCodeRaw(prompt)
    }

    suspend fun generateWebsiteHtml(
        idea: String,
        stylePreset: String,
        userName: String
    ): Result<String> {
        val prompt = """
            Build a complete, stunning single-file HTML5 website with embedded CSS and JavaScript for $userName.
            Website Idea: $idea
            Visual Style Preset: $stylePreset
            Requirements: responsive mobile-first layout, crisp typography, hero section, feature cards, interactive JS button/section, clean footer.
            Return ONLY raw valid HTML starting with <!DOCTYPE html> and ending with </html>. Do NOT wrap in markdown code fences.
        """.trimIndent()
        return generateCodeRaw(prompt).map { raw ->
            raw.removePrefix("```html").removePrefix("```").removeSuffix("```").trim()
        }
    }

    private suspend fun generateCodeRaw(prompt: String): Result<String> {
        return try {
            val result = runWithFallback(primaryCodeModel, fallbackCodeModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString().trim()
            }
            if (result.isBlank()) Result.failure(IllegalStateException("Empty code response."))
            else Result.success(
                result
                    .removePrefix("```kotlin")
                    .removePrefix("```dart")
                    .removePrefix("```javascript")
                    .removePrefix("```tsx")
                    .removePrefix("```html")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini code generation failed", e)
            Result.failure(e)
        }
    }
}
