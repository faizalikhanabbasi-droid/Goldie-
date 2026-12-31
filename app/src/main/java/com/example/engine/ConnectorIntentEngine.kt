package com.example.engine

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Structured intent for Skydive-style agentic phone connectors:
 * natural Hinglish/English command -> {action, target, message} -> real Android connector.
 */
data class ConnectorIntent(
    val action: String,
    val target: String = "",
    val message: String = "",
    val source: String = "LOCAL LLM"
) {
    val requiredConnectorKey: String?
        get() = when (action.uppercase()) {
            "WHATSAPP" -> "whatsapp"
            "SMS" -> "sms"
            "INSTAGRAM" -> "instagram"
            "EMAIL" -> "email"
            "MAPS", "NAVIGATE" -> "maps"
            "CALL" -> "call_manager"
            else -> null
        }
}

object ConnectorIntentEngine {
    private const val TAG = "ConnectorIntentEngine"

    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val CONNECTOR_KEYWORDS = Regex(
        "(?iu)\\b(whatsapp|wa|sms|text|message|msg|dm|insta|instagram|email|mail|call|dial|navigate|navigation|route|directions|maps?|chalo|chalna|chal kar|jaana|jana|bhejo|bhej|likho|रास्ता|मैसेज|व्हाट्सएप|ईमेल)\\b"
    )

    fun looksLikeConnectorCommand(query: String): Boolean =
        query.length >= 6 && CONNECTOR_KEYWORDS.containsMatchIn(query)

    /**
     * Prefer the on-device LLM for natural understanding; fall back to the improved
     * deterministic Hinglish parser when the local model server is not running.
     */
    suspend fun parse(
        query: String,
        localEndpoint: String?,
        enabledConnectors: Map<String, Boolean>
    ): ConnectorIntent? = withContext(Dispatchers.IO) {
        val fromLlm = if (!localEndpoint.isNullOrBlank()) {
            parseWithLocalLlm(query, localEndpoint, enabledConnectors)
        } else null
        fromLlm ?: parseDeterministic(query, enabledConnectors)
    }

    private fun parseWithLocalLlm(
        query: String,
        endpoint: String,
        enabledConnectors: Map<String, Boolean>
    ): ConnectorIntent? {
        val base = endpoint.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) return null
        val allowed = listOfNotNull(
            "WHATSAPP".takeIf { enabledConnectors["whatsapp"] != false },
            "SMS".takeIf { enabledConnectors["sms"] != false },
            "INSTAGRAM".takeIf { enabledConnectors["instagram"] != false },
            "EMAIL".takeIf { enabledConnectors["email"] != false },
            "MAPS".takeIf { enabledConnectors["maps"] != false },
            "CALL".takeIf { enabledConnectors["call_manager"] != false || enabledConnectors["dialer"] != false }
        )
        if (allowed.isEmpty()) return null

        val system = """
            You are Goldy's phone-connector router on an Android device.
            Turn the user's Hinglish/English/Hindi command into ONE compact JSON object.
            Allowed action values: ${allowed.joinToString(", ")}, or NONE.
            Rules:
            - For WHATSAPP / SMS / INSTAGRAM / EMAIL: "target" is the recipient contact name, phone number, handle, or email; "message" is the exact message body in the user's own words/language.
            - For MAPS: "target" is the destination place/address; "message" is "".
            - For CALL: "target" is the contact name or phone number; "message" is "".
            - If the command is not a phone connector action, return {"action":"NONE"}.
            - NEVER invent a message body if the user did not specify one.
            Output ONLY raw JSON, no markdown, no explanation.
            Examples:
            "Rahul ko whatsapp pe bhejo ki main 10 min late hoon" => {"action":"WHATSAPP","target":"Rahul","message":"Main 10 min late hoon"}
            "navigate to Airport" => {"action":"MAPS","target":"Airport","message":""}
            "message Mom I am coming home" => {"action":"SMS","target":"Mom","message":"I am coming home"}
            "mujhe Connaught Place chalna hai" => {"action":"MAPS","target":"Connaught Place","message":""}
        """.trimIndent()

