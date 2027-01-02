package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import com.example.data.local.SkillEntity
import com.example.data.repository.GitHubSkillRepository
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class ExternalLinkOutcome(
    val url: String,
    val isGitHub: Boolean,
    val title: String,
    val summaryText: String,
    val fetchedContentForAi: String,
    val importedSkill: SkillEntity? = null,
    val downloadedFilePath: String? = null,
    val downloadedFileSizeBytes: Long = 0L,
    val badgeLabel: String = "Live Link",
    val success: Boolean = true,
    val errorMessage: String? = null
) {
    fun sizeLabel(): String {
        val b = downloadedFileSizeBytes
        return when {
            b >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", b / (1024f * 1024f))
            b >= 1024L -> "${b / 1024L} KB"
            b > 0L -> "$b B"
            else -> ""
        }
    }
}

/**
 * Real HTTP/HTTPS external link inspector, reader, downloader & GitHub skill importer.
 * Safety: allows only http/https public URLs (blocks loopback/private LAN SSRF),
 * caps download size, sanitizes file names, and never executes downloaded code.
 */
object ExternalLinkEngine {

    private const val MAX_TEXT_BYTES = 512 * 1024L
    private const val MAX_DOWNLOAD_BYTES = 25L * 1024L * 1024L

    private val URL_REGEX = Regex("""https?://[^\s<>"'\]\)]+""", RegexOption.IGNORE_CASE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun extractUrls(text: String): List<String> = URL_REGEX.findAll(text)
        .map { it.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '>', '"', '\'') }
        .filter { it.length > 10 }
        .distinct()
        .toList()

