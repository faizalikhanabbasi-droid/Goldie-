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

    suspend fun searchLiveWeb(rawQuery: String, preferHindi: Boolean = false): WebSearchResult? =
        withContext(Dispatchers.IO) {
            val cleanQuery = rawQuery
                .replace(Regex("(?iu)^(please\\s+|goldy\\s+)?(search|google|explore|lookup|find|browse|tell me about|who is|what is|what are|internet par|web par)\\s+(the\\s+|internet\\s+for\\s+|web\\s+for\\s+|for\\s+|about\\s+)?"), "")
                .replace(Regex("[?!.]+$"), "")
                .trim()
            if (cleanQuery.length < 2) return@withContext null

            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")

            // 1. DuckDuckGo Instant Answer API (concise factual answers)
            runCatching {
                val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
                val jsonText = httpGet(ddgUrl)
                if (!jsonText.isNullOrBlank()) {
                    val json = JSONObject(jsonText)
                    val abstractText = json.optString("AbstractText").trim()
                    if (abstractText.isNotEmpty()) {
                        return@withContext WebSearchResult(
                            title = json.optString("Heading").ifBlank { cleanQuery },
                            summary = abstractText.take(520),
                            sourceUrl = json.optString("AbstractURL").takeIf { it.isNotBlank() }
                        )
                    }
                    val answer = json.optString("Answer").trim()
                    if (answer.isNotEmpty()) {
                        return@withContext WebSearchResult(
                            title = cleanQuery,
                            summary = answer.take(400),
                            sourceUrl = "https://duckduckgo.com/?q=$encoded"
                        )
                    }
                }
            }.onFailure { Log.w(TAG, "DDG lookup failed", it) }

            // 2. Wikipedia Summary API (Hindi first if Hindi selected, else English)
            val wikiHosts = if (preferHindi) listOf("hi.wikipedia.org", "en.wikipedia.org") else listOf("en.wikipedia.org", "hi.wikipedia.org")
            for (host in wikiHosts) {
                runCatching {
                    val searchUrl = "https://$host/w/api.php?action=opensearch&search=$encoded&limit=1&namespace=0&format=json"
                    val searchJson = httpGet(searchUrl)
                    if (!searchJson.isNullOrBlank()) {
                        val arr = org.json.JSONArray(searchJson)
                        val titles = arr.optJSONArray(1)
                        val bestTitle = titles?.optString(0)?.takeIf { it.isNotBlank() }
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
                    }
                }.onFailure { Log.w(TAG, "Wikipedia lookup failed on $host", it) }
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
