package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val TAG = "ProjectExportHelper"

object ProjectExportHelper {

    private fun safeFileName(raw: String, fallback: String): String =
        raw.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { fallback }

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun authority(context: Context): String = "${context.packageName}.fileprovider"

    private fun writeHtmlFile(context: Context, title: String, html: String): File {
        val file = File(exportsDir(context), "${safeFileName(title, "goldy_website")}.html")
        val normalized = if (html.contains("<html", ignoreCase = true) || html.contains("<!doctype", ignoreCase = true)) {
            html
        } else {
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$title</title>
            </head>
            <body>
            $html
            </body>
            </html>
            """.trimIndent()
        }
        file.writeText(normalized, Charsets.UTF_8)
        return file
    }

    fun shareFileIntent(context: Context, file: File, mimeType: String): Intent {
        val uri: Uri = FileProvider.getUriForFile(context, authority(context), file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun shareZip(context: Context, file: File): Intent =
        shareFileIntent(context, file, "application/zip")

    fun openHtmlInBrowser(context: Context, title: String, html: String): Result<String> {
        return runCatching {
            val file = writeHtmlFile(context, title, html)
            val uri: Uri = FileProvider.getUriForFile(context, authority(context), file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(viewIntent)
                "Opened ${file.name} in your browser!"
            } catch (e: Exception) {
                Log.w(TAG, "Direct HTML ACTION_VIEW failed, opening share chooser", e)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/html"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Open or Save Website (.html)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                "Choose a browser or app to open ${file.name}."
            }
        }
    }

    fun shareHtmlFile(context: Context, title: String, html: String): Result<String> {
        return runCatching {
            val file = writeHtmlFile(context, title, html)
            val uri = FileProvider.getUriForFile(context, authority(context), file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$title.html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Website HTML").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            "Ready to save/share ${file.name}!"
        }
    }

    /**
     * Builds a real, complete Android Gradle project .zip (with index.html in assets and a
     * GitHub Actions workflow that auto-compiles an installable APK) and opens the share sheet.
     */
    fun exportApkProjectZip(
        context: Context,
        title: String,
        packageName: String,
        htmlOrCode: String
    ): Result<String> {
        return runCatching {
            val cleanPkg = packageName.trim().lowercase()
                .replace(Regex("[^a-z0-9.]"), "")
                .ifBlank { "com.goldy.webapp" }
            val safeName = safeFileName(title, "goldy_app")
            val pkgPath = cleanPkg.replace('.', '/')
            val zipFile = File(exportsDir(context), "${safeName}_apk_project.zip")

            val htmlPayload = if (
                htmlOrCode.contains("<html", ignoreCase = true) ||
                htmlOrCode.contains("<!doctype", ignoreCase = true) ||
                htmlOrCode.contains("<body", ignoreCase = true)
            ) {
                htmlOrCode
            } else {
                // Wrap code snippet cleanly inside a viewer HTML page so the exported app actually runs
                val escaped = htmlOrCode
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$title</title>
                  <style>
                    body { margin:0; padding:16px; background:#060608; color:#fff; font-family:sans-serif; }
                    h1 { color:#E6C36B; font-size:20px; margin:0 0 12px; }
                    pre { background:#111; border:1px solid #333; padding:12px; border-radius:12px; overflow-x:auto; font-size:12px; line-height:1.45; }
                  </style>
                </head>
                <body>
                  <h1>$title</h1>
                  <pre><code>$escaped</code></pre>
                </body>
                </html>
                """.trimIndent()
            }

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                fun put(path: String, content: String) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                put(
                    "settings.gradle.kts",
                    """
                    pluginManagement {
                        repositories { google(); mavenCentral(); gradlePluginPortal() }
                    }
                    dependencyResolutionManagement {
                        repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                        repositories { google(); mavenCentral() }
                    }
                    rootProject.name = "$safeName"
                    include(":app")
                    """.trimIndent()
                )

                put(
                    "build.gradle.kts",
                    """
                    plugins {
                        id("com.android.application") version "8.5.2" apply false
                        id("org.jetbrains.kotlin.android") version "1.9.24" apply false
                    }
                    """.trimIndent()
                )

                put(
                    "gradle.properties",
                    "org.gradle.jvmargs=-Xmx2048m\nandroid.useAndroidX=true\nkotlin.code.style=official\n"
                )

                put(
                    "app/build.gradle.kts",
                    """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                    }
                    android {
                        namespace = "$cleanPkg"
                        compileSdk = 34
                        defaultConfig {
                            applicationId = "$cleanPkg"
                            minSdk = 24
                            targetSdk = 34
                            versionCode = 1
                            versionName = "1.0"
                        }
                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }
                        kotlinOptions { jvmTarget = "17" }
                    }
                    """.trimIndent()
                )

                put(
                    "app/src/main/AndroidManifest.xml",
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <uses-permission android:name="android.permission.INTERNET" />
                        <application
                            android:label="$title"
                            android:allowBackup="true"
                            android:theme="@android:style/Theme.NoTitleBar.Fullscreen">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true"
                                android:configChanges="orientation|screenSize|keyboardHidden">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                    """.trimIndent()
                )

                put(
                    "app/src/main/java/$pkgPath/MainActivity.kt",
                    """
                    package $cleanPkg

                    import android.annotation.SuppressLint
                    import android.app.Activity
                    import android.os.Bundle
                    import android.webkit.WebView
                    import android.webkit.WebViewClient

                    class MainActivity : Activity() {
                        private lateinit var webView: WebView

                        @SuppressLint("SetJavaScriptEnabled")
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            webView = WebView(this).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                webViewClient = WebViewClient()
                                loadUrl("file:///android_asset/index.html")
                            }
                            setContentView(webView)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onBackPressed() {
                            if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
                        }
                    }
                    """.trimIndent()
                )

                put("app/src/main/assets/index.html", htmlPayload)

                put(
                    ".github/workflows/build-apk.yml",
                    """
                    name: Build Installable APK
                    on:
                      push:
                        branches: [ main, master ]
                      workflow_dispatch:
                    jobs:
                      build:
                        runs-on: ubuntu-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-java@v4
                            with:
                              distribution: temurin
                              java-version: '17'
                          - uses: gradle/actions/setup-gradle@v4
                            with:
                              gradle-version: '8.7'
                          - run: gradle :app:assembleDebug --no-daemon
                          - uses: actions/upload-artifact@v4
                            with:
                              name: $safeName-debug-apk
                              path: app/build/outputs/apk/debug/app-debug.apk
                    """.trimIndent()
                )

                put(
                    "README.md",
                    """
                    # $title (Created with Goldy)

                    Android phones cannot compile signed APKs directly on-device without a JDK/Gradle compiler.
                    To get your installable APK in ~2 minutes:

                    1. Unzip this file and upload it to a new GitHub repository.
                    2. Open the **Actions** tab on GitHub → run **Build Installable APK**.
                    3. Download `$safeName-debug-apk` and install `app-debug.apk` on your phone!

                    Or open this folder directly in Android Studio and click **Build → Build APK(s)**.
                    """.trimIndent()
                )
            }

            val uri = FileProvider.getUriForFile(context, authority(context), zipFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$title - Ready-to-Build Android APK Project")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Android project ZIP for $title. Upload to GitHub Actions (included) or open in Android Studio to compile the installable APK."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export APK Project (.zip)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            "Exported ${zipFile.name}! Upload to GitHub Actions or Android Studio to build the APK."
        }
    }
}
