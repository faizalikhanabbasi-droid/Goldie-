package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.util.Base64
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.ViewInAr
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
import com.example.engine.ThreeDModelGenerator
import com.example.engine.ThreeDModelPreset
import com.example.ui.components.StatusPill
import com.example.ui.components.copyTextToClipboard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite

/**
 * Interactive offline 3D Model Studio (pure HTML5 Canvas WebGL-free 3D renderer + .OBJ exporter).
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun ThreeDStudioScreen(
    initialPrompt: String = "",
    onSaveProject: (title: String, prompt: String, htmlContent: String) -> Unit,
    onRunFullscreen: (title: String, htmlContent: String) -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var promptText by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var selectedPreset by remember(initialPrompt) {
        mutableStateOf(
            if (initialPrompt.isNotBlank()) ThreeDModelPreset.detectFromPrompt(initialPrompt)
            else ThreeDModelPreset.CAR
        )
    }
    var htmlContent by remember(selectedPreset, initialPrompt) {
        mutableStateOf(
            ThreeDModelGenerator.generateViewerHtml(
                prompt = promptText.ifBlank { selectedPreset.label },
                preset = selectedPreset
            )
        )
    }
    var modelTitle by remember(selectedPreset, initialPrompt) {
        mutableStateOf(
            promptText.trim().take(36).ifBlank { "${selectedPreset.label} 3D" }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("threed_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "3D Model Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "100% Offline • Interactive 3D + .OBJ Export",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = "OFFLINE 3D", accentColor = GoldAccent)
        }

        // Prompt input + Build button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                placeholder = { Text("e.g., Sports car, robot, planet, sword…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldAccent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("threed_prompt_input")
            )
            Button(
                onClick = {
                    val detected = ThreeDModelPreset.detectFromPrompt(promptText)
                    selectedPreset = detected
                    val title = promptText.trim().take(36).ifBlank { "${detected.label} 3D" }
                    modelTitle = title
                    htmlContent = ThreeDModelGenerator.generateViewerHtml(
                        prompt = promptText.ifBlank { detected.label },
                        preset = detected
                    )
                    onShowToast("Built ${detected.label} 3D model!")
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = PureBlack
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier.testTag("threed_generate_button")
            ) {
                Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Build")
            }
        }

        Spacer(Modifier.height(8.dp))

        // Preset selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThreeDModelPreset.entries.forEach { preset ->
                FilterChip(
                    selected = selectedPreset == preset,
                    onClick = {
                        selectedPreset = preset
                        promptText = preset.label
                        modelTitle = "${preset.label} 3D"
                        htmlContent = ThreeDModelGenerator.generateViewerHtml(preset.label, preset)
                    },
                    label = { Text(preset.label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Live 3D Interactive Canvas WebView
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PureBlack,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, GoldAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        webViewClient = WebViewClient()
                        setBackgroundColor(android.graphics.Color.BLACK)
                        setOnTouchListener { v, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                            false
                        }
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onClip(base64Webm: String) {
                                    val bytes = Base64.decode(base64Webm, Base64.DEFAULT)
                                    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
                                    val f = File(dir, "Goldy_3D_Clip_${System.currentTimeMillis()}.webm")
                                    f.writeBytes(bytes)
                                    val uri = FileProvider.getUriForFile(
                                        ctx,
                                        "${ctx.packageName}.fileprovider",
                                        f
                                    )
                                    val share = Intent.createChooser(
                                        Intent(Intent.ACTION_SEND)
                                            .setType("video/webm")
                                            .putExtra(Intent.EXTRA_STREAM, uri)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                        "Share 3D clip"
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    ctx.startActivity(share)
                                }
                            },
                            "GoldyBridge"
                        )
                        loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                        tag = htmlContent
                    }
                },
                update = { webView ->
                    if (webView.tag != htmlContent) {
                        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                        webView.tag = htmlContent
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.height(10.dp))

        // Bottom actions: Save, Fullscreen, Copy HTML
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    onSaveProject(modelTitle, promptText.ifBlank { selectedPreset.label }, htmlContent)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = PureBlack
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("threed_save_button")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save")
            }
            OutlinedButton(
                onClick = { onRunFullscreen(modelTitle, htmlContent) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("threed_fullscreen_button")
            ) {
                Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Full")
            }
            OutlinedButton(
                onClick = {
                    copyTextToClipboard(context, "Goldy 3D HTML", htmlContent)
                    onShowToast("3D viewer HTML copied!")
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("threed_copy_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy HTML", modifier = Modifier.size(16.dp))
            }
        }
    }
}
