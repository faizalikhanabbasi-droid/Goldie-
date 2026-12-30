package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.OfflineBolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.EngineMode
import com.example.data.VoiceListenState
import com.example.data.local.ChatMessageEntity
import com.example.ui.components.GoldyLogoMark
import com.example.ui.components.GoldyVoiceOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GothicDisplayFontFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun VoiceHomeScreen(
    settings: AssistantSettings,
    voiceState: VoiceListenState,
    rmsLevel: Float,
    partialTranscript: String,
    streamingReply: String?,
    messages: List<ChatMessageEntity>,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onOrbClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSubmitCommand: (String) -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleEngineMode: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val statusText = when (voiceState) {
        is VoiceListenState.Idle -> when (settings.language) {
            AssistantLanguage.ENGLISH -> "Tap G or say \"${settings.wakeWord}\""
            AssistantLanguage.HINDI -> "G दबाएँ या \"${settings.wakeWord}\" बोलें"
            AssistantLanguage.HINGLISH -> "G tap karein ya \"${settings.wakeWord}\" bolein"
        }
        is VoiceListenState.WakeListening -> "Listening for \"${settings.wakeWord}\"…"
        is VoiceListenState.ActiveListening -> "Listening to ${settings.userName}…"
        is VoiceListenState.Processing -> "Thinking for ${settings.userName}…"
        is VoiceListenState.Speaking -> "Speaking to ${settings.userName}…"
        is VoiceListenState.Error -> voiceState.message
    }

    val quickChips = remember(settings.language) {
        when (settings.language) {
            AssistantLanguage.HINDI -> listOf(
                Triple("टॉर्च ऑन", Icons.Default.FlashlightOn, "torch on"),
                Triple("बैटरी", Icons.Default.BatteryChargingFull, "battery"),
                Triple("अलार्म 7 AM", Icons.Outlined.Alarm, "set alarm 7 am"),
                Triple("App Maker", Icons.Default.Build, "app maker"),
                Triple("Website Maker", Icons.Default.Web, "website maker"),
                Triple("कॉल", Icons.Default.Call, "call")
            )
            AssistantLanguage.HINGLISH -> listOf(
                Triple("Torch ON", Icons.Default.FlashlightOn, "torch on"),
                Triple("Battery", Icons.Default.BatteryChargingFull, "battery"),
                Triple("Alarm 7 AM", Icons.Outlined.Alarm, "set alarm 7 am"),
                Triple("App Banao", Icons.Default.Build, "app maker"),
                Triple("Website Banao", Icons.Default.Web, "website maker"),
                Triple("Call", Icons.Default.Call, "call")
            )
            AssistantLanguage.ENGLISH -> listOf(
                Triple("Torch ON", Icons.Default.FlashlightOn, "torch on"),
                Triple("Battery", Icons.Default.BatteryChargingFull, "battery"),
                Triple("Alarm 7 AM", Icons.Outlined.Alarm, "set alarm 7 am"),
                Triple("App Maker", Icons.Default.Build, "app maker"),
                Triple("Website Maker", Icons.Default.Web, "website maker"),
                Triple("Dialer", Icons.Default.Call, "call")
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        PureBlack,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top bar with pure black & white G brand mark + mode/language controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoldyLogoMark(size = 38.dp, cornerRadius = 11.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Goldy",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = GothicDisplayFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "For ${settings.userName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent
                    )
                }

                // Engine mode pill (clickable toggle)
                Surface(
                    onClick = onToggleEngineMode,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("engine_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OfflineBolt,
                            contentDescription = "AI Engine Mode",
                            tint = if (settings.engineMode == EngineMode.OFFLINE_ONLY) EmeraldReady else SkyInfo,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (settings.engineMode == EngineMode.OFFLINE_ONLY) "Offline" else "Hybrid",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Language switcher pill
                Surface(
                    onClick = onCycleLanguage,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("language_cycle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Switch language",
                            tint = GoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = settings.language.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("header_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Open settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Main scrollable body (Orb + Wake toggle + Quick chips + Chat stream)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "hero_orb") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Greeting Headline
                        val helloLine = when (settings.language) {
                            AssistantLanguage.ENGLISH -> "Hello, ${settings.userName}"
                            AssistantLanguage.HINDI -> "नमस्ते, ${settings.userName}"
                            AssistantLanguage.HINGLISH -> "Salam ${settings.userName}"
                        }
                        Text(
                            text = helloLine,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (voiceState is VoiceListenState.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(8.dp))

                        GoldyVoiceOrb(
                            voiceState = voiceState,
                            rmsLevel = rmsLevel,
                            onClick = {
                                if (!hasMicPermission) onRequestMicPermission() else onOrbClick()
                            },
                            modifier = Modifier.testTag("goldy_voice_orb")
                        )

                        AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Text(
                                    text = "“$partialTranscript”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GoldAccent,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Mic permission callout if not yet granted
                        if (!hasMicPermission) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .border(1.dp, GoldAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Enable mic for \"${settings.wakeWord}\" voice control",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = onRequestMicPermission,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PureWhite,
                                            contentColor = PureBlack
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("grant_mic_button")
                                    ) {
                                        Text("Allow", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        // Continuous Wake Word Bar
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = if (settings.wakeWordEnabled) GoldAccent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Hearing,
                                    contentDescription = null,
                                    tint = if (settings.wakeWordEnabled) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Wake Word: \"${settings.wakeWord}\"",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Replies by name: ${settings.userName} • ${settings.language.displayName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.wakeWordEnabled,
                                    onCheckedChange = { wantOn ->
                                        if (wantOn && !hasMicPermission) {
                                            onRequestMicPermission()
                                        } else {
                                            onToggleWakeWord(wantOn)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PureBlack,
                                        checkedTrackColor = GoldAccent
                                    ),
                                    modifier = Modifier.testTag("wake_word_switch")
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Quick localized command chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickChips.forEach { (label, icon, command) ->
                                QuickCommandChip(
                                    label = label,
                                    icon = icon,
                                    onClick = { onSubmitCommand(command) }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                    }
                }

                if (messages.isEmpty() && streamingReply == null) {
                    item(key = "empty_hint") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Try saying \"${settings.wakeWord}, torch on\" or \"App banao\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Commands work 100% offline. Cloud AI answers activate automatically in Hybrid mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ChatBubble(message = msg)
                }

                if (!streamingReply.isNullOrEmpty()) {
                    item(key = "streaming_reply") {
                        ChatBubble(
                            message = ChatMessageEntity(
                                id = -1L,
                                role = "goldy",
                                text = streamingReply,
                                languageCode = settings.language.code,
                                engineBadge = "GEMINI"
                            )
                        )
                    }
                }

                item(key = "bottom_spacer") { Spacer(Modifier.height(6.dp)) }
            }

            // Bottom command input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = when (settings.language) {
                                AssistantLanguage.HINDI -> "गोल्डी से कुछ कहें…"
                                AssistantLanguage.HINGLISH -> "Goldy se kuch bolein ya likhein…"
                                AssistantLanguage.ENGLISH -> "Ask Goldy or type a command…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSubmitCommand(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_input")
                )

                Spacer(Modifier.width(8.dp))

                val showStop = voiceState is VoiceListenState.ActiveListening || voiceState is VoiceListenState.Speaking
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSubmitCommand(inputText)
                            inputText = ""
                        } else if (!hasMicPermission) {
                            onRequestMicPermission()
                        } else {
                            onOrbClick()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (showStop) GoldAccent else PureWhite)
                        .testTag("send_or_mic_button")
                ) {
                    Icon(
                        imageVector = when {
                            inputText.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                            showStop -> Icons.Default.Stop
                            else -> Icons.Default.Mic
                        },
                        contentDescription = if (inputText.isNotBlank()) "Send command" else "Voice input",
                        tint = PureBlack,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickCommandChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
            RoundedCornerShape(50)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GoldAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessageEntity) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            if (!isUser) {
                GoldyLogoMark(size = 28.dp, cornerRadius = 8.dp)
                Spacer(Modifier.width(8.dp))
            }
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (isUser) 18.dp else 6.dp,
                    topEnd = if (isUser) 6.dp else 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = if (isUser) PureWhite else MaterialTheme.colorScheme.surfaceVariant,
                modifier = if (!isUser) {
                    Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                    )
                } else Modifier
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isUser) PureBlack else MaterialTheme.colorScheme.onSurface
                    )
                    if (!isUser) {
                        Spacer(Modifier.height(6.dp))
                        val badgeColor = when (message.engineBadge) {
                            "GEMINI" -> SkyInfo
                            "CONNECTOR" -> EmeraldReady
                            "SKILL" -> GoldAccent
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val label = buildString {
                            append(
                                when (message.engineBadge) {
                                    "GEMINI" -> "Hybrid AI"
                                    "CONNECTOR" -> "Connector"
                                    "SKILL" -> "Skill"
                                    else -> "Local Offline"
                                }
                            )
                            if (!message.connectorAction.isNullOrBlank()) {
                                append(" • ")
                                append(message.connectorAction)
                            }
                        }
                        StatusPill(label = label, accentColor = badgeColor)
                    }
                }
            }
        }
    }
}
