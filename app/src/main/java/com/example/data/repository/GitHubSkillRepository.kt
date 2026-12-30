package com.example.data.repository

import com.example.data.GitHubRepoResult
import com.example.data.local.SkillEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Fetches declarative prompt/command skills from GitHub API or raw URLs.
 * Strictly never downloads or executes binary/DEX/JAR/SO code (Play Policy compliant).
 */
class GitHubSkillRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun searchRepositories(query: String): Result<List<GitHubRepoResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim().ifBlank { "ai assistant skill prompt" }
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "https://api.github.com/search/repositories?q=$encoded&sort=stars&per_page=15"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "GoldyAndroidAssistant/1.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("GitHub API error (${response.code}). Check internet connection or try again.")
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val items = json.optJSONArray("items") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until items.length()) {
                            val obj = items.getJSONObject(i)
                            add(
                                GitHubRepoResult(
                                    fullName = obj.optString("full_name"),
                                    name = obj.optString("name"),
                                    description = obj.optString("description").ifBlank {
                                        "GitHub skill repository"
                                    },
                                    htmlUrl = obj.optString("html_url"),
                                    stars = obj.optInt("stargazers_count", 0),
                                    language = obj.optString("language").ifBlank { "Docs" }
                                )
                            )
                        }
                    }
                }
            }
        }

    suspend fun importSkillFromUrl(rawInput: String): Result<SkillEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = rawInput.trim()
                require(input.isNotEmpty()) { "Enter a GitHub repository URL or owner/repo." }

                // Direct raw file (.md / .txt / .json)
                if (input.startsWith("https://raw.githubusercontent.com/") ||
                    input.endsWith(".json", ignoreCase = true) ||
                    input.endsWith(".md", ignoreCase = true)
                ) {
                    val safeUrl = validateHttpsUrl(input)
                    val content = fetchText(safeUrl)
                    return@runCatching parseRawContentToSkill(content, safeUrl)
                }

                // Parse owner/repo or https://github.com/owner/repo
                val ownerRepo = extractOwnerRepo(input)
                    ?: error("Use format owner/repo or https://github.com/owner/repo")

                // Fetch repository metadata
                val metaJson = JSONObject(
                    fetchText("https://api.github.com/repos/$ownerRepo")
                )
                val repoName = metaJson.optString("name").ifBlank { ownerRepo.substringAfter('/') }
                val description = metaJson.optString("description").ifBlank {
                    "Imported skill from GitHub ($ownerRepo)"
                }
                val defaultBranch = metaJson.optString("default_branch").ifBlank { "main" }
                val htmlUrl = metaJson.optString("html_url").ifBlank { "https://github.com/$ownerRepo" }
                val topicsArray = metaJson.optJSONArray("topics")
                val topics = buildList {
                    add(repoName.lowercase().replace('-', ' ').replace('_', ' '))
                    if (topicsArray != null) {
                        for (i in 0 until minOf(topicsArray.length(), 6)) {
                            add(topicsArray.optString(i).replace('-', ' '))
                        }
                    }
                }.distinct().joinToString(", ")

                // Try fetching SKILL.md, skill.json, or README.md (text only!)
                val readmeText = tryFetchFirst(
                    listOf(
                        "https://raw.githubusercontent.com/$ownerRepo/$defaultBranch/SKILL.md",
                        "https://raw.githubusercontent.com/$ownerRepo/$defaultBranch/skill.json",
                        "https://raw.githubusercontent.com/$ownerRepo/$defaultBranch/README.md"
                    )
                )

                if (readmeText != null && readmeText.trimStart().startsWith("{")) {
                    val parsed = runCatching { parseJsonSkill(readmeText, htmlUrl) }.getOrNull()
                    if (parsed != null) return@runCatching parsed
                }

                val instructions = (readmeText ?: description)
                    .replace(Regex("```[\\s\\S]*?```"), "") // keep concise docs instructions
                    .take(2400)
                    .trim()
                    .ifBlank { description }

                SkillEntity(
                    name = prettifyTitle(repoName),
                    description = description.take(220),
                    category = "GITHUB",
                    triggerKeywords = topics,
                    instructions = instructions,
                    sourceUrl = htmlUrl,
                    isEnabled = true,
                    isBuiltIn = false
                )
            }
        }

    private fun parseRawContentToSkill(content: String, sourceUrl: String): SkillEntity {
        val trimmed = content.trim()
        if (trimmed.startsWith("{")) {
            return parseJsonSkill(trimmed, sourceUrl)
        }
        val firstHeading = Regex("^#\\s+(.+)$", RegexOption.MULTILINE)
            .find(trimmed)?.groupValues?.get(1)?.trim()
        val fileName = sourceUrl.substringAfterLast('/').substringBeforeLast('.').ifBlank { "GitHub Skill" }
        val title = firstHeading?.take(48) ?: prettifyTitle(fileName)
        val bodyLines = trimmed.lines().filter { it.isNotBlank() && !it.startsWith("#") }
        val description = bodyLines.firstOrNull()?.take(200) ?: "Declarative skill imported from GitHub."
        return SkillEntity(
            name = title,
            description = description,
            category = "GITHUB",
            triggerKeywords = title.lowercase(),
            instructions = trimmed.take(2500),
            sourceUrl = sourceUrl,
            isEnabled = true,
            isBuiltIn = false
        )
    }

    private fun parseJsonSkill(jsonText: String, sourceUrl: String): SkillEntity {
        val obj = JSONObject(jsonText)
        val name = obj.optString("name").ifBlank { obj.optString("title").ifBlank { "GitHub Skill" } }
        val description = obj.optString("description").ifBlank { "Imported JSON skill for Goldy." }
        val triggers = when {
            obj.has("triggers") -> {
                val arr = obj.optJSONArray("triggers")
                if (arr != null) (0 until arr.length()).joinToString(", ") { arr.optString(it) }
                else obj.optString("triggers")
            }
            obj.has("keywords") -> obj.optString("keywords")
            else -> name.lowercase()
        }
        val instructions = obj.optString("instructions")
            .ifBlank { obj.optString("prompt") }
            .ifBlank { obj.optString("systemPrompt") }
            .ifBlank { description }
        return SkillEntity(
            name = name.take(48),
            description = description.take(220),
            category = "GITHUB",
            triggerKeywords = triggers.ifBlank { name.lowercase() },
            instructions = instructions.take(2500),
            sourceUrl = sourceUrl,
            isEnabled = true,
            isBuiltIn = false
        )
    }

    private fun tryFetchFirst(urls: List<String>): String? {
        for (url in urls) {
            val text = runCatching { fetchText(url) }.getOrNull()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json, text/plain;q=0.9")
            .header("User-Agent", "GoldyAndroidAssistant/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} fetching $url")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun extractOwnerRepo(input: String): String? {
        val cleaned = input
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
            .removeSuffix(".git")
        val parts = cleaned.split('/')
        if (parts.size < 2) return null
        val owner = parts[0].trim()
        val repo = parts[1].trim()
        val safeRegex = Regex("^[A-Za-z0-9._-]+$")
        return if (safeRegex.matches(owner) && safeRegex.matches(repo)) "$owner/$repo" else null
    }

    private fun validateHttpsUrl(url: String): String {
        require(url.startsWith("https://")) { "Only HTTPS GitHub URLs are supported." }
        return url
    }

    private fun prettifyTitle(raw: String): String =
        raw.replace('-', ' ').replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }.take(48)
}
