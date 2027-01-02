package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.LiveCoderUiState
import com.example.data.LiveCoderViewMode
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

private val LIVE_IDE_PRESETS = listOf(
    "Loan EMI, GST & Finance Suite",
    "Zomato food delivery app",
    "Amazon shopping marketplace",
    "Build Raman's Café website",
    "BMI & Calorie Fitness Coach"
)

private val LIVE_IDE_STYLES = listOf(
    "Obsidian Gold",
    "Modern Dark",
    "Neon Glass",
    "Minimal Light"
)

@Composable
fun LiveCoderScreen(
    state: LiveCoderUiState,
    isListeningVoice: Boolean,
    onBuildLive: (prompt: String, stylePreset: String) -> Unit,
    onApplyEdit: (instruction: String) -> Unit,
    onStopStream: () -> Unit,
    onSetViewMode: (LiveCoderViewMode) -> Unit,
    onSetStylePreset: (String) -> Unit,
    onSelectFile: (String) -> Unit = {},
    onRunAudit: () -> Unit = {},
    onVoiceCommandClick: () -> Unit,
    onSaveProject: () -> Unit,
    onExportZip: () -> Unit = {},
    onOpenFullscreen: (title: String, html: String) -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var promptInput by remember(state.prompt) { mutableStateOf(state.prompt) }
    var editInput by remember { mutableStateOf("") }
    var brainExpanded by remember { mutableStateOf(false) }

    val displayedFileContent = remember(state.htmlCode, state.workspaceFiles, state.selectedFilePath) {
        if (state.selectedFilePath == "index.html" || state.workspaceFiles.isEmpty()) {
            state.htmlCode
        } else {
            state.workspaceFiles.firstOrNull { it.path == state.selectedFilePath }?.content ?: state.htmlCode
        }
    }

    val pulse = rememberInfiniteTransition(label = "stream_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dot_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("live_coder_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Jarvis Codex IDE",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (state.isStreaming) "${state.lineCount} lines • ${state.charsPerSec} ch/s" else state.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isStreaming) EmeraldReady else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                label = if (state.isStreaming) "STREAMING" else state.engineBadge,
                accentColor = if (state.isStreaming) EmeraldReady else SkyInfo
            )
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onVoiceCommandClick,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isListeningVoice) GoldAccent.copy(alpha = 0.25f) else Color.Transparent)
                    .testTag("live_coder_mic_button")
            ) {
                Icon(
                    imageVector = if (isListeningVoice) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isListeningVoice) "Stop listening" else "Speak build command",
                    tint = if (isListeningVoice) GoldAccent else PureWhite
                )
            }
        }

        // Conversational Prompt input + Build / Stop
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                placeholder = { Text("Sir, bolo kya app/website banau? (EMI, Zomato, SaaS…)", maxLines = 1) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("live_coder_prompt_input")
            )
            if (state.isStreaming) {
                Button(
                    onClick = onStopStream,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("live_coder_stop_button")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop streaming")
                }
            } else {
                Button(
                    onClick = {
                        val target = promptInput.trim().ifBlank { "Loan EMI, GST & Finance Suite" }
                        promptInput = target
                        onBuildLive(target, state.stylePreset)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = PureBlack),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("live_coder_build_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Build Live")
                    Spacer(Modifier.width(4.dp))
                    Text("Live", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Quick preset + style chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LIVE_IDE_PRESETS.forEach { preset ->
                FilterChip(
                    selected = promptInput == preset,
                    onClick = {
                        promptInput = preset
                        if (!state.isStreaming) onBuildLive(preset, state.stylePreset)
                    },
                    label = { Text(preset, maxLines = 1, fontSize = 11.sp) }
                )
            }
            LIVE_IDE_STYLES.forEach { style ->
                FilterChip(
                    selected = state.stylePreset == style,
                    onClick = { onSetStylePreset(style) },
                    label = { Text(style, maxLines = 1, fontSize = 11.sp) }
                )
            }
        }

        // Jarvis DeepSeek-R1 + Codex Reasoning & Tool Execution Panel
        if (state.reasoningSteps.isNotEmpty() || state.toolLogs.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF10131C),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SkyInfo.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { brainExpanded = !brainExpanded },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Jarvis Brain (${state.toolLogs.size} tools • ${if (state.auditIssueCount == 0) "Audit Clean" else "${state.auditIssueCount} Warn"})",
                            color = PureWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.htmlCode.isNotBlank() && !state.isStreaming) {
                            TextButton(onClick = onRunAudit) {
                                Icon(Icons.Default.BugReport, contentDescription = null, tint = EmeraldReady, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Audit", fontSize = 11.sp, color = EmeraldReady)
                            }
                        }
                        Icon(
                            imageVector = if (brainExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle Jarvis Brain details",
                            tint = SkyInfo
                        )
                    }

                    // Compact tool status chips always visible
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.toolLogs.forEach { log ->
                            val c = when (log.status) {
                                "DONE" -> EmeraldReady
                                "WARN" -> GoldAccent
                                else -> SkyInfo
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.copy(alpha = 0.14f),
                                modifier = Modifier.border(1.dp, c.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = c, modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(log.toolName, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = c, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = brainExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.reasoningSteps.forEach { step ->
                                Text(step, fontSize = 11.sp, color = Color(0xFFD1D5DB), lineHeight = 15.sp)
                            }
                            if (state.verifiedCalculations.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Calculate, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verified Quantitative Checks", fontSize = 11.sp, color = GoldAccent, fontWeight = FontWeight.Bold)
                                }
                                state.verifiedCalculations.forEach { calc ->
                                    Text("• $calc", fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = EmeraldReady)
                                }
                            }
                            if (state.auditDiagnostics.isNotEmpty()) {
                                state.auditDiagnostics.forEach { diag ->
                                    Text("• $diag", fontSize = 10.5.sp, color = SkyInfo)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // IDE Tab Bar: Workspace file tabs + Code/Preview/Split + Copy/Save/Zip/Fullscreen
        Surface(
            color = PureBlack,
            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(if (state.isStreaming) dotAlpha else 1f)
                            .clip(CircleShape)
                            .background(if (state.isStreaming) EmeraldReady else if (state.htmlCode.isNotBlank()) GoldAccent else Color.Gray)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = state.selectedFilePath,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = PureWhite,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onSetViewMode(LiveCoderViewMode.CODE) },
                        modifier = Modifier.testTag("live_coder_mode_code")
                    ) {
                        Icon(
                            Icons.Default.Code,
                            contentDescription = "Code view",
                            tint = if (state.viewMode == LiveCoderViewMode.CODE) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onSetViewMode(LiveCoderViewMode.SPLIT) },
                        modifier = Modifier.testTag("live_coder_mode_split")
                    ) {
                        Icon(
                            Icons.Default.VerticalSplit,
                            contentDescription = "Split view",
                            tint = if (state.viewMode == LiveCoderViewMode.SPLIT) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onSetViewMode(LiveCoderViewMode.PREVIEW) },
                        modifier = Modifier.testTag("live_coder_mode_preview")
                    ) {
                        Icon(
                            Icons.Default.Web,
                            contentDescription = "Live preview",
                            tint = if (state.viewMode == LiveCoderViewMode.PREVIEW) SkyInfo else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.htmlCode.isNotBlank()) {
                        IconButton(
                            onClick = onExportZip,
                            modifier = Modifier.testTag("live_coder_export_zip_button")
                        ) {
                            Icon(Icons.Default.FolderZip, contentDescription = "Export Full Project ZIP", tint = GoldAccent)
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(displayedFileContent))
                                onShowToast("${state.selectedFilePath} copied to clipboard.")
                            },
                            modifier = Modifier.testTag("live_coder_copy_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = PureWhite)
                        }
                        IconButton(
                            onClick = onSaveProject,
                            modifier = Modifier.testTag("live_coder_save_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Save website", tint = EmeraldReady)
                        }
                        IconButton(
                            onClick = { onOpenFullscreen(state.prompt.ifBlank { "Jarvis App" }, state.htmlCode) },
                            modifier = Modifier.testTag("live_coder_fullscreen_button")
                        ) {
                            Icon(Icons.Default.OpenInFull, contentDescription = "Open fullscreen preview", tint = SkyInfo)
                        }
                    }
                }

                // Multi-file workspace tabs
                if (state.workspaceFiles.isNotEmpty() && state.viewMode != LiveCoderViewMode.PREVIEW) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .background(Color(0xFF0B0D13))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.workspaceFiles.forEach { file ->
                            val selected = file.path == state.selectedFilePath
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) GoldAccent.copy(alpha = 0.2f) else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(
                                        1.dp,
                                        if (selected) GoldAccent else Color(0xFF252B3B),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectFile(file.path) }
                            ) {
                                Text(
                                    text = file.path,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = if (selected) GoldAccent else Color(0xFF9CA3AF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Error banner if present
        state.errorMessage?.let { err ->
            Text(
                text = err,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Main Editor / Preview area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                .background(Color(0xFF0A0B0F))
        ) {
            when (state.viewMode) {
                LiveCoderViewMode.CODE -> {
                    LiveCodeEditorPane(
                        code = displayedFileContent,
                        isStreaming = state.isStreaming,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                LiveCoderViewMode.PREVIEW -> {
                    LiveHtmlPreviewPane(
                        html = state.htmlCode,
                        isStreaming = state.isStreaming,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                LiveCoderViewMode.SPLIT -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LiveCodeEditorPane(
                            code = displayedFileContent,
                            isStreaming = state.isStreaming,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(GoldAccent.copy(alpha = 0.45f))
                        )
                        LiveHtmlPreviewPane(
                            html = state.htmlCode,
                            isStreaming = state.isStreaming,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Conversational agentic follow-up edit bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = editInput,
                onValueChange = { editInput = it },
                placeholder = { Text("Jaise mujhse baat karte ho waise Jarvis ko bolo: add GST, fix UI…") },
                singleLine = true,
                enabled = !state.isStreaming,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("live_coder_edit_input")
            )
            IconButton(
                onClick = {
                    val cmd = editInput.trim()
                    if (cmd.isNotEmpty()) {
                        editInput = ""
                        if (state.htmlCode.isBlank()) {
                            promptInput = cmd
                            onBuildLive(cmd, state.stylePreset)
                        } else {
                            onApplyEdit(cmd)
                        }
                    }
                },
                enabled = !state.isStreaming,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (state.isStreaming) Color.DarkGray else SkyInfo)
                    .testTag("live_coder_apply_edit_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Apply edit",
                    tint = PureBlack
                )
            }
        }
    }
}

@Composable
private fun LiveCodeEditorPane(
    code: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier
) {
    if (code.isBlank() && !isStreaming) {
        Box(
            modifier = modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Code, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "J.A.R.V.I.S. Codex • Claude • DeepSeek-R1 Live IDE",
                    color = PureWhite,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sir, seedha Hindi/English mein bolo — main architecture sochunga, math verify karunga, code likhunga aur bugs audit karunga.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        return
    }

    val lines = remember(code) { code.split('\n') }
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size, isStreaming) {
        if (isStreaming && lines.isNotEmpty()) {
            listState.scrollToItem(lines.lastIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.background(Color(0xFF0A0B0F)),
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val highlighted = remember(line) { highlightCodeLine(line) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = (index + 1).toString().padStart(3, ' '),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color(0xFF555B6E),
                    modifier = Modifier.width(30.dp)
                )
                Text(
                    text = highlighted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun highlightCodeLine(line: String): AnnotatedString {
    val trimmed = line.trimStart()
    return buildAnnotatedString {
        append(line)
        when {
            trimmed.startsWith("<!--") || trimmed.startsWith("//") || trimmed.startsWith("/*") -> {
                addStyle(SpanStyle(color = Color(0xFF6B7280)), 0, line.length)
            }
            else -> {
                addStyle(SpanStyle(color = Color(0xFFE5E7EB)), 0, line.length)
                Regex("</?[a-zA-Z0-9-]+").findAll(line).forEach { m ->
                    addStyle(SpanStyle(color = Color(0xFF5CC8FF)), m.range.first, m.range.last + 1)
                }
                Regex("\\b([a-z-]+)(?=\\s*:)").findAll(line).forEach { m ->
                    addStyle(SpanStyle(color = Color(0xFFE6C36B)), m.range.first, m.range.last + 1)
                }
                Regex("(\"[^\"]*\"|'[^']*')").findAll(line).forEach { m ->
                    addStyle(SpanStyle(color = Color(0xFF34D399)), m.range.first, m.range.last + 1)
                }
                Regex("\\b(const|let|var|function|return|if|else|for|document|window|addEventListener|querySelector)\\b").findAll(line).forEach { m ->
                    addStyle(SpanStyle(color = Color(0xFFC084FC)), m.range.first, m.range.last + 1)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveHtmlPreviewPane(
    html: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier
) {
    if (html.isBlank()) {
        Box(
            modifier = modifier
                .fillMaxHeight()
                .background(Color(0xFF0E1015)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isStreaming) "Building & auditing preview…" else "No app yet — tap Live to build.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        return
    }

    var lastRendered by remember { mutableStateOf("") }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = WebViewClient()
                loadDataWithBaseURL("https://goldy.local/", html, "text/html", "UTF-8", null)
                lastRendered = html
            }
        },
        update = { webView ->
            if (html != lastRendered && (!isStreaming || kotlin.math.abs(html.length - lastRendered.length) > 250)) {
                webView.loadDataWithBaseURL("https://goldy.local/", html, "text/html", "UTF-8", null)
                lastRendered = html
            }
        },
        modifier = modifier.background(PureWhite)
    )
}
