package com.example.engine

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Goldy Ultra Pack manager: download the content pack from the GitHub release,
 * import a .zip/.goldypack from the phone (SAF), or export the installed pack.
 * Pack layout: pack.json, 3d_models folder (.obj files), app_blueprints folder (.json files), style_presets folder (.json files), video_presets.json, guide.txt
 */
data class UltraPackInfo(
    val installed: Boolean,
    val version: String?,
    val path: File?,
    val totalFiles: Int,
    val modelCount: Int,
    val blueprintCount: Int,
    val styleCount: Int,
    val videoPresetCount: Int,
    val hasGuide: Boolean
)

object UltraPackManager {

    const val PACK_VERSION = "1.6.0"
    private const val RELEASE_TAG = "v1.6.0"
    const val defaultDownloadUrl: String =
        "https://github.com/faizalikhanabbasi-droid/Goldie-/releases/download/$RELEASE_TAG/Goldy-UltraPack-$RELEASE_TAG.zip"

    fun packDir(context: Context): File = File(context.filesDir, "ultra_pack")

    fun countFiles(dir: File?): Int {
        if (dir == null || !dir.exists()) return 0
        return try {
            dir.walkTopDown().count { it.isFile }
        } catch (e: Exception) {
            0
        }
    }

    fun info(context: Context): UltraPackInfo {
        val dir = packDir(context)
        val manifestFile = File(dir, "pack.json")
        if (!manifestFile.exists()) {
            return UltraPackInfo(false, null, null, 0, 0, 0, 0, 0, false)
        }
        val manifest = runCatching { org.json.JSONObject(manifestFile.readText()) }.getOrNull()
            ?: return UltraPackInfo(false, null, null, 0, 0, 0, 0, 0, false)
        val version = manifest.optString("version", null)
        val modelCount = countFiles(File(dir, "3d_models"))
        val blueprintCount = countFiles(File(dir, "app_blueprints"))
        val styleCount = countFiles(File(dir, "style_presets"))
        val total = countFiles(dir)
        val hasGuide = File(dir, "guide.txt").exists()
        return UltraPackInfo(true, version, dir, total, modelCount, blueprintCount, styleCount, total - modelCount - blueprintCount - styleCount - 1, hasGuide)
    }

    private fun safeTarget(root: File, name: String): File? {
        if (name.startsWith("/") || name.contains("\\")) return null
        val parts = name.split("/")
        if (parts.any { it == ".." || it.isEmpty() }) return null
        return File(root, parts.joinToString("/"))
    }

    private fun extractZip(zipFile: File, root: File) {
        root.mkdirs()
        ZipInputStream(zipFile.inputStream()).use { zis ->
            while (zis.hasNextEntry()) {
                val entry = zis.nextEntry()
                val target = safeTarget(root, entry.name) ?: throw IllegalArgumentException("Unsafe zip path: ${entry.name}")
                if (entry.isDirectory) {
                    target.mkdirs()
                    zis.closeEntry()
                    continue
                }
                target.parentFile?.mkdirs()
                target.outputStream().use { out ->
                    zis.copyTo(out)
                }
                zis.closeEntry()
            }
        }
    }

    fun installFromFile(context: Context, zipFile: File): Result<UltraPackInfo> {
        return try {
            val dir = packDir(context)
            dir.mkdirs()
            extractZip(zipFile, dir)
            val manifest = File(dir, "pack.json")
            if (!manifest.exists()) {
                return Result.failure(IllegalStateException("pack.json missing in Ultra Pack zip."))
            }
            Result.success(info(context))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        url: String,
        onProgress: (Int) -> Unit
    ): Result<UltraPackInfo> = withContext(Dispatchers.IO) {
        try {
            onProgress(0)
            val client = OkHttpClient()
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                throw IllegalStateException("Download failed (HTTP ${response.code})")
            }
            val file = File(context.cacheDir, "Goldy-UltraPack-download.zip")
            response.body?.byteStream()?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Empty download response.")
            onProgress(100)
            installFromFile(context, file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun attachFromUri(context: Context, uri: Uri): Result<UltraPackInfo> = withContext(Dispatchers.IO) {
        try {
            val file = File(context.cacheDir, "Goldy-UltraPack-attach.zip")
            context.contentResolver.openInputStream(uri).use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            installFromFile(context, file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportInstalledPack(context: Context): File? {
        val info = info(context)
        val dir = info.path ?: return null
        val out = File(context.cacheDir, "Goldy-UltraPack-export.zip")
        ZipOutputStream(FileOutputStream(out)).use { zip ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = dir.toPath().relativize(f.toPath()).toString()
                val entry = ZipEntry(rel)
                zip.putNextEntry(entry)
                f.inputStream().use { zip.write(it.readBytes()) }
                zip.closeEntry()
            }
        }
        return out
    }
}
