package com.example.engine

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class WebSearchResult(
    val title: String,
    val summary: String,
    val sourceUrl: String?,
    val sourceName: String = "Web",
    val publishedAt: String? = null
)

data class LiveWebBundle(
    val query: String,
    val agent: SquadAgentId,
    val fetchedAtLabel: String,
    val items: List<WebSearchResult>
) {
    val isEmpty: Boolean get() = items.isEmpty()

    val badgeLabel: String
        get() {
            val primary = items.firstOrNull()?.sourceName ?: "Web"
            return if (items.size > 1) "Live Web • $primary +${items.size - 1}" else "Live Web • $primary"
        }

    fun toPromptContext(maxChars: Int = 1800): String = buildString {
        appendLine("[Real-Time Web Search for ${agent.displayName} • $fetchedAtLabel]")
        items.forEachIndexed { idx, item ->
            val timePart = item.publishedAt?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            appendLine("[${idx + 1}] [${item.sourceName}] ${item.title}$timePart: ${item.summary}")
            item.sourceUrl?.takeIf { it.isNotBlank() }?.let { appendLine("    Source: $it") }
        }
    }.trim().take(maxChars)

    fun toReadableReply(userName: String, maxItems: Int = 4): String = buildString {
        append("${agent.displayName} • Live Web ($fetchedAtLabel) for $userName:\n\n")
        items.take(maxItems).forEachIndexed { idx, item ->
            val timeTag = item.publishedAt?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            append("${idx + 1}. **${item.title}** [${item.sourceName}$timeTag]\n")
            append("${item.summary}\n")
            item.sourceUrl?.takeIf { it.isNotBlank() }?.let { append("$it\n") }
            if (idx < minOf(items.size, maxItems) - 1) append("\n")
        }
    }.trim()
}

/**
 * Real-time multi-source web search engine powering Goldy, J.A.R.V.I.S., U.L.T.R.O.N.,
 * F.R.I.D.A.Y., and V.I.S.I.O.N. — zero API key required.
 *
 * Sources combined in parallel:
 * - DuckDuckGo Instant Answer & RelatedTopics (facts, formulas, definitions, answers)
 * - Google News RSS (live breaking news, sports scores, releases, current events)
 * - Open-Meteo Geocoding + Forecast (real-time weather/temperature/wind)
 * - Wikipedia REST Summary (EN/HI deep background context)
 * - GitHub Public Search API (live repos/libraries for Jarvis & Vision)
 */
object InternetExplorerService {
    private const val TAG = "InternetExplorerService"
    private const val TIMEOUT_MS = 6000

    private val SEARCH_STOP_WORDS = setOf(
        "please", "goldy", "jarvis", "ultron", "friday", "vision", "hey", "hi", "ok", "okay",
        "search", "google", "explore", "lookup", "find", "browse", "research", "explain",
        "briefly", "summarize", "summary", "tell", "me", "about", "latest", "recent", "new",
        "live", "realtime", "real-time", "current", "today", "aaj", "ki", "ka", "ke", "kya",
        "hai", "and", "or", "the", "a", "an", "my", "for", "of", "in", "on", "to", "with",
        "what", "is", "are", "who", "how", "why", "can", "you", "give", "local", "data",
        "pack", "internet", "web", "par", "pe", "batao", "karo", "dhoondo", "nikalo", "check"
    )

    private val NEWS_INTENT_REGEX = Regex(
        """(?iu)\b(news|khabar|headlines|latest|today|aaj|update|updates|breaking|score|match|cricket|ipl|football|election|price|rate|gold|bitcoin|btc|crypto|stock|nifty|sensex|launch|release|released|trending|viral|2025|2026|2027|abhi|current)\b"""
    )

    private val WEATHER_INTENT_REGEX = Regex(
        """(?iu)\b(weather|mausam|temperature|temp|rain|barish|forecast|humidity|climate)\b"""
    )

    private val TECH_CODE_REGEX = Regex(
        """(?iu)\b(code|coding|kotlin|compose|android|flutter|react|python|javascript|typescript|api|library|sdk|github|repo|framework|bug|error|exception|crash|fix|version|docs|documentation|stack)\b"""
    )

    private val EXPLICIT_WEB_REGEX = Regex(
        """(?iu)\b(search|google|browse|look\s*up|lookup|find\s+online|web\s+search|live\s+search|internet\s+par|web\s+par|research|check\s+online|who\s+is|what\s+is|what\s+are|where\s+is|when\s+is|when\s+did|kaun\s+hai|kya\s+hai|kahan\s+hai|kab\s+hai|kab\s+hua)\b"""
    )

