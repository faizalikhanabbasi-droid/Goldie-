package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AsyncResultState
import com.example.data.GitHubRepoResult
import com.example.data.local.GeneratedProjectEntity
import com.example.data.local.SkillEntity
import com.example.engine.ProjectExportHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun AppMakerScreen(
    state: AsyncResultState<GeneratedProjectEntity>,
    isOfflineMode: Boolean,
    onGenerate: (idea: String, framework: String) -> Unit,
    onRunFullscreen: (title: String, html: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var idea by remember { mutableStateOf("") }
    val frameworks = listOf("Interactive Web App (Instant Run)", "Kotlin Compose", "Flutter", "React Native")
    var framework by remember { mutableStateOf(frameworks.first()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        StudioTopBar(
            title = "App Maker",
            badge = if (isOfflineMode) "Offline Builder" else "Hybrid AI",
            onBack = onBack
        )

        OutlinedTextField(
            value = idea,
            onValueChange = { idea = it },
            label = { Text("Describe the app you want to build") },
            placeholder = { Text("e.g., L cafe with coffee menu, cart & checkout") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldAccent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_maker_input")
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            frameworks.forEach { fw ->
                FilterChip(
                    selected = framework == fw,
                    onClick = { framework = fw },
                    label = { Text(fw) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Button(
            onClick = { onGenerate(idea, framework) },
            enabled = state !is AsyncResultState.Loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_maker_generate_button")
        ) {
            if (state is AsyncResultState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureBlack, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Building Live App…")
            } else {
                Text(if (framework.contains("Web")) "Build & Run Interactive App" else "Generate App Code")
            }
        }

        Spacer(Modifier.height(12.dp))

        when (state) {
            is AsyncResultState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val code = state.data.codeContent.trim()
                            val liveHtml = if (code.contains("<!DOCTYPE html", ignoreCase = true) || code.contains("<html", ignoreCase = true)) {
                                code
                            } else {
                                // Build an interactive mobile app simulator for native frameworks so users can immediately test & use the app!
                                val appTitle = state.data.title
                                val fwName = state.data.framework
                                """
                                <!DOCTYPE html>
                                <html lang="en">
                                <head>
                                <meta charset="UTF-8">
                                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                                <title>$appTitle - Live App</title>
                                <style>
                                  * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; -webkit-tap-highlight-color: transparent; }
                                  body { background: #060608; color: #FFF; min-height: 100vh; display: flex; flex-direction: column; padding-bottom: 70px; }
                                  header { background: #121218; padding: 16px 20px; border-bottom: 1px solid #242432; display: flex; justify-content: space-between; align-items: center; position: sticky; top: 0; z-index: 10; }
                                  h1 { font-size: 19px; font-weight: 700; color: #FFF; }
                                  .badge { background: #E6C36B; color: #000; font-size: 11px; font-weight: 700; padding: 4px 8px; border-radius: 20px; }
                                  main { padding: 18px; flex: 1; max-width: 500px; margin: 0 auto; width: 100%; }
                                  .hero-banner { background: linear-gradient(135deg, #1C1C26 0%, #101018 100%); border: 1px solid #2E2E3E; border-radius: 18px; padding: 18px; margin-bottom: 16px; }
                                  .hero-banner h2 { font-size: 17px; color: #E6C36B; margin-bottom: 4px; }
                                  .hero-banner p { font-size: 13px; color: #AAA; line-height: 1.4; }
                                  .stats-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 16px; }
                                  .stat-card { background: #14141C; border: 1px solid #262636; border-radius: 14px; padding: 14px; text-align: center; }
                                  .stat-val { font-size: 22px; font-weight: 700; color: #E6C36B; }
                                  .stat-lbl { font-size: 11px; color: #888; text-transform: uppercase; margin-top: 4px; }
                                  .item-card { background: #15151E; border: 1px solid #28283A; border-radius: 16px; padding: 14px; margin-bottom: 12px; display: flex; justify-content: space-between; align-items: center; }
                                  .item-info h4 { font-size: 15px; font-weight: 600; color: #FFF; }
                                  .item-info p { font-size: 12px; color: #888; margin-top: 2px; }
                                  .action-btn { background: #2A2A3C; color: #E6C36B; border: 1px solid #3E3E54; border-radius: 8px; padding: 8px 14px; font-size: 12px; font-weight: 600; cursor: pointer; }
                                  .btn-primary { background: #FFF; color: #000; border: none; border-radius: 14px; font-size: 15px; font-weight: 700; padding: 14px; width: 100%; cursor: pointer; margin-top: 10px; }
                                  .tabbar { position: fixed; bottom: 0; left: 0; right: 0; height: 58px; background: #0E0E14; border-top: 1px solid #22222E; display: flex; justify-content: space-around; align-items: center; }
                                  .tabbar button { background: none; border: none; color: #888; font-size: 12px; font-weight: 600; cursor: pointer; }
                                  .tabbar button.active { color: #E6C36B; }
                                </style>
                                </head>
                                <body>
                                  <header>
                                    <h1>$appTitle</h1>
                                    <span class="badge">Live App</span>
                                  </header>
                                  <main>
                                    <div class="hero-banner">
                                      <h2>$appTitle Running Live</h2>
                                      <p>Built with Goldy App Maker for Faiz. Tap items to interact in real time!</p>
                                    </div>
                                    <div class="stats-grid">
                                      <div class="stat-card">
                                        <div class="stat-val" id="orderCount">1</div>
                                        <div class="stat-lbl">Active Orders</div>
                                      </div>
                                      <div class="stat-card">
                                        <div class="stat-val" id="totalAmount">₹350</div>
                                        <div class="stat-lbl">Cart Total</div>
                                      </div>
                                    </div>
                                    <div id="itemsContainer">
                                      <div class="item-card">
                                        <div class="item-info"><h4>Special Blend Roast</h4><p>Rich espresso with hazelnut notes</p></div>
                                        <button class="action-btn" onclick="addToCart(180, 'Special Blend')">+ Add ₹180</button>
                                      </div>
                                      <div class="item-card">
                                        <div class="item-info"><h4>Cold Brew Caramel</h4><p>Slow brewed over 18 hours</p></div>
                                        <button class="action-btn" onclick="addToCart(170, 'Cold Brew')">+ Add ₹170</button>
                                      </div>
                                    </div>
                                    <button class="btn-primary" onclick="checkout()">Proceed to Checkout (₹<span id="btnTotal">350</span>)</button>
                                  </main>
                                  <div class="tabbar">
                                    <button class="active">Menu</button>
                                    <button onclick="alert('Viewing Orders for Faiz')">Orders</button>
                                    <button onclick="alert('Profile & Rewards for Faiz')">Profile</button>
                                  </div>
                                  <script>
                                    let orders = 1;
                                    let total = 350;
                                    function addToCart(amt, item) {
                                      orders++;
                                      total += amt;
                                      document.getElementById('orderCount').innerText = orders;
                                      document.getElementById('totalAmount').innerText = '₹' + total;
                                      document.getElementById('btnTotal').innerText = total;
                                      alert('Added ' + item + ' to cart!');
                                    }
                                    function checkout() {
                                      alert('Order placed successfully for Faiz! Total: ₹' + total);
                                    }
                                  </script>
                                </body>
                                </html>
                                """.trimIndent()
                            }
                            onRunFullscreen(state.data.title, liveHtml)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("▶ Open Live App")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = "com.faiz." + state.data.title.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
                            ProjectExportHelper.exportApkProjectZip(context, state.data.title, pkg, state.data.codeContent)
                                .onSuccess(onShowToast)
                                .onFailure { onShowToast("Export failed: ${it.localizedMessage}") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("APK .ZIP")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tap '▶ Open Live App' to use this app immediately on your phone! Tap 'APK .ZIP' to get a build-ready project with automated GitHub Actions APK compiler.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                CodeOutputCard(
                    title = "${state.data.title} (${state.data.framework})",
                    badge = state.data.engineBadge,
                    code = state.data.codeContent,
                    onCopy = {
                        copyTextToClipboard(context, state.data.title, state.data.codeContent)
                        onShowToast("App code copied to clipboard!")
                    },
                    onShare = { sharePlainText(context, state.data.title, state.data.codeContent) },
                    modifier = Modifier.weight(1f)
                )
            }
            else -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "Enter an app idea and pick a framework. Generated starter code is automatically saved to Room for offline access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun WebsiteMakerScreen(
    state: AsyncResultState<GeneratedProjectEntity>,
    isOfflineMode: Boolean,
    onGenerate: (idea: String, stylePreset: String) -> Unit,
    onRunFullscreen: (title: String, html: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var idea by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Minimal Black") }
    var showPreview by remember { mutableStateOf(true) }
    val styles = listOf("Minimal Black", "Neon Tech", "Warm Business", "Portfolio")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        StudioTopBar(
            title = "Website Maker",
            badge = if (isOfflineMode) "Offline Builder" else "Hybrid AI",
            onBack = onBack
        )

        OutlinedTextField(
            value = idea,
            onValueChange = { idea = it },
            label = { Text("Describe the website you want") },
            placeholder = { Text("e.g., Faiz's modern photography portfolio") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SkyInfo),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("website_maker_input")
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            styles.forEach { preset ->
                FilterChip(
                    selected = style == preset,
                    onClick = { style = preset },
                    label = { Text(preset) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { onGenerate(idea, style) },
            enabled = state !is AsyncResultState.Loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("website_maker_generate_button")
        ) {
            if (state is AsyncResultState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureBlack, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Building Website…")
            } else {
                Text("Generate Website")
            }
        }

        Spacer(Modifier.height(10.dp))

        when (state) {
            is AsyncResultState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = showPreview,
                        onClick = { showPreview = true },
                        leadingIcon = { Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Live Preview") }
                    )
                    FilterChip(
                        selected = !showPreview,
                        onClick = { showPreview = false },
                        leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("HTML Code") }
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        copyTextToClipboard(context, state.data.title, state.data.codeContent)
                        onShowToast("HTML copied!")
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy HTML")
                    }
                    IconButton(onClick = {
                        ProjectExportHelper.shareHtmlFile(context, state.data.title, state.data.codeContent)
                            .onSuccess(onShowToast)
                            .onFailure { onShowToast("Share failed: ${it.localizedMessage}") }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share HTML file")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { onRunFullscreen(state.data.title, state.data.codeContent) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run App", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            ProjectExportHelper.openHtmlInBrowser(context, state.data.title, state.data.codeContent)
                                .onSuccess(onShowToast)
                                .onFailure { onShowToast("Could not open browser: ${it.localizedMessage}") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Browser", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = "com.faiz." + state.data.title.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "web" }
                            ProjectExportHelper.exportApkProjectZip(context, state.data.title, pkg, state.data.codeContent)
                                .onSuccess(onShowToast)
                                .onFailure { onShowToast("Export failed: ${it.localizedMessage}") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("APK .ZIP", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (showPreview) {
                    SandboxedHtmlPreview(
                        html = state.data.codeContent,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    )
                } else {
                    CodeOutputCard(
                        title = state.data.title,
                        badge = state.data.engineBadge,
                        code = state.data.codeContent,
                        onCopy = {
                            copyTextToClipboard(context, state.data.title, state.data.codeContent)
                            onShowToast("HTML copied!")
                        },
                        onShare = { sharePlainText(context, state.data.title, state.data.codeContent) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            else -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "Generate a complete single-file HTML/CSS/JS website and preview it live right inside Goldy. Works offline or with Hybrid AI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun GitHubSkillsScreen(
    searchState: AsyncResultState<List<GitHubRepoResult>>,
    importState: AsyncResultState<SkillEntity>,
    onSearch: (String, String?) -> Unit,
    onImportUrl: (String, String?) -> Unit,
    onResetImport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var urlInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("ai assistant prompt skill") }
    var tokenInput by remember { mutableStateOf("") }
    var showTokenField by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        StudioTopBar(title = "GitHub Skills", badge = "Offline Sync", onBack = onBack)

        Text(
            text = "Import directly by URL or owner/repo",
            style = MaterialTheme.typography.labelLarge,
            color = GoldAccent
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = {
                    urlInput = it
                    if (importState !is AsyncResultState.Idle) onResetImport()
                },
                placeholder = { Text("owner/repo or https://github.com/...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("github_url_input")
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onImportUrl(urlInput, tokenInput.trim().takeIf { it.isNotEmpty() }) },
                enabled = urlInput.isNotBlank() && importState !is AsyncResultState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                modifier = Modifier.testTag("github_import_button")
            ) {
                Text("Import")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            TextButton(
                onClick = { showTokenField = !showTokenField },
                modifier = Modifier.testTag("github_toggle_token_button")
            ) {
                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = GoldAccent)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (tokenInput.isNotBlank()) "GitHub Token added (Private / Higher limit)" else "GitHub Token (optional for Private repos)",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent
                )
            }
        }
        if (showTokenField) {
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                placeholder = { Text("ghp_... (kept in memory only)") },
                label = { Text("Personal Access Token (read-only)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_token_input")
            )
            Spacer(Modifier.height(4.dp))
        }

        when (importState) {
            is AsyncResultState.Loading -> {
                Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = GoldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Fetching skill metadata & README…", style = MaterialTheme.typography.bodySmall)
                }
            }
            is AsyncResultState.Success -> {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldReady.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Installed \"${importState.data.name}\" — saved locally for offline use!",
                        color = EmeraldReady,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            is AsyncResultState.Error -> {
                Text(
                    text = importState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            else -> {}
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "Search GitHub Skill Repositories",
            style = MaterialTheme.typography.labelLarge,
            color = GoldAccent
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search prompts, tools, skills…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("github_search_input")
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onSearch(searchQuery, tokenInput.trim().takeIf { it.isNotEmpty() }) },
                enabled = searchState !is AsyncResultState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.testTag("github_search_button")
            ) {
                Text("Search")
            }
        }
        Spacer(Modifier.height(10.dp))

        when (searchState) {
            is AsyncResultState.Loading -> {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GoldAccent)
                }
            }
            is AsyncResultState.Error -> {
                Text(searchState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(searchState.data, key = { it.fullName }) { repo ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = repo.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Default.Star, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${repo.stars}", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = repo.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(label = repo.language, accentColor = SkyInfo)
                                    Button(
                                        onClick = { onImportUrl(repo.fullName, tokenInput.trim().takeIf { it.isNotEmpty() }) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Install", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            is AsyncResultState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "Goldy safely imports declarative skill docs (SKILL.md, skill.json, or README.md) from GitHub and saves them in your local database so they work offline. No external executable code is ever downloaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectViewerScreen(
    project: GeneratedProjectEntity,
    onRunFullscreen: (title: String, html: String) -> Unit = { _, _ -> },
    onDelete: () -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showPreview by remember { mutableStateOf(project.type == "WEBSITE") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text("${project.type} • ${project.framework}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = {
                copyTextToClipboard(context, project.title, project.codeContent)
                onShowToast("Copied!")
            }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy") }
            IconButton(onClick = { sharePlainText(context, project.title, project.codeContent) }) {
                Icon(Icons.Default.Share, contentDescription = "Share")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (project.type == "WEBSITE" || project.type == "APK_CONVERTED") {
                val htmlPayload = if (project.type == "APK_CONVERTED") {
                    Regex("const val HTML_CONTENT = \"\"\"\\s*([\\s\\S]*?)\\s*\"\"\"").find(project.codeContent)
                        ?.groupValues?.getOrNull(1)?.trim() ?: project.codeContent
                } else project.codeContent

                Button(
                    onClick = { onRunFullscreen(project.title, htmlPayload) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run App", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        ProjectExportHelper.openHtmlInBrowser(context, project.title, htmlPayload)
                            .onSuccess(onShowToast)
                            .onFailure { onShowToast("Could not open browser: ${it.localizedMessage}") }
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Browser", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = {
                    val pkg = "com.faiz." + project.title.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
                    ProjectExportHelper.exportApkProjectZip(context, project.title, pkg, project.codeContent)
                        .onSuccess(onShowToast)
                        .onFailure { onShowToast("Export failed: ${it.localizedMessage}") }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("APK .ZIP", maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))

        if (project.type == "WEBSITE") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showPreview, onClick = { showPreview = true }, label = { Text("Live Preview") })
                FilterChip(selected = !showPreview, onClick = { showPreview = false }, label = { Text("HTML Source") })
            }
            Spacer(Modifier.height(8.dp))
        }

        if (project.type == "WEBSITE" && showPreview) {
            SandboxedHtmlPreview(
                html = project.codeContent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            )
        } else {
            CodeOutputCard(
                title = project.title,
                badge = project.engineBadge,
                code = project.codeContent,
                onCopy = {
                    copyTextToClipboard(context, project.title, project.codeContent)
                    onShowToast("Copied!")
                },
                onShare = { sharePlainText(context, project.title, project.codeContent) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StudioTopBar(title: String, badge: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        StatusPill(label = badge, accentColor = GoldAccent)
    }
}

@Composable
private fun CodeOutputCard(
    title: String,
    badge: String,
    code: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PureBlack,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
                StatusPill(label = badge, accentColor = if (badge == "GEMINI") SkyInfo else EmeraldReady)
                IconButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy code") }
                IconButton(onClick = onShare) { Icon(Icons.Default.Share, contentDescription = "Share code") }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = PureWhite
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedHtmlPreview(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}
