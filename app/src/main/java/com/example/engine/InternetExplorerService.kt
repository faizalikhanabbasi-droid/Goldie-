package com.example.engine

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class WebSearchResult(
    val title: String,
    val summary: String,
    val sourceUrl: String?
)

/**
 * Lightweight live internet explorer for Goldy using free public instant-answer APIs
 * (Wikipedia REST Summary + DuckDuckGo Instant Answer). No API key required.
 */
object InternetExplorerService {
    private const val TAG = "InternetExplorerService"
    private const val TIMEOUT_MS = 6500

    private val SEARCH_STOP_WORDS = setOf(
        "please", "goldy", "hey", "search", "google", "explore", "lookup", "find", "browse",
        "research", "explain", "briefly", "summarize", "summary", "tell", "me", "about",
        "latest", "recent", "new", "and", "or", "the", "a", "an", "my", "for", "of", "in",
        "on", "to", "with", "what", "is", "are", "who", "how", "why", "can", "you", "give",
        "local", "data", "pack", "internet", "web", "par", "batao", "karo"
    )

    private fun extractKeywords(rawQuery: String): String {
        val cleaned = rawQuery
            .replace(Regex("[^\\p{L}\\p{N}\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val words = cleaned.split(" ").filter { it.isNotBlank() }
        val filtered = words.filter { it.lowercase() !in SEARCH_STOP_WORDS && it.length >= 2 }
        return if (filtered.isNotEmpty()) filtered.joinToString(" ") else cleaned
    }

    suspend fun searchLiveWeb(rawQuery: String, preferHindi: Boolean = false): WebSearchResult? =
        withContext(Dispatchers.IO) {
            val baseQuery = rawQuery
                .replace(Regex("(?iu)^(please\\s+|goldy\\s+)?(search|google|explore|lookup|find|browse|research|tell me about|who is|what is|what are|internet par|web par)\\s+(the\\s+|internet\\s+for\\s+|web\\s+for\\s+|for\\s+|about\\s+)?"), "")
                .replace(Regex("[?!.]+$"), "")
                .trim()
            val keywordQuery = extractKeywords(rawQuery)
            val candidates = listOf(keywordQuery, baseQuery)
                .map { it.trim() }
                .filter { it.length >= 2 }
                .distinct()
            if (candidates.isEmpty()) return@withContext null

            // 1. DuckDuckGo Instant Answer API (+ RelatedTopics fallback)
            for (query in candidates) {
                val encoded = URLEncoder.encode(query, "UTF-8")
                runCatching {
                    val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
                    val jsonText = httpGet(ddgUrl)
                    if (!jsonText.isNullOrBlank()) {
                        val json = JSONObject(jsonText)
                        val abstractText = json.optString("AbstractText").trim()
                        if (abstractText.isNotEmpty()) {
                            return@withContext WebSearchResult(
                                title = json.optString("Heading").ifBlank { query },
                                summary = abstractText.take(520),
                                sourceUrl = json.optString("AbstractURL").takeIf { it.isNotBlank() }
                            )
                        }
                        val answer = json.optString("Answer").trim()
                        if (answer.isNotEmpty()) {
                            return@withContext WebSearchResult(
                                title = query,
                                summary = answer.take(400),
                                sourceUrl = "https://duckduckgo.com/?q=$encoded"
                            )
                        }
                        val topics = json.optJSONArray("RelatedTopics")
                        if (topics != null) {
                            for (i in 0 until minOf(topics.length(), 4)) {
                                val item = topics.optJSONObject(i) ?: continue
                                val text = item.optString("Text").trim()
                                if (text.length >= 20) {
                                    return@withContext WebSearchResult(
                                        title = query,
                                        summary = text.take(520),
                                        sourceUrl = item.optString("FirstURL").takeIf { it.isNotBlank() }
                                    )
                                }
                            }
                        }
                    }
                }.onFailure { Log.w(TAG, "DDG lookup failed for '$query'", it) }
            }

            // 2. Wikipedia full-text search & summary API (Hindi first if Hindi selected)
            val wikiHosts = if (preferHindi) listOf("hi.wikipedia.org", "en.wikipedia.org") else listOf("en.wikipedia.org", "hi.wikipedia.org")
            for (query in candidates) {
                val encoded = URLEncoder.encode(query, "UTF-8")
                for (host in wikiHosts) {
                    runCatching {
                        val searchUrl = "https://$host/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=1&format=json"
                        val searchJson = httpGet(searchUrl)
                        val bestTitle = if (!searchJson.isNullOrBlank()) {
                            JSONObject(searchJson)
                                .optJSONObject("query")
                                ?.optJSONArray("search")
                                ?.optJSONObject(0)
                                ?.optString("title")
                                ?.takeIf { it.isNotBlank() }
                        } else null
                        if (bestTitle != null) {
                            val titleSlug = URLEncoder.encode(bestTitle.replace(' ', '_'), "UTF-8")
                            val summaryUrl = "https://$host/api/rest_v1/page/summary/$titleSlug"
                            val summaryText = httpGet(summaryUrl)
                            if (!summaryText.isNullOrBlank()) {
                                val sJson = JSONObject(summaryText)
                                val extract = sJson.optString("extract").trim()
                                if (extract.isNotEmpty()) {
                                    val pageUrl = sJson.optJSONObject("content_urls")
                                        ?.optJSONObject("desktop")
                                        ?.optString("page")
                                    return@withContext WebSearchResult(
                                        title = sJson.optString("title").ifBlank { bestTitle },
                                        summary = extract.take(520),
                                        sourceUrl = pageUrl
                                    )
                                }
                            }
                        }
                    }.onFailure { Log.w(TAG, "Wikipedia lookup failed on $host for '$query'", it) }
                }
            }

            null
        }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("User-Agent", "GoldyAssistant/1.0 (Android)")
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }
}
