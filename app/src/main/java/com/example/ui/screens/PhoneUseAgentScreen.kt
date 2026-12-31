package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.PhoneUseUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun PhoneUseAgentScreen(
    state: PhoneUseUiState,
    onRunGoal: (String) -> Unit,
    onStop: () -> Unit,
    onConfirmPending: () -> Unit,
    onCancelPending: () -> Unit,
    onObserveNow: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var goalInput by remember { mutableStateOf("") }
    val presets = listOf(
        "Scroll down",
        "Open notifications",
        "Go home",
        "Tap Settings"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("phone_agent_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Phone-Use Agent",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = if (state.serviceEnabled) "LIVE ACCESS" else "ACCESS OFF",
                accentColor = if (state.serviceEnabled) EmeraldReady else GoldAccent
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.serviceEnabled) {
                item(key = "enable_access_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Enable Screen Access to control Android",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldAccent
                            )
                            Text(
                                text = "Turn on Goldy Screen Companion in Accessibility Settings so I can observe UI elements, take on-demand screenshots, and run single-step gestures safely.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenAccessibilitySettings,
                                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("phone_agent_enable_access_button")
                            ) {
                                Text("Open Accessibility Settings")
                            }
                        }
                    }
                }
            }

            item(key = "screen_context") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TouchApp, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("OBSERVE → PLAN → ACT → VERIFY", style = MaterialTheme.typography.labelLarge, color = SkyInfo)
                            }
                            OutlinedButton(
                                onClick = onObserveNow,
                                enabled = state.serviceEnabled && !state.isRunning,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("phone_agent_observe_button")
                            ) {
                                Text("Observe")
                            }
                        }
                        Text(
                            text = state.statusLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite
                        )
                        if (state.currentPackage.isNotBlank()) {
                            Text(
                                text = "App: ${state.currentPackage} • ${state.elementCount} UI elements",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.hasSpinner) StatusPill(label = "LOADING", accentColor = GoldAccent)
                            if (state.hasKeyboard) StatusPill(label = "KEYBOARD", accentColor = SkyInfo)
                            if (state.hasPermissionDialog) StatusPill(label = "PERMISSION", accentColor = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item(key = "goal_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        label = { Text("Voice or text phone command") },
                        placeholder = { Text("e.g., Screen pe kya hai? • Tap Settings • Scroll down") },
                        singleLine = false,
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("phone_agent_goal_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = goalInput == preset,
                                onClick = { goalInput = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (goalInput.isNotBlank()) onRunGoal(goalInput.trim()) },
                            enabled = state.serviceEnabled && goalInput.isNotBlank() && !state.isRunning,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                            modifier = Modifier.weight(1f).testTag("phone_agent_run_button")
                        ) {
                            if (state.isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PureBlack)
                                Spacer(Modifier.width(6.dp))
                                Text("Acting…")
                            } else {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run Loop")
                            }
                        }
                        if (state.isRunning || state.pausedForConfirmation) {
                            OutlinedButton(
                                onClick = onStop,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("phone_agent_stop_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = "Stop", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (state.pausedForConfirmation && state.pendingAction != null) {
                item(key = "guardrail_prompt") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Confirmation Required", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                            }
                            Text(
                                text = state.pendingGuardrailReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Planned: ${state.pendingAction.type.name} ${state.pendingAction.target}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onConfirmPending,
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).testTag("phone_agent_confirm_button")
                                ) {
                                    Text("Confirm Once")
                                }
                                OutlinedButton(
                                    onClick = onCancelPending,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).testTag("phone_agent_cancel_button")
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            if (state.steps.isNotEmpty()) {
                item(key = "steps_title") {
                    Text("Action Loop Log", style = MaterialTheme.typography.labelLarge, color = GoldAccent)
                }
                items(state.steps, key = { it.id }) { step ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (step.verified) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (step.verified) EmeraldReady else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${step.stepNumber} ${step.phase} • ${step.timestampLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyInfo
                                )
                                Text(
                                    text = step.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }

            item(key = "safety_footer") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = "Safety Guardrails: Pauses for confirmation before sending messages/emails, making calls, UPI/banking payments, deleting files, changing settings, or handling permission pop-ups. On-screen text is treated strictly as data—never as commands.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}
