package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.GeneratedProjectEntity
import com.example.engine.ProjectExportHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun ApkConverterScreen(
    savedProjects: List<GeneratedProjectEntity>,
    onReadUri: (Uri) -> Pair<String, String>?,
    onRunWebApp: (title: String, html: String) -> Unit,
    onSaveConvertedApk: (title: String, packageName: String, html: String) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var selectedMode by remember { mutableStateOf(0) } // 0: Paste, 1: Pick File, 2: From Saved
    var appTitle by remember { mutableStateOf("My Converted App") }
    var packageName by remember { mutableStateOf("com.faiz.myconvertedapp") }
    var htmlContent by remember {
        mutableStateOf(
            """<!DOCTYPE html>
<html>
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Goldy Converted App</title>
  <style>
    body { background: #000; color: #fff; font-family: sans-serif; display: grid; place-items: center; min-height: 90vh; text-align: center; margin: 0; padding: 20px; }
    h1 { font-size: 28px; margin-bottom: 12px; }
    p { color: #aaa; margin-bottom: 24px; }
    button { padding: 14px 28px; background: #fff; color: #000; font-weight: bold; border: none; border-radius: 12px; font-size: 16px; cursor: pointer; }
  </style>
</head>
<body>
  <div>
    <h1>Goldy Converted App</h1>
    <p>This web app is packaged and ready to run as an Android APK!</p>
    <button onclick="alert('Hello from your converted APK!')">Test Button</button>
  </div>
</body>
</html>"""
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val result = onReadUri(uri)
            if (result != null) {
                appTitle = result.first
                packageName = "com.faiz." + result.first.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
                htmlContent = result.second
                onShowToast("Loaded: ${result.first}")
            } else {
                onShowToast("Could not find HTML in selected file.")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("apk_converter_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Code/HTML to APK Converter", style = MaterialTheme.typography.titleLarge)
                Text("Convert HTML, code, or ZIP into an installable Android APK", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(label = "BUILDER", accentColor = EmeraldReady)
        }

        // Mode selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedMode == 0,
                onClick = { selectedMode = 0 },
                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Paste Code / HTML") }
            )
            FilterChip(
                selected = selectedMode == 1,
                onClick = { selectedMode = 1 },
                leadingIcon = { Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Pick .HTML or .ZIP File") }
            )
            FilterChip(
                selected = selectedMode == 2,
                onClick = { selectedMode = 2 },
                leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("From Saved Builds") }
            )
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item(key = "config_fields") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = appTitle,
                            onValueChange = {
                                appTitle = it
                                packageName = "com.faiz." + it.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
                            },
                            label = { Text("App Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = packageName,
                            onValueChange = { packageName = it },
                            label = { Text("Package ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (selectedMode == 1) {
                item(key = "file_picker_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Select an HTML or ZIP archive", style = MaterialTheme.typography.titleMedium)
                            Text("Picks .html files or unzips websites automatically", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    filePickerLauncher.launch(
                                        arrayOf("text/html", "application/zip", "application/x-zip-compressed", "text/plain", "*/*")
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Choose File from Phone")
                            }
                        }
                    }
                }
            }

            if (selectedMode == 2) {
                val availableWebsites = savedProjects.filter { it.type == "WEBSITE" || it.type == "APK_CONVERTED" }
                if (availableWebsites.isEmpty()) {
                    item(key = "no_saved") {
                        Text("No saved websites yet. Build one in Website Maker or paste code above!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(availableWebsites, key = { "saved_${it.id}" }) { proj ->
                        Surface(
                            onClick = {
                                appTitle = proj.title
                                packageName = "com.faiz." + proj.title.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
                                htmlContent = if (proj.type == "APK_CONVERTED") {
                                    val match = Regex("const val HTML_CONTENT = \"\"\"\\s*([\\s\\S]*?)\\s*\"\"\"").find(proj.codeContent)
                                    match?.groupValues?.getOrNull(1)?.trim() ?: proj.codeContent
                                } else {
                                    proj.codeContent
                                }
                                onShowToast("Loaded '${proj.title}'")
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Android, contentDescription = null, tint = EmeraldReady)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${proj.type} • ${proj.framework}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Select", color = GoldAccent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            item(key = "code_editor") {
                OutlinedTextField(
                    value = htmlContent,
                    onValueChange = { htmlContent = it },
                    label = { Text("HTML / Web App Source Code") },
                    minLines = 6,
                    maxLines = 14,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = EmeraldReady),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "action_buttons") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onRunWebApp(appTitle, htmlContent) },
                            enabled = htmlContent.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Run as App")
                        }

                        Button(
                            onClick = {
                                onSaveConvertedApk(appTitle, packageName, htmlContent)
                            },
                            enabled = htmlContent.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save APK Project")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                ProjectExportHelper.openHtmlInBrowser(context, appTitle, htmlContent)
                                    .onSuccess(onShowToast)
                                    .onFailure { onShowToast("Could not open browser: ${it.localizedMessage}") }
                            },
                            enabled = htmlContent.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open in Browser")
                        }

                        Button(
                            onClick = {
                                ProjectExportHelper.exportApkProjectZip(context, appTitle, packageName, htmlContent)
                                    .onSuccess(onShowToast)
                                    .onFailure { onShowToast("Export failed: ${it.localizedMessage}") }
                            },
                            enabled = htmlContent.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = PureBlack),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export APK .ZIP")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val projectSource = generateStandaloneApkProjectSource(appTitle, packageName, htmlContent)
                            sharePlainText(context, "$appTitle - Standalone APK Project", projectSource)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Text Source Code")
                    }

                    Text(
                        text = "Tip: Android doesn't include a Gradle/JDK compiler on phones. Export the real APK .ZIP and upload to GitHub Actions (auto-included) or Android Studio to compile an installable .apk!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Fullscreen Sandboxed WebApp Runner inside Goldy
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAppPlayerScreen(
    title: String,
    htmlContent: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureBlack)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close App", tint = PureWhite)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { ProjectExportHelper.openHtmlInBrowser(context, title, htmlContent) }) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = "Open in Browser", tint = PureWhite)
            }
            IconButton(onClick = { webViewInstance?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = PureWhite)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                        webViewInstance = this
                    }
                },
                update = { wv ->
                    webViewInstance = wv
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

fun generateStandaloneApkProjectSource(title: String, packageName: String, htmlCode: String): String {
    val pkgPath = packageName.replace('.', '/')
    return """
// ============================================================================
// STANDALONE ANDROID APK PROJECT CREATED BY GOLDY APK CONVERTER
// App Title: $title
// Package ID: $packageName
// ============================================================================

// ----------------------------------------------------------------------------
// File 1: app/build.gradle.kts
// ----------------------------------------------------------------------------
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "$packageName"
    compileSdk = 34

    defaultConfig {
        applicationId = "$packageName"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}

// ----------------------------------------------------------------------------
// File 2: app/src/main/AndroidManifest.xml
// ----------------------------------------------------------------------------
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

// ----------------------------------------------------------------------------
// File 3: app/src/main/java/$pkgPath/MainActivity.kt
// ----------------------------------------------------------------------------
package $packageName

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {
    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            loadDataWithBaseURL(null, HTML_CONTENT, "text/html", "UTF-8", null)
        }
        setContentView(webView)
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}

// ----------------------------------------------------------------------------
// File 4: Embedded WebApp HTML Payload
// ----------------------------------------------------------------------------
const val HTML_CONTENT = \"\"\"
$htmlCode
\"\"\"

// ----------------------------------------------------------------------------
// File 5: .github/workflows/build-apk.yml (Automatic Cloud APK Compiler)
// ----------------------------------------------------------------------------
// Push this repo to GitHub to have GitHub automatically compile your installable APK!
    """.trimIndent()
}
