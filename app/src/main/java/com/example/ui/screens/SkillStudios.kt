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
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.AsyncResultState
import com.example.data.GitHubRepoResult
import com.example.data.local.GeneratedProjectEntity
import com.example.data.local.SkillEntity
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
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var idea by remember { mutableStateOf("") }
    var framework by remember { mutableStateOf("Kotlin Compose") }
    val frameworks = listOf("Kotlin Compose", "Flutter", "React Native")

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
            placeholder = { Text("e.g., Expense tracker with monthly charts") },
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
                Text("Generating…")
            } else {
                Text("Generate App Code")
            }
        }

        Spacer(Modifier.height(12.dp))

        when (state) {
            is AsyncResultState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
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
                    IconButton(onClick = { sharePlainText(context, state.data.title, state.data.codeContent) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share HTML")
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
    onSearch: (String) -> Unit,
    onImportUrl: (String) -> Unit,
    onResetImport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var urlInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("ai assistant prompt skill") }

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
                onClick = { onImportUrl(urlInput) },
                enabled = urlInput.isNotBlank() && importState !is AsyncResultState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                modifier = Modifier.testTag("github_import_button")
            ) {
                Text("Import")
            }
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
                onClick = { onSearch(searchQuery) },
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
                                        onClick = { onImportUrl(repo.fullName) },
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