    /**
     * Smart trigger deciding when ANY of the 5 AI agents should fetch fresh real-time web context.
     */
    fun shouldSearchWeb(rawQuery: String, agent: SquadAgentId): Boolean {
        val q = rawQuery.trim()
        if (q.length < 4) return false
        if (EXPLICIT_WEB_REGEX.containsMatchIn(q)) return true
        if (NEWS_INTENT_REGEX.containsMatchIn(q)) return true
        if (WEATHER_INTENT_REGEX.containsMatchIn(q)) return true
        // Jarvis & Vision proactively pull live docs/issues/repos for technical questions
        if ((agent == SquadAgentId.JARVIS || agent == SquadAgentId.VISION) && TECH_CODE_REGEX.containsMatchIn(q)) {
            return true
        }
        // Question marks with substantive content usually benefit from live factual grounding
        if (q.endsWith("?") && q.split(Regex("\\s+")).size >= 3) return true
        return false
    }

    private fun extractKeywords(rawQuery: String): String {
        val cleaned = rawQuery
            .replace(Regex("[^\\p{L}\\p{N}\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val words = cleaned.split(" ").filter { it.isNotBlank() }
        val filtered = words.filter { it.lowercase() !in SEARCH_STOP_WORDS && it.length >= 2 }
        return if (filtered.isNotEmpty()) filtered.joinToString(" ") else cleaned
    }

    private fun extractCleanQuery(rawQuery: String): String =
        rawQuery
            .replace(
                Regex("(?iu)^(please\\s+|hey\\s+|hi\\s+|ok\\s+|okay\\s+)?(goldy|jarvis|ultron|friday|vision)?[\\s,:!.-]*(search|google|explore|lookup|look\\s+up|find|browse|research|check|tell me about|who is|what is|what are|internet par|web par|web search)\\s+(the\\s+|internet\\s+for\\s+|web\\s+for\\s+|for\\s+|about\\s+)?"),
                ""
            )
            .replace(Regex("[?!.]+$"), "")
            .trim()

    private fun extractCityForWeather(rawQuery: String): String {
        val m = Regex("""(?iu)\b(?:in|at|of|for|mein|ka|ki)\s+([a-zA-Z\u0900-\u097F][a-zA-Z\u0900-\u097F\s]{1,24})""").find(rawQuery)
        val raw = m?.groupValues?.get(1)
            ?.replace(Regex("(?iu)\\b(weather|mausam|temperature|temp|today|aaj|now|abhi|forecast|rain|barish)\\b"), "")
            ?.trim()
        if (!raw.isNullOrBlank()) return raw
        val kw = extractKeywords(rawQuery)
        return kw.ifBlank { "Delhi" }
    }

    /**
     * Legacy single-result helper kept backwards compatible.
     */
    suspend fun searchLiveWeb(rawQuery: String, preferHindi: Boolean = false): WebSearchResult? =
        searchLiveWebForAgent(rawQuery, SquadAgentId.GOLDY, preferHindi).items.firstOrNull()

    /**
     * Parallel real-time multi-source web search tailored to the active AI squad agent.
     */
    suspend fun searchLiveWebForAgent(
        rawQuery: String,
        agent: SquadAgentId = SquadAgentId.GOLDY,
        preferHindi: Boolean = false,
        maxResults: Int = 5
    ): LiveWebBundle = withContext(Dispatchers.IO) {
        val cleanQuery = extractCleanQuery(rawQuery)
        val keywordQuery = extractKeywords(rawQuery)
        val primaryQuery = keywordQuery.ifBlank { cleanQuery }.ifBlank { rawQuery.trim() }
        val timestamp = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())

        if (primaryQuery.length < 2) {
            return@withContext LiveWebBundle(rawQuery, agent, timestamp, emptyList())
        }

        val wantsWeather = WEATHER_INTENT_REGEX.containsMatchIn(rawQuery)
        val wantsNews = NEWS_INTENT_REGEX.containsMatchIn(rawQuery) || agent == SquadAgentId.FRIDAY
        val wantsGitHub = (agent == SquadAgentId.JARVIS || agent == SquadAgentId.VISION) &&
            TECH_CODE_REGEX.containsMatchIn(rawQuery)

        val results = mutableListOf<WebSearchResult>()

        coroutineScope {
            val weatherJob = if (wantsWeather) {
                async { fetchLiveWeather(extractCityForWeather(rawQuery)) }
            } else null

            val ddgJob = async { fetchDuckDuckGo(listOf(primaryQuery, cleanQuery).distinct()) }

            val newsJob = if (wantsNews || agent == SquadAgentId.GOLDY) {
                async { fetchGoogleNewsRss(cleanQuery.ifBlank { primaryQuery }, preferHindi) }
            } else null

            val githubJob = if (wantsGitHub) {
                async { fetchGitHubLive(primaryQuery) }
            } else null

            val wikiJob = async { fetchWikipediaSummary(primaryQuery, preferHindi) }

            weatherJob?.await()?.let { results.add(it) }
            results.addAll(ddgJob.await())
            newsJob?.await()?.let { results.addAll(it) }
            githubJob?.await()?.let { results.addAll(it) }
            wikiJob.await()?.let { results.add(it) }
        }

        // Deduplicate by title/summary prefix while keeping priority order
        val seen = mutableSetOf<String>()
        val deduped = results.filter { item ->
            val key = item.title.lowercase().take(40).trim()
            seen.add(key)
        }.take(maxResults)

        LiveWebBundle(
            query = primaryQuery,
            agent = agent,
            fetchedAtLabel = timestamp,
            items = deduped
        )
    }

    private fun fetchLiveWeather(city: String): WebSearchResult? = runCatching {
        val encCity = URLEncoder.encode(city.trim(), "UTF-8")
        val geoJson = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$encCity&count=1&format=json")
            ?: return@runCatching null
        val place = JSONObject(geoJson).optJSONArray("results")?.optJSONObject(0) ?: return@runCatching null
        val lat = place.optDouble("latitude", Double.NaN)
        val lon = place.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return@runCatching null
        val resolvedName = listOfNotNull(
            place.optString("name").takeIf { it.isNotBlank() },
            place.optString("country").takeIf { it.isNotBlank() }
        ).joinToString(", ")

        val weatherUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code&timezone=auto"
        val wJson = httpGet(weatherUrl) ?: return@runCatching null
        val cur = JSONObject(wJson).optJSONObject("current") ?: return@runCatching null
        val temp = cur.optDouble("temperature_2m")
        val feels = cur.optDouble("apparent_temperature")
        val hum = cur.optInt("relative_humidity_2m")
        val wind = cur.optDouble("wind_speed_10m")
        val cond = weatherCodeToLabel(cur.optInt("weather_code"))
        WebSearchResult(
            title = "Live Weather: $resolvedName",
            summary = "$cond • ${temp}°C (feels like ${feels}°C), humidity ${hum}%, wind ${wind} km/h.",
            sourceUrl = "https://open-meteo.com/",
            sourceName = "Open-Meteo",
            publishedAt = "Now"
        )
    }.onFailure { Log.w(TAG, "Weather lookup failed for '$city'", it) }.getOrNull()

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Live conditions"
    }

