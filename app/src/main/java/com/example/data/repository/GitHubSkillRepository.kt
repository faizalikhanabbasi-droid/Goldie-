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

    suspend fun searchRepositories(
        query: String,
        authToken: String? = null
    ): Result<List<GitHubRepoResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim().ifBlank { "ai assistant skill prompt" }
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "https://api.github.com/search/repositories?q=$encoded&sort=stars&per_page=15"
                val token = authToken?.trim()?.takeIf { it.isNotEmpty() }
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "GoldyAndroidAssistant/1.0")
                    .apply {
                        if (token != null) header("Authorization", "Bearer $token")
                    }
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val remaining = response.header("X-RateLimit-Remaining")
                        val message = when {
                            response.code == 403 && remaining == "0" ->
                                "GitHub rate limit reached (HTTP 403) on this network IP. Wait a few minutes, switch network, or add a GitHub token below."
                            response.code == 403 ->
                                "GitHub blocked this search request (HTTP 403). Try again shortly or add a GitHub token below."
                            response.code == 401 ->
                                "Invalid GitHub token (HTTP 401). Please check your token and try again."
                            else ->
                                "GitHub API error (${response.code}). Check internet connection or try again."
                        }
                        error(message)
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

    suspend fun importSkillFromUrl(
        rawInput: String,
        authToken: String? = null
    ): Result<SkillEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = rawInput.trim()
                val token = authToken?.trim()?.takeIf { it.isNotEmpty() }
                require(input.isNotEmpty()) { "Enter a GitHub repository URL or owner/repo." }

                // Convert github.com/owner/repo/blob/branch/path to raw.githubusercontent.com
                val normalizedRawUrl = normalizeGitHubRawUrl(input)
                if (normalizedRawUrl != null) {
                    val content = fetchText(normalizedRawUrl, token, isApi = false)
                    return@runCatching parseRawContentToSkill(content, normalizedRawUrl)
                }

                // Parse owner/repo or https://github.com/owner/repo
                val ownerRepo = extractOwnerRepo(input)
                    ?: error("Use format owner/repo or https://github.com/owner/repo")

                // Try GitHub REST API first for rich metadata (description, topics, default branch)
                var repoName = ownerRepo.substringAfter('/')
                var description = "Imported skill from GitHub ($ownerRepo)"
                var defaultBranch = "main"
                var htmlUrl = "https://github.com/$ownerRepo"
                var topics = repoName.lowercase().replace('-', ' ').replace('_', ' ')
                var apiFailureCode: Int? = null
                var apiRateLimited = false

                val metaResult = runCatching {
                    fetchTextWithStatus("https://api.github.com/repos/$ownerRepo", token, isApi = true)
                }.getOrNull()

                if (metaResult != null && metaResult.code in 200..299 && metaResult.body != null) {
                    val metaJson = JSONObject(metaResult.body)
                    repoName = metaJson.optString("name").ifBlank { repoName }
                    description = metaJson.optString("description").ifBlank { description }
                    defaultBranch = metaJson.optString("default_branch").ifBlank { "main" }
                    htmlUrl = metaJson.optString("html_url").ifBlank { htmlUrl }
                    val topicsArray = metaJson.optJSONArray("topics")
                    topics = buildList {
                        add(repoName.lowercase().replace('-', ' ').replace('_', ' '))
                        if (topicsArray != null) {
                            for (i in 0 until minOf(topicsArray.length(), 6)) {
                                add(topicsArray.optString(i).replace('-', ' '))
                            }
                        }
                    }.distinct().joinToString(", ")
                } else if (metaResult != null) {
                    apiFailureCode = metaResult.code
                    apiRateLimited = metaResult.rateLimited
                }

                // Parse optional /tree/<branch>/<subpath> so subdirectory skills work directly!
                val treeMatch = Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/tree/([^/?#]+)(?:/([^?#]*))?""", RegexOption.IGNORE_CASE)
                    .find(input)
                val treeBranch = treeMatch?.groupValues?.getOrNull(3)?.takeIf { it.isNotBlank() }
                val treeSubPath = treeMatch?.groupValues?.getOrNull(4)?.trim('/').orEmpty()

                // Fallback to raw.githubusercontent.com (bypasses api.github.com 60/hr IP rate limit!)
                val branchesToTry = listOfNotNull(treeBranch, defaultBranch, "main", "master").distinct()
                val rawCandidates = buildList {
                    for (branch in branchesToTry) {
                        if (treeSubPath.isNotEmpty()) {
                            add("https://raw.githubusercontent.com/$ownerRepo/$branch/$treeSubPath/SKILL.md")
                            add("https://raw.githubusercontent.com/$ownerRepo/$branch/$treeSubPath/skill.json")
                            add("https://raw.githubusercontent.com/$ownerRepo/$branch/$treeSubPath/README.md")
                        }
                        add("https://raw.githubusercontent.com/$ownerRepo/$branch/SKILL.md")
                        add("https://raw.githubusercontent.com/$ownerRepo/$branch/skill.json")
                        add("https://raw.githubusercontent.com/$ownerRepo/$branch/README.md")
                    }
                }
                val readmeText = tryFetchFirst(rawCandidates, token)

                // If both API metadata and raw files failed, explain the exact cause clearly
                if (readmeText == null && metaResult?.code !in 200..299) {
                    val err = when {
                        apiFailureCode == 401 ->
                            "Invalid GitHub token (HTTP 401). Check your Personal Access Token and try again."
                        apiFailureCode == 403 && apiRateLimited && token == null ->
                            "GitHub API rate limit reached (HTTP 403) and no public SKILL.md / README.md was found on $ownerRepo. If this repo is Private, tap 'GitHub Token' below and add a token with repo read access."
                        apiFailureCode == 403 || apiFailureCode == 404 ->
                            "Could not access $ownerRepo (HTTP $apiFailureCode). If this repo is Private, tap 'GitHub Token' below and add a read token — or make the repo Public (with a SKILL.md or README.md)."
                        else ->
                            "Could not fetch $ownerRepo from GitHub. Check the repo name, internet connection, or try adding a direct raw SKILL.md URL."
                    }
                    error(err)
                }

                if (readmeText != null && readmeText.trimStart().startsWith("{")) {
                    val parsed = runCatching { parseJsonSkill(readmeText, htmlUrl) }.getOrNull()
                    if (parsed != null) return@runCatching parsed
                }

                val firstHeading = readmeText?.let {
                    Regex("^#\\s+(.+)$", RegexOption.MULTILINE)
                        .find(it)?.groupValues?.get(1)?.trim()
                }
                val displayTitle = prettifyTitle(firstHeading?.take(48)?.ifBlank { repoName } ?: repoName)
                val firstLine = readmeText?.lines()
                    ?.firstOrNull { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("!") }
                    ?.trim()
                val finalDescription = (if (apiFailureCode != null && !firstLine.isNullOrBlank()) firstLine else description)
                    .take(220)

                val instructions = (readmeText ?: description)
                    .replace(Regex("```[\\s\\S]*?```"), "") // keep concise docs instructions
                    .take(2400)
                    .trim()
                    .ifBlank { finalDescription }

                SkillEntity(
                    name = displayTitle,
                    description = finalDescription,
                    category = "GITHUB",
                    triggerKeywords = topics,
                    instructions = instructions,
                    sourceUrl = htmlUrl,
                    isEnabled = true,
                    isBuiltIn = false
                )
            }
        }

    private fun normalizeGitHubRawUrl(input: String): String? {
        if (input.startsWith("https://raw.githubusercontent.com/")) {
            return input
        }
        val blobMatch = Regex("^https?://github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$")
            .find(input)
        if (blobMatch != null) {
            val (owner, repo, branch, path) = blobMatch.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        }
        if (input.startsWith("https://") &&
            (input.endsWith(".json", ignoreCase = true) ||
                input.endsWith(".md", ignoreCase = true) ||
                input.endsWith(".txt", ignoreCase = true))
        ) {
            return input
        }
        return null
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

    private fun tryFetchFirst(urls: List<String>, token: String?): String? {
        for (url in urls) {
            val res = runCatching { fetchTextWithStatus(url, token, isApi = false) }.getOrNull()
            if (res != null && res.code in 200..299 && !res.body.isNullOrBlank()) {
                return res.body
            }
        }
        return null
    }

    private data class HttpFetchResult(
        val code: Int,
        val body: String?,
        val rateLimited: Boolean
    )

    private fun fetchTextWithStatus(url: String, token: String?, isApi: Boolean): HttpFetchResult {
        val accept = if (isApi) "application/vnd.github+json" else "text/plain, application/json;q=0.9"
        val request = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", "GoldyAndroidAssistant/1.0")
            .apply {
                if (token != null) header("Authorization", "Bearer $token")
            }
            .build()
        client.newCall(request).execute().use { response ->
            val remaining = response.header("X-RateLimit-Remaining")
            val body = if (response.isSuccessful) response.body?.string().orEmpty() else null
            return HttpFetchResult(
                code = response.code,
                body = body,
                rateLimited = response.code == 429 || (response.code == 403 && remaining == "0")
            )
        }
    }

    private fun fetchText(url: String, token: String?, isApi: Boolean): String {
        val res = fetchTextWithStatus(url, token, isApi)
        if (res.code !in 200..299 || res.body == null) {
            val hint = when {
                res.code == 401 -> "Invalid GitHub token (HTTP 401)."
                res.code == 403 && res.rateLimited -> "GitHub rate limit reached (HTTP 403). Try again later or add a GitHub token."
                res.code == 403 || res.code == 404 -> "Cannot access URL (HTTP ${res.code}). If it's private, add a GitHub token below."
                else -> "HTTP ${res.code} fetching $url"
            }
            error(hint)
        }
        return res.body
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

    private fun prettifyTitle(raw: String): String =
        raw.replace('-', ' ').replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }.take(48)
}