    fun isGitHubUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "github.com" || host == "www.github.com" || host == "raw.githubusercontent.com"
    }

    fun isDownloadOrImportIntent(text: String): Boolean = Regex(
        """(?iu)\b(download|import|install|skill|save|le\s*lo|kar\s*lo|add\s*kar|clone|pull|rakh\s*lo|download\s*kr|use\s*this\s*skill)\b"""
    ).containsMatchIn(text)

    fun isBrowserOpenOnlyIntent(text: String): Boolean {
        val lower = text.lowercase()
        val wantsOpen = Regex("""\b(open in browser|browser mein|browser me|khol do|kholo|launch link|open link)\b""").containsMatchIn(lower)
        val wantsAnalyzeOrSave = Regex("""\b(download|import|install|skill|check|read|padho|batao|summarize|summary|analyze|explain|kya hai|save)\b""").containsMatchIn(lower)
        return wantsOpen && !wantsAnalyzeOrSave
    }

    fun openInBrowser(context: Context, url: String): Boolean {
        if (!isSafePublicHttpUrl(url)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun inspectAndFetch(
        context: Context,
        url: String,
        saveFile: Boolean,
        importAsSkill: Boolean,
        githubRepo: GitHubSkillRepository,
        authToken: String? = null
    ): ExternalLinkOutcome = withContext(Dispatchers.IO) {
        if (!isSafePublicHttpUrl(url)) {
            return@withContext ExternalLinkOutcome(
                url = url,
                isGitHub = false,
                title = "Blocked Link",
                summaryText = "Yeh link safe public HTTP/HTTPS URL nahi hai (local/private addresses security ke liye blocked hain).",
                fetchedContentForAi = "",
                badgeLabel = "Link Blocked",
                success = false,
                errorMessage = "Unsupported or private URL"
            )
        }

        if (isGitHubUrl(url)) {
            handleGitHubLink(context, url, saveFile, importAsSkill, githubRepo, authToken)
        } else {
            handleGenericExternalLink(context, url, saveFile)
        }
    }

    private suspend fun handleGitHubLink(
        context: Context,
        url: String,
        saveFile: Boolean,
        importAsSkill: Boolean,
        githubRepo: GitHubSkillRepository,
        authToken: String?
    ): ExternalLinkOutcome {
        val parsed = parseGitHubTarget(url)
        val token = authToken?.trim()?.takeIf { it.isNotEmpty() }

        // 1. Try real skill import when requested
        val importedSkill = if (importAsSkill) {
            githubRepo.importSkillFromUrl(url, token).getOrNull()
        } else null

        // 2. Fetch live repository metadata & directory listing
        var repoTitle = parsed?.let { "${it.owner}/${it.repo}" } ?: "GitHub Link"
        var repoDesc = ""
        var stars = 0
        var language = ""
        var defaultBranch = parsed?.branch ?: "main"
        val fileNames = mutableListOf<String>()
        var readmeSnippet = ""

        if (parsed != null && !parsed.isRaw) {
            val metaBody = fetchSmallText("https://api.github.com/repos/${parsed.owner}/${parsed.repo}", token, isGitHubApi = true)
            if (metaBody != null) {
                runCatching {
                    val j = JSONObject(metaBody)
                    repoTitle = j.optString("full_name").ifBlank { repoTitle }
                    repoDesc = j.optString("description").take(260)
                    stars = j.optInt("stargazers_count", 0)
                    language = j.optString("language").ifBlank { "" }
                    defaultBranch = j.optString("default_branch").ifBlank { defaultBranch }
                }
            }

            val ref = parsed.branch ?: defaultBranch
            val contentsPath = if (parsed.subPath.isNotBlank()) {
                "https://api.github.com/repos/${parsed.owner}/${parsed.repo}/contents/${parsed.subPath}?ref=$ref"
            } else {
                "https://api.github.com/repos/${parsed.owner}/${parsed.repo}/contents?ref=$ref"
            }
            val contentsBody = fetchSmallText(contentsPath, token, isGitHubApi = true)
            if (contentsBody != null && contentsBody.trimStart().startsWith("[")) {
                runCatching {
                    val arr = JSONArray(contentsBody)
                    for (i in 0 until minOf(arr.length(), 18)) {
                        val obj = arr.getJSONObject(i)
                        val name = obj.optString("name")
                        val type = obj.optString("type")
                        if (name.isNotBlank()) {
                            fileNames.add(if (type == "dir") "$name/" else name)
                        }
                    }
                }
            }

            // Try README / SKILL.md directly from raw.githubusercontent.com (no API rate limit!)
            val prefix = if (parsed.subPath.isNotBlank()) "${parsed.subPath.trim('/')}/" else ""
            val branches = listOfNotNull(parsed.branch, defaultBranch, "main", "master").distinct()
            val candidates = buildList {
                for (br in branches) {
                    add("https://raw.githubusercontent.com/${parsed.owner}/${parsed.repo}/$br/${prefix}SKILL.md")
                    add("https://raw.githubusercontent.com/${parsed.owner}/${parsed.repo}/$br/${prefix}skill.json")
                    add("https://raw.githubusercontent.com/${parsed.owner}/${parsed.repo}/$br/${prefix}README.md")
                    if (prefix.isNotEmpty()) {
                        add("https://raw.githubusercontent.com/${parsed.owner}/${parsed.repo}/$br/README.md")
                    }
                }
            }
            for (cand in candidates) {
                val txt = fetchSmallText(cand, token, isGitHubApi = false)
                if (!txt.isNullOrBlank()) {
                    readmeSnippet = txt.take(2600)
                    break
                }
            }
        } else {
            // Direct raw.githubusercontent.com or blob URL
            val rawUrl = toRawUrlIfBlob(url)
            readmeSnippet = fetchSmallText(rawUrl, token, isGitHubApi = false).orEmpty().take(2600)
        }

        // 3. Download real repo ZIP or raw file into app-specific GoldyDownloads/ when requested
        var downloadedPath: String? = null
        var downloadedSize = 0L
        if (saveFile && parsed != null) {
            val downloadUrl = if (parsed.isBlob || parsed.isRaw) {
                toRawUrlIfBlob(url)
            } else {
                val br = parsed.branch ?: defaultBranch
                "https://codeload.github.com/${parsed.owner}/${parsed.repo}/zip/refs/heads/$br"
            }
            val fileName = if (parsed.isBlob || parsed.isRaw) {
                sanitizeFileName(url.substringAfterLast('/').substringBefore('?').ifBlank { "${parsed.repo}.txt" })
            } else {
                sanitizeFileName("${parsed.repo}-${parsed.branch ?: defaultBranch}.zip")
            }
            val saved = downloadToAppDownloads(context, downloadUrl, fileName, token)
            if (saved != null) {
                downloadedPath = saved.first.absolutePath
                downloadedSize = saved.second
            }
        }

        val effectiveSkill = importedSkill ?: if (importAsSkill && (readmeSnippet.isNotBlank() || repoDesc.isNotBlank() || fileNames.isNotEmpty())) {
            val cleanTitle = repoTitle.substringAfter('/').replace('-', ' ').replace('_', ' ')
                .split(' ').filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } }
                .take(48)
            val skillBody = buildString {
                if (repoDesc.isNotBlank()) append(repoDesc).append("\n\n")
                if (fileNames.isNotEmpty()) append("Files: ").append(fileNames.joinToString(", ")).append("\n\n")
                if (readmeSnippet.isNotBlank()) append(readmeSnippet.take(1800))
            }.trim().ifBlank { "Imported from $url" }
            SkillEntity(
                name = cleanTitle.ifBlank { "GitHub Skill" },
                description = repoDesc.ifBlank { "Skill imported from $repoTitle" }.take(220),
                category = "GITHUB",
                triggerKeywords = cleanTitle.lowercase(),
                instructions = skillBody.take(2400),
                sourceUrl = url,
                isEnabled = true,
                isBuiltIn = false
            )
        } else null

        val gotAnyData = effectiveSkill != null || downloadedPath != null ||
            repoDesc.isNotBlank() || fileNames.isNotEmpty() || readmeSnippet.isNotBlank()

        if (!gotAnyData) {
            return ExternalLinkOutcome(
                url = url,
                isGitHub = true,
                title = repoTitle,
                summaryText = "GitHub repo `$repoTitle` abhi access nahi ho paya (private ho sakta hai ya internet/rate-limit issue hai). Agar repo private hai to Skills → GitHub Skills mein Token add karein Sir.",
                fetchedContentForAi = "",
                badgeLabel = "GitHub Error",
                success = false,
                errorMessage = "Could not fetch repository"
            )
        }

        val summary = buildString {
            append("GitHub Check Complete — **$repoTitle**")
            val metaParts = listOfNotNull(
                language.takeIf { it.isNotBlank() },
                if (stars > 0) "★ $stars" else null
            )
            if (metaParts.isNotEmpty()) append(" (${metaParts.joinToString(" • ")})")
            append("\n")
            if (repoDesc.isNotBlank()) append(repoDesc).append("\n")
            if (fileNames.isNotEmpty()) {
                append("\nFiles found: ").append(fileNames.take(12).joinToString(", "))
                if (fileNames.size > 12) append(" (+${fileNames.size - 12} more)")
                append("\n")
            }
            if (effectiveSkill != null) {
                append("\n✅ Skill imported into Goldy → Skills: **${effectiveSkill.name}**")
            }
            if (downloadedPath != null) {
                val fileName = File(downloadedPath).name
                val sizeText = when {
                    downloadedSize >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", downloadedSize / (1024f * 1024f))
                    downloadedSize >= 1024L -> "${downloadedSize / 1024L} KB"
                    else -> "$downloadedSize B"
                }
                append("\n✅ Downloaded: **$fileName** ($sizeText) in Downloads/GoldyDownloads/")
            }
            if (readmeSnippet.isNotBlank()) {
                val preview = readmeSnippet
                    .replace(Regex("```[\\s\\S]*?```"), "")
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.startsWith("![") }
                    .take(4)
                    .joinToString(" ")
                    .take(320)
                if (preview.isNotBlank()) {
                    append("\n\nPreview: ").append(preview)
                }
            }
        }.trim()

        val aiContext = buildString {
            append("[Fetched Live GitHub Link: $url]\n")
            append("Repo: $repoTitle | Branch: $defaultBranch")
            if (language.isNotBlank()) append(" | Language: $language")
            if (stars > 0) append(" | Stars: $stars")
            append("\n")
            if (repoDesc.isNotBlank()) append("Description: $repoDesc\n")
            if (fileNames.isNotEmpty()) append("Files: ${fileNames.joinToString(", ")}\n")
            if (effectiveSkill != null) append("Skill Imported Status: YES — saved to Goldy Skills as '${effectiveSkill.name}'\n")
            if (downloadedPath != null) append("File Downloaded Status: YES — saved ${File(downloadedPath).name} ($downloadedSize bytes)\n")
            if (readmeSnippet.isNotBlank()) append("README / Skill Content:\n${readmeSnippet.take(2200)}\n")
        }

        val badge = when {
            effectiveSkill != null && downloadedPath != null -> "Skill + ZIP Saved"
            effectiveSkill != null -> "GitHub Skill Saved"
            downloadedPath != null -> "GitHub Downloaded"
            else -> "GitHub Live"
        }

        return ExternalLinkOutcome(
            url = url,
            isGitHub = true,
            title = repoTitle,
            summaryText = summary,
            fetchedContentForAi = aiContext,
            importedSkill = effectiveSkill,
            downloadedFilePath = downloadedPath,
            downloadedFileSizeBytes = downloadedSize,
            badgeLabel = badge,
            success = true
        )
    }

    private fun handleGenericExternalLink(
        context: Context,
        url: String,
        saveFile: Boolean
    ): ExternalLinkOutcome {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) GoldyAssistant/1.0")
                .header("Accept", "text/html,application/xhtml+xml,application/json,text/plain,*/*;q=0.8")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return ExternalLinkOutcome(
                        url = url,
                        isGitHub = false,
                        title = "HTTP ${resp.code}",
                        summaryText = "Link open karke check kiya, lekin server ne HTTP ${resp.code} return kiya.",
                        fetchedContentForAi = "",
                        badgeLabel = "HTTP ${resp.code}",
                        success = false,
                        errorMessage = "HTTP ${resp.code}"
                    )
                }
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val isTextLike = contentType.contains("text") || contentType.contains("json") ||
                    contentType.contains("xml") || contentType.contains("javascript") ||
                    contentType.contains("markdown") || contentType.isBlank()
                val rawName = sanitizeFileName(
                    url.substringAfterLast('/').substringBefore('?').ifBlank { "goldy_download" }
                        .let { name ->
                            if ('.' in name) name
                            else when {
                                contentType.contains("json") -> "$name.json"
                                contentType.contains("html") -> "$name.html"
                                contentType.contains("pdf") -> "$name.pdf"
                                contentType.contains("zip") -> "$name.zip"
                                contentType.contains("png") -> "$name.png"
                                contentType.contains("jpeg") || contentType.contains("jpg") -> "$name.jpg"
                                else -> "$name.txt"
                            }
                        }
                )

                var downloadedPath: String? = null
                var downloadedSize = 0L
                val readableText: String
                val pageTitle: String

                if (saveFile || !isTextLike) {
                    val outDir = downloadsDir(context)
                    val outFile = File(outDir, rawName)
                    var total = 0L
                    val bodyStream = resp.body?.byteStream()
                    if (bodyStream != null) {
                        FileOutputStream(outFile).use { fos ->
                            val buf = ByteArray(8192)
                            while (true) {
                                val read = bodyStream.read(buf)
                                if (read == -1) break
                                total += read
                                if (total > MAX_DOWNLOAD_BYTES) break
                                fos.write(buf, 0, read)
                            }
                        }
                        downloadedPath = outFile.absolutePath
                        downloadedSize = outFile.length()
                    }
                    if (isTextLike && downloadedPath != null) {
                        val rawText = runCatching { File(downloadedPath).readText(Charsets.UTF_8).take(MAX_TEXT_BYTES.toInt()) }.getOrDefault("")
                        pageTitle = extractHtmlTitle(rawText) ?: rawName
                        readableText = if (contentType.contains("html")) stripHtml(rawText).take(2600) else rawText.take(2600)
                    } else {
                        pageTitle = rawName
                        readableText = "Downloaded binary file ($contentType, $downloadedSize bytes)."
                    }
                } else {
                    val rawText = resp.body?.source()?.let { src ->
                        src.request(MAX_TEXT_BYTES)
                        src.buffer.readUtf8(minOf(src.buffer.size, MAX_TEXT_BYTES))
                    }.orEmpty()
                    pageTitle = extractHtmlTitle(rawText) ?: URI(url).host.orEmpty().ifBlank { "Web Link" }
                    readableText = if (contentType.contains("html")) stripHtml(rawText).take(2600) else rawText.take(2600)
                }

                val summary = buildString {
                    append("Link Checked — **$pageTitle**\n")
                    if (downloadedPath != null) {
                        val sz = when {
                            downloadedSize >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", downloadedSize / (1024f * 1024f))
                            downloadedSize >= 1024L -> "${downloadedSize / 1024L} KB"
                            else -> "$downloadedSize B"
                        }
                        append("✅ Downloaded: **${File(downloadedPath).name}** ($sz) in Downloads/GoldyDownloads/\n")
                    }
                    if (readableText.isNotBlank()) {
                        append("\n").append(readableText.take(450))
                        if (readableText.length > 450) append("…")
                    }
                }.trim()

                val aiContext = buildString {
                    append("[Fetched Live External Link: $url]\n")
                    append("Title: $pageTitle | Content-Type: $contentType\n")
                    if (downloadedPath != null) append("Saved locally: ${File(downloadedPath).name} ($downloadedSize bytes)\n")
                    append("Extracted Content:\n${readableText.take(2400)}\n")
                }

                ExternalLinkOutcome(
                    url = url,
                    isGitHub = false,
                    title = pageTitle,
                    summaryText = summary,
                    fetchedContentForAi = aiContext,
                    downloadedFilePath = downloadedPath,
                    downloadedFileSizeBytes = downloadedSize,
                    badgeLabel = if (downloadedPath != null) "Link Saved" else "Live Link",
                    success = true
                )
            }
        } catch (e: Exception) {
            ExternalLinkOutcome(
                url = url,
                isGitHub = false,
                title = "Fetch Failed",
                summaryText = "Link check karte waqt error aaya: ${e.localizedMessage ?: "network error"}",
                fetchedContentForAi = "",
                badgeLabel = "Link Error",
                success = false,
                errorMessage = e.localizedMessage
            )
        }
    }

    private fun fetchSmallText(url: String, token: String?, isGitHubApi: Boolean): String? {
        return runCatching {
            val accept = if (isGitHubApi) "application/vnd.github+json" else "text/plain, application/json;q=0.9"
            val req = Request.Builder()
                .url(url)
                .header("Accept", accept)
                .header("User-Agent", "GoldyAndroidAssistant/1.0")
                .apply {
                    if (token != null && isGitHubUrl(url)) header("Authorization", "Bearer $token")
                }
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.source()?.let { src ->
                    src.request(MAX_TEXT_BYTES)
                    src.buffer.readUtf8(minOf(src.buffer.size, MAX_TEXT_BYTES))
                }
            }
        }.getOrNull()
    }

    private fun downloadToAppDownloads(
        context: Context,
        url: String,
        fileName: String,
        token: String?
    ): Pair<File, Long>? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GoldyAndroidAssistant/1.0")
                .apply {
                    if (token != null && isGitHubUrl(url)) header("Authorization", "Bearer $token")
                }
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val outFile = File(downloadsDir(context), fileName)
                val input = resp.body?.byteStream() ?: return@use null
                var total = 0L
                FileOutputStream(outFile).use { fos ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > MAX_DOWNLOAD_BYTES) break
                        fos.write(buf, 0, read)
                    }
                }
                if (outFile.length() > 0L) outFile to outFile.length() else null
            }
        }.getOrNull()
    }

    private fun downloadsDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = File(base, "GoldyDownloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private data class GitHubTarget(
        val owner: String,
        val repo: String,
        val branch: String? = null,
        val subPath: String = "",
        val isBlob: Boolean = false,
        val isRaw: Boolean = false
    )

    private fun parseGitHubTarget(url: String): GitHubTarget? {
        val rawMatch = Regex("""^https?://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.*)$""", RegexOption.IGNORE_CASE)
            .find(url)
        if (rawMatch != null) {
            val (owner, repo, branch, path) = rawMatch.destructured
            return GitHubTarget(owner, repo, branch, path, isBlob = true, isRaw = true)
        }
        val treeOrBlob = Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/(tree|blob)/([^/?#]+)(?:/([^?#]*))?""", RegexOption.IGNORE_CASE)
            .find(url)
        if (treeOrBlob != null) {
            val (owner, repo, kind, branch, sub) = treeOrBlob.destructured
            return GitHubTarget(owner, repo.removeSuffix(".git"), branch, sub.trim('/'), isBlob = kind.equals("blob", true))
        }
        val plain = Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/?#]+)""", RegexOption.IGNORE_CASE)
            .find(url)
        if (plain != null) {
            val (owner, repo) = plain.destructured
            return GitHubTarget(owner, repo.removeSuffix(".git"))
        }
        return null
    }

    private fun toRawUrlIfBlob(url: String): String {
        val blobMatch = Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
            .find(url)
        return if (blobMatch != null) {
            val (owner, repo, branch, path) = blobMatch.destructured
            "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        } else url
    }

    private fun isSafePublicHttpUrl(rawUrl: String): Boolean {
        return runCatching {
            val uri = URI(rawUrl)
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme != "http" && scheme != "https") return false
            val host = uri.host?.lowercase().orEmpty()
            if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
            val addrs = InetAddress.getAllByName(host)
            addrs.none { it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress || it.isAnyLocalAddress }
        }.getOrDefault(false)
    }

    private fun extractHtmlTitle(html: String): String? =
        Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.take(90)

    private fun stripHtml(html: String): String = html
        .replace(Regex("""<(script|style|noscript)[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""<[^>]+>"""), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').take(80).ifBlank { "goldy_file" }
}