    private fun fetchDuckDuckGo(candidates: List<String>): List<WebSearchResult> {
        val out = mutableListOf<WebSearchResult>()
        for (query in candidates) {
            if (query.length < 2) continue
            val encoded = URLEncoder.encode(query, "UTF-8")
            runCatching {
                val jsonText = httpGet("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                    ?: return@runCatching
                val json = JSONObject(jsonText)
                val abstractText = json.optString("AbstractText").trim()
                if (abstractText.isNotEmpty()) {
                    out.add(
                        WebSearchResult(
                            title = json.optString("Heading").ifBlank { query },
                            summary = abstractText.take(420),
                            sourceUrl = json.optString("AbstractURL").takeIf { it.isNotBlank() },
                            sourceName = json.optString("AbstractSource").ifBlank { "DuckDuckGo" }
                        )
                    )
                }
                val answer = json.optString("Answer").trim()
                if (answer.isNotEmpty()) {
                    out.add(
                        WebSearchResult(
                            title = "Instant Answer: $query",
                            summary = answer.take(360),
                            sourceUrl = "https://duckduckgo.com/?q=$encoded",
                            sourceName = "DuckDuckGo"
                        )
                    )
                }
                if (out.isEmpty()) {
                    val topics = json.optJSONArray("RelatedTopics")
                    if (topics != null) {
                        for (i in 0 until minOf(topics.length(), 3)) {
                            val item = topics.optJSONObject(i) ?: continue
                            val text = item.optString("Text").trim()
                            if (text.length >= 20) {
                                out.add(
                                    WebSearchResult(
                                        title = text.substringBefore(" - ").take(60).ifBlank { query },
                                        summary = text.take(320),
                                        sourceUrl = item.optString("FirstURL").takeIf { it.isNotBlank() },
                                        sourceName = "DuckDuckGo"
                                    )
                                )
                            }
                        }
                    }
                }
            }.onFailure { Log.w(TAG, "DDG lookup failed for '$query'", it) }
            if (out.isNotEmpty()) break
        }
        return out
    }

    private fun fetchGoogleNewsRss(query: String, preferHindi: Boolean): List<WebSearchResult> = runCatching {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        val localeParams = if (preferHindi) "hl=hi&gl=IN&ceid=IN:hi" else "hl=en-IN&gl=IN&ceid=IN:en"
        val xml = httpGet("https://news.google.com/rss/search?q=$enc&$localeParams") ?: return@runCatching emptyList()
        val items = mutableListOf<WebSearchResult>()
        val itemMatches = Regex("<item>([\\s\\S]*?)</item>").findAll(xml).take(3)
        for (m in itemMatches) {
            val block = m.groupValues[1]
            val title = unescapeXml(Regex("<title>([\\s\\S]*?)</title>").find(block)?.groupValues?.get(1).orEmpty())
                .replace(Regex("^<!\\[CDATA\\[|\\]\\]>$"), "").trim()
            val link = Regex("<link>([\\s\\S]*?)</link>").find(block)?.groupValues?.get(1)?.trim()
            val pubDateRaw = Regex("<pubDate>([\\s\\S]*?)</pubDate>").find(block)?.groupValues?.get(1)?.trim()
            val source = Regex("<source[^>]*>([\\s\\S]*?)</source>").find(block)?.groupValues?.get(1)?.trim()
                ?.let { unescapeXml(it) } ?: "Google News"
            val shortDate = pubDateRaw?.substringAfter(", ")?.substringBefore(" GMT")?.take(17)
            if (title.isNotBlank()) {
                items.add(
                    WebSearchResult(
                        title = title.substringBeforeLast(" - ").trim().ifBlank { title },
                        summary = "Latest report from $source" + (shortDate?.let { " ($it)" } ?: ""),
                        sourceUrl = link?.takeIf { it.startsWith("http") },
                        sourceName = source,
                        publishedAt = shortDate
                    )
                )
            }
        }
        items
    }.onFailure { Log.w(TAG, "Google News RSS failed for '$query'", it) }.getOrDefault(emptyList())

    private fun fetchGitHubLive(query: String): List<WebSearchResult> = runCatching {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        val json = httpGet("https://api.github.com/search/repositories?q=$enc&sort=stars&order=desc&per_page=2")
            ?: return@runCatching emptyList()
        val arr = JSONObject(json).optJSONArray("items") ?: return@runCatching emptyList()
        val out = mutableListOf<WebSearchResult>()
        for (i in 0 until minOf(arr.length(), 2)) {
            val repo = arr.optJSONObject(i) ?: continue
            val name = repo.optString("full_name").takeIf { it.isNotBlank() } ?: continue
            val desc = repo.optString("description").takeIf { it.isNotBlank() && it != "null" } ?: "Active open-source project"
            val stars = repo.optInt("stargazers_count", 0)
            val lang = repo.optString("language").takeIf { it.isNotBlank() && it != "null" } ?: "Code"
            out.add(
                WebSearchResult(
                    title = name,
                    summary = "$desc ($lang • ★$stars)",
                    sourceUrl = repo.optString("html_url").takeIf { it.isNotBlank() },
                    sourceName = "GitHub Live"
                )
            )
        }
        out
    }.onFailure { Log.w(TAG, "GitHub live search failed for '$query'", it) }.getOrDefault(emptyList())

    private fun fetchWikipediaSummary(query: String, preferHindi: Boolean): WebSearchResult? {
        val wikiHosts = if (preferHindi) listOf("hi.wikipedia.org", "en.wikipedia.org") else listOf("en.wikipedia.org", "hi.wikipedia.org")
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (host in wikiHosts) {
            val res = runCatching {
                val searchUrl = "https://$host/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=1&format=json"
                val searchJson = httpGet(searchUrl) ?: return@runCatching null
                val bestTitle = JSONObject(searchJson)
                    .optJSONObject("query")
                    ?.optJSONArray("search")
                    ?.optJSONObject(0)
                    ?.optString("title")
                    ?.takeIf { it.isNotBlank() } ?: return@runCatching null
                val titleSlug = URLEncoder.encode(bestTitle.replace(' ', '_'), "UTF-8")
                val summaryUrl = "https://$host/api/rest_v1/page/summary/$titleSlug"
                val summaryText = httpGet(summaryUrl) ?: return@runCatching null
                val sJson = JSONObject(summaryText)
                val extract = sJson.optString("extract").trim()
                if (extract.isNotEmpty()) {
                    val pageUrl = sJson.optJSONObject("content_urls")
                        ?.optJSONObject("desktop")
                        ?.optString("page")
                    WebSearchResult(
                        title = sJson.optString("title").ifBlank { bestTitle },
                        summary = extract.take(420),
                        sourceUrl = pageUrl,
                        sourceName = if (host.startsWith("hi.")) "Wikipedia HI" else "Wikipedia"
                    )
                } else null
            }.onFailure { Log.w(TAG, "Wikipedia lookup failed on $host for '$query'", it) }.getOrNull()
            if (res != null) return res
        }
        return null
    }

    private fun unescapeXml(raw: String): String =
        raw.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "GoldyAssistant/1.6.3 (Android)")
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }
}
