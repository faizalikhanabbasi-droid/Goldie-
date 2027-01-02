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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewInAr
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.SmartConnectEngine
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun SmartConnectHubScreen(
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val isTermuxInstalled = remember { SmartConnectEngine.isTermuxInstalled(context) }
    var commandInput by remember { mutableStateOf("python3 -m http.server 8080") }
    var terminalOutput by remember { mutableStateOf("Smart Connect Hub ready • Termux: ${if (isTermuxInstalled) "Installed" else "Not detected (Use ADB / Intents)"}") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("smart_connect_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Smart Connect Hub",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Bridge Goldy with Termux, Blender Desktop & Linux CLI",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = if (isTermuxInstalled) "TERMUX OK" else "CLI BRIDGE",
                accentColor = if (isTermuxInstalled) EmeraldReady else SkyInfo
            )
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 1. Termux Bridge Card
            item(key = "termux_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, SkyInfo.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Termux Linux & Shell Bridge", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (isTermuxInstalled) "Termux package detected on device. You can dispatch shell commands directly via Termux RunCommand service." else "Termux not installed. Install Termux from F-Droid to enable direct background shell dispatch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = commandInput,
                            onValueChange = { commandInput = it },
                            label = { Text("Shell Command / Python Script") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val cmd = commandInput.trim()
                                    if (cmd.isNotBlank()) {
                                        val success = SmartConnectEngine.sendCommandToTermux(context, cmd)
                                        terminalOutput = if (success) {
                                            "Dispatched to Termux: $cmd"
                                        } else {
                                            "Failed to dispatch. Ensure Termux:API / RunCommand service is permitted."
                                        }
                                        onShowToast(terminalOutput)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SkyInfo, contentColor = PureBlack),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run in Termux")
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(commandInput))
                                    onShowToast("Command copied to clipboard.")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = PureWhite)
                                Spacer(Modifier.width(4.dp))
                                Text("Copy CLI")
                            }
                        }

                        // Quick setup chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SmartConnectEngine.getTermuxSetupCommands().forEach { (title, script) ->
                                OutlinedButton(
                                    onClick = {
                                        commandInput = script
                                        onShowToast("Loaded: $title")
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(title, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Blender Desktop Bridge Card
            item(key = "blender_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, GoldAccent.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Blender Desktop Python (bpy) Bridge", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Export Goldy 3D models or generate Python scripts to import scenes directly into desktop Blender via Blender Scripting tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = {
                                val script = SmartConnectEngine.generateBlenderPythonScript(
                                    "Luxury_Villa_Scene",
                                    "# Goldy Wavefront OBJ Sample Mesh\nv 0.0 0.0 0.0\nv 1.0 0.0 0.0\nv 1.0 1.0 0.0\nf 1 2 3"
                                )
                                clipboard.setText(AnnotatedString(script))
                                onShowToast("Blender Python import script copied to clipboard!")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Blender Python Import Script", color = GoldAccent)
                        }
                    }
                }
            }

            // 3. Terminal Output Log Card
            item(key = "log_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0D0F16),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Smart Connect Terminal Output",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldReady,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF07080B), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = terminalOutput,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = PureWhite
                            )
                        }
                    }
                }
            }
        }
    }
}
