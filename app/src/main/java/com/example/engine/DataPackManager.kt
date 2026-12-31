package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DataPackStatus(
    val uriString: String? = null,
    val displayName: String? = null,
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val isConnected: Boolean = false,
    val isVerifying: Boolean = false,
    val isTextKnowledge: Boolean = false,
    val indexedChunkCount: Int = 0,
    val statusNote: String = "No external data file selected.",
    val error: String? = null
) {
    val formattedSize: String
        get() = formatDataPackSize(sizeBytes)
}

class DataPackManager(private val context: Context) {
    @Volatile
    private var cachedChunks: List<String> = emptyList()

    @Volatile
    private var cachedFileName: String? = null

    suspend fun connectAndInspect(
        uri: Uri,
        takePermission: Boolean = true
    ): DataPackStatus = withContext(Dispatchers.IO) {
        if (takePermission) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some providers grant temporary read access without persistable flags.
            }
        }
        inspectUri(uri)
    }

    suspend fun reverify(uriString: String): DataPackStatus = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) {
            clearCache()
            return@withContext DataPackStatus()
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext DataPackStatus(
                uriString = uriString,
                isConnected = false,
                statusNote = "Saved file link is invalid.",
                error = "Invalid URI"
            )
        inspectUri(uri)
    }

    fun disconnect(uriString: String?) {
        if (!uriString.isNullOrBlank()) {
            try {
                val uri = Uri.parse(uriString)
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Permission may already be revoked.
            }
        }
        clearCache()
    }

    fun searchKnowledge(query: String, maxMatches: Int = 3): List<String> {
        val chunks = cachedChunks
        if (chunks.isEmpty()) return emptyList()
        val tokens = query.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u097f\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()
        if (tokens.isEmpty()) return emptyList()

        return chunks.mapNotNull { chunk ->
            val lower = chunk.lowercase()
            val score = tokens.count { token -> lower.contains(token) }
            if (score > 0) score to chunk else null
        }
            .sortedByDescending { it.first }
            .take(maxMatches)
            .map { it.second }
    }

    fun cachedSourceLabel(): String = cachedFileName?.take(18) ?: "Data Pack"

    private fun clearCache() {
        cachedChunks = emptyList()
        cachedFileName = null
    }

    private fun inspectUri(uri: Uri): DataPackStatus {
        val resolver = context.contentResolver
        var displayName = "data_pack"
        var sizeBytes = 0L

        val metaOk = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx).ifBlank { displayName }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
        }.isSuccess

        val mimeType = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()

        // Verify the file is actually readable without loading gigabytes into memory.
        val descriptorCheck = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (sizeBytes <= 0L && afd.length > 0L) {
                    sizeBytes = afd.length
                }
                true
            } ?: false
        }

        if (descriptorCheck.getOrDefault(false).not()) {
            clearCache()
            return DataPackStatus(
                uriString = uri.toString(),
                displayName = displayName.takeIf { metaOk },
                sizeBytes = sizeBytes,
                mimeType = mimeType,
                isConnected = false,
                statusNote = "File could not be accessed. It may have been moved, deleted, or permission expired.",
                error = descriptorCheck.exceptionOrNull()?.localizedMessage ?: "Permission denied or file missing"
            )
        }

        val isText = isTextKnowledgeFile(displayName, mimeType)
        if (isText) {
            val chunks = readBoundedKnowledgeChunks(uri)
            cachedChunks = chunks
            cachedFileName = displayName
            return DataPackStatus(
                uriString = uri.toString(),
                displayName = displayName,
                sizeBytes = sizeBytes,
                mimeType = mimeType,
                isConnected = true,
                isTextKnowledge = true,
                indexedChunkCount = chunks.size,
                statusNote = if (chunks.isNotEmpty()) {
                    "Connected and indexed (${chunks.size} searchable sections from up to 512 KB). Goldy will cite matching lines automatically."
                } else {
                    "Connected, but no readable text sections were found."
                }
            )
        } else {
            clearCache()
            return DataPackStatus(
                uriString = uri.toString(),
                displayName = displayName,
                sizeBytes = sizeBytes,
                mimeType = mimeType,
                isConnected = true,
                isTextKnowledge = false,
                indexedChunkCount = 0,
                statusNote = "Connected and verified on disk. Binary/OBB/model packs are linked safely without loading them into RAM; running neural weights (.gguf/.task) offline requires a native inference engine."
            )
        }
    }

    private fun isTextKnowledgeFile(name: String, mimeType: String): Boolean {
        val lower = name.lowercase()
        val extMatch = TEXT_EXTENSIONS.any { lower.endsWith(it) }
        val mimeMatch = mimeType.startsWith("text/") ||
            mimeType == "application/json" ||
            mimeType == "application/xml"
        return extMatch || mimeMatch
    }

    private fun readBoundedKnowledgeChunks(uri: Uri): List<String> {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
                val buffer = CharArray(MAX_READ_CHARS)
                var totalRead = 0
                val sb = StringBuilder()
                while (totalRead < MAX_READ_CHARS) {
                    val remaining = MAX_READ_CHARS - totalRead
                    val count = reader.read(buffer, 0, remaining)
                    if (count <= 0) break
                    sb.append(buffer, 0, count)
                    totalRead += count
                }
                val raw = sb.toString()
                splitIntoChunks(raw)
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun splitIntoChunks(raw: String): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = raw.split(Regex("\\r?\\n\\s*\\r?\\n"))
        for (p in paragraphs) {
            val clean = p.trim().replace(Regex("\\s+"), " ")
            if (clean.length < 12) continue
            if (clean.length <= CHUNK_SIZE) {
                result.add(clean)
            } else {
                var idx = 0
                while (idx < clean.length && result.size < MAX_CHUNKS) {
                    val end = (idx + CHUNK_SIZE).coerceAtMost(clean.length)
                    result.add(clean.substring(idx, end).trim())
                    idx = end
                }
            }
            if (result.size >= MAX_CHUNKS) break
        }
        return result
    }

    private companion object {
        const val MAX_READ_CHARS = 512 * 1024 // 512 KB cap for safe in-memory indexing
        const val CHUNK_SIZE = 480
        const val MAX_CHUNKS = 300
        val TEXT_EXTENSIONS = listOf(
            ".txt", ".md", ".json", ".csv", ".tsv", ".xml", ".yaml", ".yml", ".log"
        )
        val STOP_WORDS = setOf(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
            "have", "has", "had", "what", "when", "where", "which", "who", "how", "why",
            "kya", "hai", "hain", "mujhe", "batao", "mera", "mere", "meri", "about", "into"
        )
    }
}

fun formatDataPackSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        kb >= 1.0 -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}
