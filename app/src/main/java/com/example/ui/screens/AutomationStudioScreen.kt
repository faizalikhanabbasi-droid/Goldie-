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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.AutomationActionType
import com.example.engine.AutomationMatchMode
import com.example.engine.AutomationRule
import com.example.engine.AutomationRunLog
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun AutomationStudioScreen(
    rules: List<AutomationRule>,
    runLogs: List<AutomationRunLog>,
    onToggleRule: (String, Boolean) -> Unit,
    onRunRule: (AutomationRule) -> Unit,
    onAddRule: (
        title: String,
        triggerPhrase: String,
        matchMode: AutomationMatchMode,
        action: AutomationActionType,
        parameter: String,
        fixedReply: String
    ) -> Unit,
    onDeleteRule: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var showAddDialog by remember { mutableStateOf(false) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("automation_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "AI Automation",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            StatusPill(label = "Rule-Based", accentColor = EmeraldReady)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "intro") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Predictable Fixed-Rule Agent",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Strictly deterministic: follows your exact command rules every time. Does not learn, adapt, or guess. Runs 100% offline before cloud AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "actions_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_automation_rule_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Rule")
                    }
                    OutlinedButton(
                        onClick = onResetDefaults,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("reset_automation_rules_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Defaults")
                    }
                }
            }

            item(key = "rules_heading") {
                Text(
                    text = "Configured Rules (${rules.count { it.isEnabled }} active)",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldAccent,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(rules, key = { it.id }) { rule ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (rule.isEnabled) GoldAccent.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(16.dp)
                        )
                        .testTag("automation_rule_card_${rule.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite
                                )
                                Text(
                                    text = "IF ${rule.matchMode.label.lowercase()}: \"${rule.triggerPhrase}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GoldAccent
                                )
                            }
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { onToggleRule(rule.id, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = EmeraldReady),
                                modifier = Modifier.testTag("toggle_rule_${rule.id}")
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                append("THEN: ${rule.action.label}")
                                if (rule.parameter.isNotBlank()) append(" (${rule.parameter})")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rule.fixedReply.isNotBlank()) {
                            Text(
                                text = "Reply: \"${rule.fixedReply}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                label = if (rule.isBuiltIn) "FIXED" else "CUSTOM",
                                accentColor = if (rule.isBuiltIn) SkyInfo else GoldAccent
                            )
                            Spacer(Modifier.weight(1f))
                            if (!rule.isBuiltIn) {
                                IconButton(
                                    onClick = { onDeleteRule(rule.id) },
                                    modifier = Modifier.testTag("delete_rule_${rule.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Rule",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Button(
                                onClick = { onRunRule(rule) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                modifier = Modifier.testTag("run_rule_${rule.id}")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run")
                            }
                        }
                    }
                }
            }

            if (runLogs.isNotEmpty()) {
                item(key = "logs_heading") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Recent Deterministic Runs",
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyInfo
                        )
                    }
                }
                items(runLogs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${log.ruleTitle} • ${log.actionLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    label = if (log.success) "OK" else "FAIL",
                                    accentColor = if (log.success) EmeraldReady else MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${log.timestampLabel} • \"${log.triggerUsed}\" → ${log.output}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddAutomationRuleDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, trigger, mode, action, param, reply ->
                onAddRule(title, trigger, mode, action, param, reply)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddAutomationRuleDialog(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        triggerPhrase: String,
        matchMode: AutomationMatchMode,
        action: AutomationActionType,
        parameter: String,
        fixedReply: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var matchMode by remember { mutableStateOf(AutomationMatchMode.EXACT) }
    var action by remember { mutableStateOf(AutomationActionType.TORCH_ON) }
    var parameter by remember { mutableStateOf("") }
    var fixedReply by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Fixed Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Rule Name") },
                    placeholder = { Text("e.g., Work Mode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rule_title_input")
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Exact Command Trigger") },
                    placeholder = { Text("e.g., work mode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rule_trigger_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutomationMatchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = matchMode == mode,
                            onClick = { matchMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text("Fixed Action", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AutomationActionType.entries.forEach { item ->
                        FilterChip(
                            selected = action == item,
                            onClick = { action = item },
                            label = { Text(item.label) }
                        )
                    }
                }
                if (action.needsParameter) {
                    OutlinedTextField(
                        value = parameter,
                        onValueChange = { parameter = it },
                        label = { Text(if (action == AutomationActionType.LAUNCH_APP) "App Name" else "Exact Response") },
                        placeholder = { Text(action.paramHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rule_param_input")
                    )
                }
                OutlinedTextField(
                    value = fixedReply,
                    onValueChange = { fixedReply = it },
                    label = { Text("Fixed Confirmation Reply (optional)") },
                    placeholder = { Text("Always responds with this exact text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rule_reply_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim().ifBlank { trigger.trim() }
                    if (trigger.isNotBlank()) {
                        onSave(cleanTitle, trigger.trim(), matchMode, action, parameter.trim(), fixedReply.trim())
                    }
                },
                enabled = trigger.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                modifier = Modifier.testTag("save_automation_rule_button")
            ) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
