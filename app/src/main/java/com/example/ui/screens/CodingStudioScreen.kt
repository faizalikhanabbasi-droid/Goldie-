package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AsyncResultState
import com.example.data.local.GeneratedProjectEntity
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

private enum class CodingTaskTab(val code: String, val label: String, val icon: ImageVector) {
    GENERATE("GENERATE", "Write Code", Icons.Default.Code),
    DEBUG("DEBUG", "Fix & Debug", Icons.Default.BugReport),
    EXPLAIN("EXPLAIN", "Explain", Icons.Default.HelpOutline),
    REFACTOR("REFACTOR", "Refactor", Icons.Default.AutoFixHigh)
}

private val CODING_LANGUAGES = listOf(
    "Python",
    "Kotlin",
    "JavaScript",
    "TypeScript",
    "HTML / CSS",
    "Java",
    "C++",
    "Flutter / Dart",
    "SQL",
    "Bash / Shell"
)

@Composable
fun CodingStudioScreen(
    state: AsyncResultState<GeneratedProjectEntity>,
    isOfflineMode: Boolean,
    onExecuteTask: (instruction: String, codeSnippet: String, language: String, taskType: String) -> Unit,
    onResetState: () -> Unit,
    onRunFullscreen: (title: String, html: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTask by remember { mutableStateOf(CodingTaskTab.GENERATE) }
    var selectedLanguage by remember { mutableStateOf("Python") }
    var instruction by remember { mutableStateOf("") }
    var codeSnippet by remember { mutableStateOf("") }
    var showCodeInput by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("coding_studio_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Coding Studio", style = MaterialTheme.typography.titleLarge)
                Text("Code generation, bug fixing, explanations & refactoring", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(
                label = if (isOfflineMode) "OFFLINE" else "HYBRID AI",
                accentColor = if (isOfflineMode) EmeraldReady else SkyInfo
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Task Type Selector
            item(key = "task_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CodingTaskTab.entries.forEach { task ->
                        val selected = selectedTask == task
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedTask = task
                                if (task == CodingTaskTab.DEBUG || task == CodingTaskTab.EXPLAIN || task == CodingTaskTab.REFACTOR) {
                                    showCodeInput = true
                                }
                            },
                            leadingIcon = {
                                Icon(task.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(task.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldAccent.copy(alpha = 0.2f),
                                selectedLabelColor = GoldAccent
                            ),
                            modifier = Modifier.testTag("task_chip_${task.code.lowercase()}")
                        )
                    }
                }
            }

            // Language Selector
            item(key = "languages") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CODING_LANGUAGES.forEach { lang ->
                        val selected = selectedLanguage == lang
                        FilterChip(
                            selected = selected,
                            onClick = { selectedLanguage = lang },
                            label = { Text(lang) },
                            modifier = Modifier.testTag("lang_chip_${lang.lowercase().replace(" ", "_").replace("/", "_")}")
                        )
                    }
                }
            }

            // Instruction prompt input
            item(key = "instruction_input") {
                val placeholderText = when (selectedTask) {
                    CodingTaskTab.GENERATE -> "What do you want to build? (e.g. REST API client, Fibonacci generator, binary search tree, image downloader)"
                    CodingTaskTab.DEBUG -> "Describe the bug, exception, or unexpected output you are experiencing..."
                    CodingTaskTab.EXPLAIN -> "What specifically would you like explained? (or leave blank to explain the whole snippet)"
                    CodingTaskTab.REFACTOR -> "What would you like improved? (e.g. make it async, clean up architecture, improve performance)"
                }
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    label = { Text(if (selectedTask == CodingTaskTab.GENERATE) "Specification / Prompt" else "Goal / Problem Statement") },
                    placeholder = { Text(placeholderText) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coding_instruction_input")
                )
            }

            // Existing code input (toggleable for write, always visible for debug/explain/refactor)
            item(key = "code_snippet_toggle") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showCodeInput) "Existing Code Snippet ($selectedLanguage)" else "Paste code to fix, explain, or edit?",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showCodeInput = !showCodeInput },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("toggle_snippet_input")
                    ) {
                        Text(if (showCodeInput) "Hide Snippet" else "+ Paste Code", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (showCodeInput) {
                item(key = "code_snippet_field") {
                    OutlinedTextField(
                        value = codeSnippet,
                        onValueChange = { codeSnippet = it },
                        label = { Text("Code to Analyze / Modify") },
                        placeholder = { Text("// Paste your $selectedLanguage code here...") },
                        minLines = 5,
                        maxLines = 12,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SkyInfo,
                            focusedContainerColor = PureBlack,
                            unfocusedContainerColor = PureBlack
                        ),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coding_snippet_input")
                    )
                }
            }

            // Action Buttons
            item(key = "submit_action") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onExecuteTask(instruction, codeSnippet, selectedLanguage, selectedTask.code)
                        },
                        enabled = state !is AsyncResultState.Loading && (instruction.isNotBlank() || codeSnippet.isNotBlank()),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coding_execute_button")
                    ) {
                        if (state is AsyncResultState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureBlack, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Processing…")
                        } else {
                            val btnLabel = when (selectedTask) {
                                CodingTaskTab.GENERATE -> "Generate $selectedLanguage Code"
                                CodingTaskTab.DEBUG -> "Find & Fix Bugs"
                                CodingTaskTab.EXPLAIN -> "Explain Code"
                                CodingTaskTab.REFACTOR -> "Refactor Code"
                            }
                            Icon(selectedTask.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(btnLabel)
                        }
                    }

                    if (instruction.isNotBlank() || codeSnippet.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                instruction = ""
                                codeSnippet = ""
                                onResetState()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("coding_clear_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear inputs")
                        }
                    }
                }
            }

            // Results Display
            when (state) {
                is AsyncResultState.Error -> {
                    item(key = "error_card") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is AsyncResultState.Success -> {
                    item(key = "result_card") {
                        val outputCode = state.data.codeContent
                        val isHtmlPayload = selectedLanguage.contains("HTML", ignoreCase = true) ||
                            outputCode.contains("<html", ignoreCase = true) ||
                            outputCode.contains("<!doctype", ignoreCase = true)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Quick Action toolbar for output
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        copyTextToClipboard(context, state.data.title, outputCode)
                                        onShowToast("Code copied to clipboard!")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy", maxLines = 1)
                                }

                                if (isHtmlPayload) {
                                    OutlinedButton(
                                        onClick = { onRunFullscreen(state.data.title, outputCode) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Run", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            ProjectExportHelper.openHtmlInBrowser(context, state.data.title, outputCode)
                                                .onSuccess(onShowToast)
                                                .onFailure { onShowToast("Browser failed: ${it.localizedMessage}") }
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
                                        val pkg = "com.faiz." + state.data.title.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
                                        ProjectExportHelper.exportApkProjectZip(context, state.data.title, pkg, outputCode)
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

                                OutlinedButton(
                                    onClick = {
                                        sharePlainText(context, state.data.title, outputCode)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share", maxLines = 1)
                                }
                            }

                            // Result Code View Box
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PureBlack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = state.data.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(
                                            label = state.data.engineBadge,
                                            accentColor = if (state.data.engineBadge == "GEMINI") SkyInfo else EmeraldReady
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(340.dp)
                                            .verticalScroll(rememberScrollState())
                                            .horizontalScroll(rememberScrollState())
                                            .padding(14.dp)
                                    ) {
                                        Text(
                                            text = outputCode,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = PureWhite
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item(key = "intro_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("How to use AI Coding Studio:", style = MaterialTheme.typography.titleSmall, color = GoldAccent)
                                Text("• Write Code: Specify an algorithm, script, API route, or UI component.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Fix & Debug: Paste broken code and let Goldy locate bugs, logic errors, and provide a fixed version.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Explain: Understand unfamiliar code line-by-line with complexity breakdown.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Refactor: Clean up code with modern architecture, error handling, and performance gains.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Export APK .ZIP: Download an entire Android Gradle project with GitHub Actions to compile an installable .apk on phone!", style = MaterialTheme.typography.bodySmall, color = EmeraldReady)
                            }
                        }
                    }
                }
            }
        }
    }
}