        val payload = JSONObject()
            .put("model", "local")
            .put("temperature", 0.0)
            .put("max_tokens", 200)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", query))
            )
            .toString()

        return try {
            val request = Request.Builder()
                .url("$base/v1/chat/completions")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val content = JSONObject(body)
                    .optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content").orEmpty()
                val jsonMatch = Regex("\\{[\\s\\S]*\\}").find(content) ?: return null
                val obj = JSONObject(jsonMatch.value)
                val action = obj.optString("action", "NONE").uppercase().trim()
                if (action == "NONE" || action !in allowed) return null
                val target = obj.optString("target", "").trim().trim('"', '.', ',')
                val message = obj.optString("message", "").trim()
                if (action == "MAPS" && target.isBlank()) return null
                if (action in setOf("WHATSAPP", "SMS", "INSTAGRAM", "EMAIL") &&
                    target.isBlank() && message.isBlank()
                ) return null
                ConnectorIntent(action, target, message, source = "LOCAL LLM")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Local LLM connector routing unavailable, using deterministic parser", e)
            null
        }
    }

    /**
     * Deterministic Hinglish/English parser — fast and works even with no LLM server.
     */
    fun parseDeterministic(
        query: String,
        enabledConnectors: Map<String, Boolean>
    ): ConnectorIntent? {
        val q = query.trim()
        val lower = q.lowercase()

        // ---- Navigation / directions ----
        val navKeyword = Regex(
            "(?iu)\\b(navigate|navigation|route|directions?|go to|drive to|maps|मैप|रास्ता)\\b|\\b(chalna|jaana|jana|chalo|chal kar|chal ke)\\b"
        )
        if (navKeyword.containsMatchIn(q) && (enabledConnectors["maps"] != false)) {
            val destMatch = listOf(
                Regex("(?iu)(?:navigate|directions?|route|go|drive)\\s+(?:to|towards|for)?\\s+(.+)$"),
                Regex("(?iu)(?:maps?|मैप)\\s+(?:kholo|open|pe|par)?\\s*(?:to|for)?\\s+(.+)$"),
                Regex("(?iu)\\b(?:mujhe|main|मुझे|मैं)?\\s*(.+?)\\s+(?:chalna|jaana|jana|chalo|chal kar|chal ke|रास्ता)\\b")
            ).firstNotNullOfOrNull { it.find(q) }
            var dest = destMatch?.groupValues?.get(1)?.trim().orEmpty()
            dest = dest.replace(
                Regex("(?iu)\\b(dikhao|batao|chahiye|kholo|open|please|pls|kal|abhi|hai|है|दिखाओ|खोलो)\\b"),
                " "
            ).trim(' ', ',', '.', '?', '!')
            if (dest.isNotBlank()) {
                return ConnectorIntent("MAPS", target = dest, source = "SMART PARSER")
            }
        }

        // ---- Messaging ----
        val isMsgIntent = Regex(
            "(?iu)\\b(whatsapp|wa|sms|text|message|msg|dm|insta|instagram|email|mail|bhejo|bhej|likho|मैसेज|व्हाट्सएप|ईमेल)\\b"
        ).containsMatchIn(q)
        if (!isMsgIntent) return null

        val action = when {
            Regex("(?iu)\\b(instagram|insta|dm)\\b").containsMatchIn(q) -> "INSTAGRAM"
            Regex("(?iu)\\b(email|mail|ईमेल)\\b").containsMatchIn(q) -> "EMAIL"
            Regex("(?iu)\\b(sms|text)\\b").containsMatchIn(q) -> "SMS"
            else -> "WHATSAPP"
        }
        val key = ConnectorIntent(action).requiredConnectorKey
        if (key != null && enabledConnectors[key] == false) return null

        val separators = "(?:saying|message|text|that|ki|keh|likho|bhejo|bhej\\s*do|bhejde|par|pe|on|about|:|,)"
        val patterns = listOf(
            // "Rahul ko WhatsApp pe bhejo ki main late hoon"
            Regex("(?iu)^\\s*([A-Za-z0-9+@._ -]{2,40}?)\\s+ko\\s+(?:whatsapp|sms|message|msg|dm|insta|email)?\\s*(?:pe|par|on)?\\s*$separators\\s*(.+)$"),
            // "message to Rahul Sharma saying I am late" / "whatsapp to 9876543210 that ..."
            Regex("(?iu)\\b(?:to|ko)\\s+([+@A-Za-z0-9._ -]{2,40}?)\\s+$separators\\s*(.+)$"),
            // "whatsapp Rahul I am late" / "send message 98765... coming now"
            Regex("(?iu)(?:whatsapp|sms|message|msg|text|dm|insta|instagram|email|bhejo|likho)\\s+(?:to\\s+|ko\\s+)?([+@A-Za-z0-9._ -]{1,40}?)\\s+$separators\\s*(.+)$"),
            // "9876543210 saying ..."
            Regex("(?iu)^\\s*(\\+?\\d[\\d\\s-]{8,15})\\s+$separators?\\s*(.+)$")
        )
        var recipient = ""
        var body = ""
        for (regex in patterns) {
            val m = regex.find(q) ?: continue
            val cand = m.groupValues[1].trim().removePrefix("@").trim()
            val candidateBody = m.groupValues.getOrNull(2)?.trim().orEmpty()
            val words = cand.split(Regex("\\s+")).filter { it.isNotBlank() }
            val looksLikeRecipient = cand.any { it.isDigit() } ||
                cand.contains('@') ||
                (words.size <= 4 && words.none {
                    it.lowercase() in setOf("i", "main", "me", "aaj", "kal", "abhi", "the", "a", "an", "and", "aur", "please", "bhejo", "message", "send")
                })
            if (looksLikeRecipient && candidateBody.isNotBlank()) {
                recipient = cand
                body = candidateBody
                break
            }
        }
        if (body.isBlank()) {
            // Free-form draft: "whatsapp saying I'll be late" / "bhejo ki main aa raha hoon"
            body = q.replace(
                Regex("(?iu)^(?:send|bhejo|bhej|likho)?\\s*(?:a\\s+)?(?:whatsapp|sms|text|message|msg|dm|insta|instagram|email|mail|व्हाट्सएप|मैसेज)\\s*(?:message|to|ko|pe|par|on|saying|that|ki)?\\s*"),
                ""
            ).trim()
        }
        if (body.isBlank() && recipient.isBlank()) return null
        return ConnectorIntent(action, target = recipient, message = body, source = "SMART PARSER")
    }
}

/** Convenience for URL-safe destination text used by maps deep links. */
fun encodeMapsDestination(place: String): String = URLEncoder.encode(place, "UTF-8")
