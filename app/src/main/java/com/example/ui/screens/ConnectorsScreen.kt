package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ConnectorDescriptor
import com.example.data.ConnectorId
import com.example.data.LaunchableApp
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite

@Composable
fun ConnectorsScreen(
    connectors: List<ConnectorDescriptor>,
    batterySummary: String,
    storageSummary: String,
    hasContactsPermission: Boolean = false,
    hasCallPermissions: Boolean = false,
    onRequestContactsPermission: () -> Unit = {},
    onRequestCallPermissions: () -> Unit = {},
    onSendWhatsApp: (recipient: String, message: String) -> Unit = { _, _ -> },
    onSendInstagram: (username: String, message: String) -> Unit = { _, _ -> },
    onSendEmail: (to: String, subject: String, body: String) -> Unit = { _, _, _ -> },
    onPlaceCall: (target: String) -> Unit = {},
    onAnswerCall: () -> Unit = {},
    onEndCall: () -> Unit = {},
    onOpenCallLogs: () -> Unit = {},
    onToggleConnector: (ConnectorId, Boolean) -> Unit,
    onRunConnector: (ConnectorId) -> Unit,
    onRefreshTelemetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val grouped = remember(connectors) { connectors.groupBy { it.id.category } }
    val enabledCount = connectors.count { it.isEnabled }
    var activeModal by remember { mutableStateOf<ConnectorId?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phone Connectors",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Skydive-style voice actions: WhatsApp, SMS, DM, Email, Calls & Maps",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Try: \"Rahul ko WhatsApp pe bhejo ki main late hoon\" or \"Airport chalna hai\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldAccent
                            )
                        }
                        StatusPill(label = "$enabledCount/${connectors.size} ON", accentColor = EmeraldReady)
                    }
                    Spacer(Modifier.height(14.dp))

                    // Contacts & Call Management Permissions Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Real Actions Setup",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldAccent
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRequestContactsPermission,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("grant_contacts_button")
                                ) {
                                    Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (hasContactsPermission) "Contacts ON" else "Contacts")
                                }
                                OutlinedButton(
                                    onClick = onRequestCallPermissions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("grant_calls_button")
                                ) {
                                    Icon(Icons.Default.PhoneInTalk, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (hasCallPermissions) "Calls ON" else "Call Controls")
                                }
                            }
                            Text(
                                text = "Enable Contacts so Goldy finds friends by name for WhatsApp, Email & Calls. Enable Call Controls to place, answer & end calls by voice.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Live Device Telemetry Card
                    Surface(
                        onClick = onRefreshTelemetry,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Live Device Status",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldAccent
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = EmeraldReady,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = batterySummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = storageSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Smart Connect Quick Actions Toolbar
                    Text(
                        text = "SMART QUICK ACTIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isTorchActive = connectors.firstOrNull { it.id == ConnectorId.FLASHLIGHT }?.statusBadge == "ON"
                        Button(
                            onClick = { onRunConnector(ConnectorId.FLASHLIGHT) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isTorchActive) GoldAccent else MaterialTheme.colorScheme.surface,
                                contentColor = if (isTorchActive) PureBlack else MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("quick_action_torch")
                        ) {
                            Icon(Icons.Default.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isTorchActive) "Torch ON" else "Torch", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onRunConnector(ConnectorId.WIFI_SETTINGS) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("quick_action_wifi")
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Wi-Fi", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onRunConnector(ConnectorId.BLUETOOTH_SETTINGS) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("quick_action_bluetooth")
                        ) {
                            Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Bluetooth", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onRunConnector(ConnectorId.CAMERA) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("quick_action_camera")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onRunConnector(ConnectorId.ALARMS) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("quick_action_alarm")
                        ) {
                            Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Alarm", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onRunConnector(ConnectorId.MAPS) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("quick_action_maps")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Maps", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onRunConnector(ConnectorId.YOUTUBE) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("quick_action_youtube")
                        ) {
                            Icon(Icons.Default.SmartDisplay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube", fontSize = 12.sp)
                        }
                    }
                }
            }

            grouped.forEach { (category, list) ->
                item(key = "cat_$category") {
                    Text(
                        text = category.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )
                }
                items(list, key = { it.id.key }) { item ->
                    ConnectorRowCard(
                        item = item,
                        onToggle = { onToggleConnector(item.id, it) },
                        onRun = {
                            when (item.id) {
                                ConnectorId.WHATSAPP,
                                ConnectorId.INSTAGRAM,
                                ConnectorId.EMAIL,
                                ConnectorId.CALL_MANAGER -> activeModal = item.id
                                else -> onRunConnector(item.id)
                            }
                        }
                    )
                }
            }

            item(key = "spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }

    when (activeModal) {
        ConnectorId.WHATSAPP -> QuickMessageDialog(
            title = "WhatsApp Message",
            recipientLabel = "Contact name or phone number",
            recipientHint = "e.g., Rahul or +919876543210",
            messageLabel = "Message",
            actionLabel = "Open WhatsApp",
            onDismiss = { activeModal = null },
            onSend = { rec, msg ->
                activeModal = null
                onSendWhatsApp(rec, msg)
            }
        )
        ConnectorId.INSTAGRAM -> QuickMessageDialog(
            title = "Instagram DM",
            recipientLabel = "@username (optional)",
            recipientHint = "e.g., @faiz_official",
            messageLabel = "Message (auto-copied to clipboard)",
            actionLabel = "Open Instagram",
            onDismiss = { activeModal = null },
            onSend = { user, msg ->
                activeModal = null
                onSendInstagram(user, msg)
            }
        )
        ConnectorId.EMAIL -> QuickEmailDialog(
            onDismiss = { activeModal = null },
            onSend = { to, subj, body ->
                activeModal = null
                onSendEmail(to, subj, body)
            }
        )
        ConnectorId.CALL_MANAGER -> CallManagerDialog(
            onDismiss = { activeModal = null },
            onPlaceCall = { target ->
                activeModal = null
                onPlaceCall(target)
            },
            onAnswerCall = {
                activeModal = null
                onAnswerCall()
            },
            onEndCall = {
                activeModal = null
                onEndCall()
            },
            onOpenCallLogs = {
                activeModal = null
                onOpenCallLogs()
            }
        )
        else -> Unit
    }
}

@Composable
private fun QuickMessageDialog(
    title: String,
    recipientLabel: String,
    recipientHint: String,
    messageLabel: String,
    actionLabel: String,
    onDismiss: () -> Unit,
    onSend: (String, String) -> Unit
) {
    var recipient by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = recipient,
                    onValueChange = { recipient = it },
                    label = { Text(recipientLabel) },
                    placeholder = { Text(recipientHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(messageLabel) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(recipient, message) },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) { Text(actionLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun QuickEmailDialog(
    onDismiss: () -> Unit,
    onSend: (String, String, String) -> Unit
) {
    var to by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Compose Email") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = to,
                    onValueChange = { to = it },
                    label = { Text("To (email or contact name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message body") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(to, subject, body) },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) { Text("Open Mail") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CallManagerDialog(
    onDismiss: () -> Unit,
    onPlaceCall: (String) -> Unit,
    onAnswerCall: () -> Unit,
    onEndCall: () -> Unit,
    onOpenCallLogs: () -> Unit
) {
    var target by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Call Manager") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Contact name or phone number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onPlaceCall(target) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CallMade, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Place Call")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onAnswerCall, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CallReceived, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Answer")
                    }
                    OutlinedButton(onClick = onEndCall, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("End")
                    }
                }
                OutlinedButton(onClick = onOpenCallLogs, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Recent Calls")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun ConnectorRowCard(
    item: ConnectorDescriptor,
    onToggle: (Boolean) -> Unit,
    onRun: () -> Unit
) {
    val icon = connectorIcon(item.id)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("connector_card_${item.id.key}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (item.isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            label = item.statusBadge,
                            accentColor = if (item.isAvailable) EmeraldReady else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = item.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("connector_switch_${item.id.key}")
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onRun,
                    enabled = item.isAvailable,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("connector_run_${item.id.key}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun AppLauncherSubScreen(
    apps: List<LaunchableApp>,
    onLaunch: (LaunchableApp) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("apps_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Column {
                Text("App Launcher", style = MaterialTheme.typography.titleLarge)
                Text("${apps.size} launchable apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search installed apps…") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                Surface(
                    onClick = { onLaunch(app) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleSmall)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

private fun connectorIcon(id: ConnectorId): ImageVector = when (id) {
    ConnectorId.PHONE_DIALER -> Icons.Default.Call
    ConnectorId.CALL_MANAGER -> Icons.Default.PhoneInTalk
    ConnectorId.SMS_MESSAGES -> Icons.Default.Sms
    ConnectorId.WHATSAPP -> Icons.Default.Chat
    ConnectorId.INSTAGRAM -> Icons.Default.PhotoCamera
    ConnectorId.EMAIL -> Icons.Default.Email
    ConnectorId.ALARMS -> Icons.Default.Alarm
    ConnectorId.CALENDAR -> Icons.Default.CalendarMonth
    ConnectorId.FLASHLIGHT -> Icons.Default.FlashlightOn
    ConnectorId.BATTERY_INFO -> Icons.Default.BatteryChargingFull
    ConnectorId.WIFI_SETTINGS -> Icons.Default.Wifi
    ConnectorId.BLUETOOTH_SETTINGS -> Icons.Default.Bluetooth
    ConnectorId.SYSTEM_SETTINGS -> Icons.Default.Settings
    ConnectorId.CAMERA -> Icons.Default.CameraAlt
    ConnectorId.MAPS -> Icons.Default.Map
    ConnectorId.YOUTUBE -> Icons.Default.SmartDisplay
    ConnectorId.WEB_SEARCH -> Icons.Default.Public
    ConnectorId.APP_LAUNCHER -> Icons.Default.Apps
}
