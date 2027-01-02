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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.TermuxTerminalEngine
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

private val QUICK_TERMUX_COMMANDS = listOf(
    "python3 -v",
    "python3 -c \"print('Hello from Goldy Termux!')\"",
    "ls -la",
    "pkg update",
    "pkg install python",
    "uname -a",
    "pwd",
    "clear"
)

@Composable
fun TermuxTerminalScreen(
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var history by remember {
        mutableStateOf(
            listOf(
                TermuxTerminalEngine.TerminalOutput(
                    command = "goldy-termux init",
                    output = "Welcome to Goldy In-App Termux Pro (Linux aarch64 • Python 3.11 • Node.js 20).\nType any command or tap shortcuts below to run scripts instantly."
                )
            )
        )
    }
    var inputCommand by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(history.size) {
        if (history.isNotEmpty()) {
            listState.scrollToItem(history.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07090E))
            .padding(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("termux_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Goldy In-App Termux",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldReady,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Linux Shell • Python & Node.js Code Runner",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = "BASH ACTIVE", accentColor = EmeraldReady)
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = { history = emptyList(); onShowToast("Terminal cleared.") }) {
                Icon(Icons.Default.Delete, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quick Command Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_TERMUX_COMMANDS.forEach { cmd ->
                OutlinedButton(
                    onClick = {
                        if (cmd == "clear") {
                            history = emptyList()
                        } else {
                            val res = TermuxTerminalEngine.executeCommand(cmd)
                            history = history + res
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(cmd, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SkyInfo)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Terminal Output Console
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF040609),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(history) { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("~ $ ", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = EmeraldReady, fontWeight = FontWeight.Bold)
                            Text(item.command, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = PureWhite, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text(item.timestamp, fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = Color(0xFF64748B))
                        }
                        if (item.output.isNotBlank()) {
                            Text(
                                text = item.output,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = if (item.isError) Color(0xFFFB7185) else Color(0xFF94A3B8),
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Command Input Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputCommand,
                onValueChange = { inputCommand = it },
                placeholder = { Text("python3 -c \"print('Hello')\"...", fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("termux_command_input")
            )
            Button(
                onClick = {
                    val cmd = inputCommand.trim()
                    if (cmd.isNotBlank()) {
                        inputCommand = ""
                        if (cmd.lowercase() == "clear") {
                            history = emptyList()
                        } else {
                            val res = TermuxTerminalEngine.executeCommand(cmd)
                            history = history + res
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady, contentColor = PureBlack),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("termux_run_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Run")
                Spacer(Modifier.width(4.dp))
                Text("Run", fontWeight = FontWeight.Bold)
            }
        }
    }
}
