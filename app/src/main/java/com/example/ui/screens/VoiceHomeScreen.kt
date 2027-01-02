package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.OfflineBolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.EngineMode
import com.example.data.VoiceListenState
import com.example.data.local.ChatMessageEntity
import com.example.engine.AttachmentKind
import com.example.engine.PendingAttachment
import com.example.ui.components.GoldyLogoMark
import com.example.ui.components.GoldyVoiceOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldyTypography
import com.example.ui.theme.GothicDisplayFontFamily
import com.example.ui.theme.LocalGoldyGlass
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceHomeScreen(
    settings: AssistantSettings,
    voiceState: VoiceListenState,
    rmsLevel: Float,
    partialTranscript: String,
    streamingReply: String?,
    messages: List<ChatMessageEntity>,
    speakingMessageId: Long? = null,
    pendingAttachment: PendingAttachment? = null,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onOrbClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleAutoSpeak: () -> Unit = {},
    onSpeakMessage: (ChatMessageEntity) -> Unit = {},
    onDeleteMessage: (Long) -> Unit = {},
    onClearChat: () -> Unit = {},
    onAttachUri: (Uri, AttachmentKind) -> Unit = { _, _ -> },
    onClearAttachment: () -> Unit = {},
    onOpenApkConverter: () -> Unit = {},
    onOpenCodingStudio: () -> Unit = {},
    onOpenStyleRemix: () -> Unit = {},
    onOpenThreeDStudio: () -> Unit = {},
    onOpenVideoStudio: () -> Unit = {},
    imeVisible: Boolean = false,
    onSubmitCommand: (String) -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleEngineMode: () -> Unit,
    onCycleVoiceTone: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showClearChatDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachUri(uri, AttachmentKind.IMAGE)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachUri(uri, AttachmentKind.VIDEO)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachUri(uri, AttachmentKind.FILE)
    }

    val glass = LocalGoldyGlass.current

    LaunchedEffect(messages.size, streamingReply, voiceState, imeVisible) {
        if (imeVisible) {
            delay(90)
        }
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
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
                Triple("3D Model", Icons.Default.ViewInAr, "3d model banao"),
                Triple("AI Coder", Icons.Default.Code, "coding studio"),
                Triple("कैसे हो?", Icons.Default.GraphicEq, "कैसे हो"),
                Triple("दिन कैसा रहा?", Icons.Default.GraphicEq, "आज का दिन कैसा रहा"),
                Triple("Flirt Mode", Icons.Default.AutoAwesome, "flirty mode"),
                Triple("जोक सुनाओ", Icons.Default.GraphicEq, "जोक सुनाओ"),
                Triple("टॉर्च ऑन", Icons.Default.FlashlightOn, "torch on"),
                Triple("बैटरी", Icons.Default.BatteryChargingFull, "battery"),
                Triple("अलार्म 7 AM", Icons.Outlined.Alarm, "set alarm 7 am"),
                Triple("App Maker", Icons.Default.Build, "app maker")
            )
            AssistantLanguage.HINGLISH -> listOf(
                Triple("3D Model", Icons.Default.ViewInAr, "3d model banao"),
                Triple("AI Coder", Icons.Default.Code, "coding studio"),
                Triple("Kaise ho?", Icons.Default.GraphicEq, "kaise ho"),
                Triple("Din kaisa tha?", Icons.Default.GraphicEq, "aaj ka din kaisa raha"),
                Triple("Flirt Mode", Icons.Default.AutoAwesome, "flirty mode"),
                Triple("Joke Sunao", Icons.Default.GraphicEq, "joke sunao"),
                Triple("Torch ON", Icons.Default.FlashlightOn, "torch on"),
                Triple("Battery", Icons.Default.BatteryChargingFull, "battery"),
                Triple("Alarm 7 AM", Icons.Outlined.Alarm, "set alarm 7 am"),
                Triple("App Banao", Icons.Default.Build, "app maker")
            )
            AssistantLanguage.ENGLISH -> listOf(
                Triple("3D Model", Icons.Default.ViewInAr, "3d model"),
                Triple("AI Coder", Icons.Default.Code, "coding studio"),
                Triple("How are you?", Icons.Default.GraphicEq, "how are you"),
                Triple("How was your day?", Icons.Default.GraphicEq, "how was your day"),
                Triple("Flirt Mode", Icons.Default.AutoAwesome, "flirty mode"),
                Triple("Tell a joke", Icons.Default.GraphicEq, "tell me a joke"),
                Triple("Torch ON", Icons.Default.FlashlightOn, "torch on"),
                Triple("Battery", Icons.Default.BatteryChargingFull, "battery"),
                Triple("Alarm 7 AM", Icons.Outlined.Alarm, "set alarm 7 am"),
                Triple("App Maker", Icons.Default.Build, "app maker")
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glass.headerGlowTop,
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
            // Top bar with pure brand mark + Apple Music frosted glass quick controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoldyLogoMark(size = 36.dp, cornerRadius = 11.dp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Goldy",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = GothicDisplayFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "By Faiz • For ${settings.userName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Engine mode pill (clickable toggle)
                Surface(
                    onClick = onToggleEngineMode,
                    shape = RoundedCornerShape(50),
                    color = glass.pillSurface,
                    modifier = Modifier
                        .border(1.dp, glass.pillBorder, RoundedCornerShape(50))
                        .testTag("engine_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OfflineBolt,
                            contentDescription = "AI Engine Mode",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (settings.engineMode == EngineMode.OFFLINE_ONLY) "Local" else "Smart",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.width(5.dp))

                // Language switcher pill
                Surface(
                    onClick = onCycleLanguage,
                    shape = RoundedCornerShape(50),
                    color = glass.pillSurface,
                    modifier = Modifier
                        .border(1.dp, glass.pillBorder, RoundedCornerShape(50))
                        .testTag("language_cycle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Switch language",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = settings.language.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearChatDialog = true },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("clear_chat_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Delete chat history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("header_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Open settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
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
                    val compactHero = messages.isNotEmpty() || imeVisible
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!compactHero) {
                            // Full greeting & hero orb only on fresh empty home screen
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
                        }

                        AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Text(
                                    text = "“$partialTranscript”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Mic permission callout if not yet granted
                        if (!hasMicPermission) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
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
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("grant_mic_button")
                                    ) {
                                        Text("Allow", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        // Continuous Wake Word Bar (Apple Music Frosted Glass style)
                        if (!imeVisible) Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = glass.pillSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, glass.pillBorder, RoundedCornerShape(22.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Hearing,
                                    contentDescription = null,
                                    tint = if (settings.wakeWordEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (settings.wakeWordEnabled) {
                                            "Voice Activation: ON (\"${settings.wakeWord}\")"
                                        } else {
                                            "Voice Activation: \"${settings.wakeWord}\""
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Also wakes on: Jarvis • Friday • Ultron • Vision",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (settings.wakeWordEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.wakeWordEnabled,
                                    onCheckedChange = onToggleWakeWord,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("wake_word_switch")
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Quick localized command chips + 1-tap Vocal Tone switcher
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickCommandChip(
                                label = "Tone: ${settings.voiceTone.displayName}",
                                icon = Icons.Default.GraphicEq,
                                onClick = onCycleVoiceTone
                            )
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
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, glass.pillBorder, RoundedCornerShape(22.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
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
                    ChatBubble(
                        message = msg,
                        isSpeakingThis = speakingMessageId == msg.id,
                        onSpeakClick = { onSpeakMessage(msg) },
                        onDeleteClick = if (msg.id > 0L) ({ onDeleteMessage(msg.id) }) else null
                    )
                }

                if (streamingReply != null || voiceState is VoiceListenState.Processing) {
                    val displayText = if (!streamingReply.isNullOrEmpty()) {
                        streamingReply
                    } else {
                        when (settings.language) {
                            AssistantLanguage.HINDI -> "सोच रही हूँ…"
                            AssistantLanguage.HINGLISH -> "Soch rahi hoon…"
                            AssistantLanguage.ENGLISH -> "Thinking…"
                        }
                    }
                    item(key = "streaming_reply") {
                        ChatBubble(
                            message = ChatMessageEntity(
                                id = -1L,
                                role = "goldy",
                                text = displayText,
                                languageCode = settings.language.code,
                                engineBadge = if (!streamingReply.isNullOrEmpty()) "GEMINI" else "THINKING"
                            )
                        )
                    }
                }

                item(key = "bottom_spacer") { Spacer(Modifier.height(6.dp)) }
            }

            // Queued attachment preview chip above input bar
            AnimatedVisibility(visible = pendingAttachment != null) {
                pendingAttachment?.let { att ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .border(1.dp, glass.pillBorder, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (att.previewBitmap != null) {
                                Image(
                                    bitmap = att.previewBitmap.asImageBitmap(),
                                    contentDescription = att.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (att.kind) {
                                            AttachmentKind.IMAGE -> Icons.Default.Image
                                            AttachmentKind.VIDEO -> Icons.Default.Videocam
                                            AttachmentKind.FILE -> Icons.AutoMirrored.Filled.InsertDriveFile
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = att.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = listOfNotNull(
                                    att.kind.badge,
                                    att.sizeLabel().takeIf { it.isNotBlank() },
                                    att.durationLabel()
                                ).joinToString(" • ")
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onClearAttachment,
                                modifier = Modifier.testTag("clear_attachment_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove attachment",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Apple Music Frosted Pill command input bar (rises directly above keyboard)
            val canSend = inputText.isNotBlank() || pendingAttachment != null
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = glass.pillSurface,
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .border(1.dp, glass.pillBorder, RoundedCornerShape(30.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showAttachSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Attach photo, video, file, or open creative tools",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    IconButton(
                        onClick = onToggleAutoSpeak,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("chat_speaker_toggle")
                    ) {
                        Icon(
                            imageVector = if (settings.autoSpeakEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (settings.autoSpeakEnabled) "Mute speaker replies" else "Unmute speaker replies",
                            tint = if (settings.autoSpeakEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = when {
                                    pendingAttachment != null -> "Add a question about this ${pendingAttachment.kind.badge.lowercase()}…"
                                    settings.language == AssistantLanguage.HINDI -> "गोल्डी से कुछ कहें…"
                                    settings.language == AssistantLanguage.HINGLISH -> "Goldy se kuch bolein…"
                                    else -> "Ask Goldy…"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (canSend) {
                                    onSubmitCommand(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_input")
                    )

                    Spacer(Modifier.width(6.dp))

                    val showStop = voiceState is VoiceListenState.ActiveListening || voiceState is VoiceListenState.Speaking
                    IconButton(
                        onClick = {
                            if (canSend) {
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
                            .background(if (showStop) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                            .testTag("send_or_mic_button")
                    ) {
                        Icon(
                            imageVector = when {
                                canSend -> Icons.AutoMirrored.Filled.Send
                                showStop -> Icons.Default.Stop
                                else -> Icons.Default.Mic
                            },
                            contentDescription = if (canSend) "Send command" else "Voice input",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Attach & Creative Tools",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val sec = MaterialTheme.colorScheme.secondary
                val ter = MaterialTheme.colorScheme.tertiary
                AttachOptionRow(
                    icon = Icons.Default.Image,
                    title = "Photo",
                    subtitle = "Attach an image for Goldy to analyze",
                    accent = sec,
                    tag = "attach_option_photo",
                    onClick = {
                        showAttachSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                AttachOptionRow(
                    icon = Icons.Default.Videocam,
                    title = "Video",
                    subtitle = "Attach a video (analyzes keyframe & details)",
                    accent = sec,
                    tag = "attach_option_video",
                    onClick = {
                        showAttachSheet = false
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                )
                AttachOptionRow(
                    icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                    title = "File / Code / Document",
                    subtitle = "Attach TXT, HTML, JSON, PDF, code or ZIP",
                    accent = MaterialTheme.colorScheme.onPrimary,
                    tag = "attach_option_file",
                    onClick = {
                        showAttachSheet = false
                        filePicker.launch(arrayOf("*/*"))
                    }
                )
                AttachOptionRow(
                    icon = Icons.Default.ViewInAr,
                    title = "Ultron Blender 5.3 Studio",
                    subtitle = "Real WebGL Blender tools: Sculpt, Outliner, Real Estate & .OBJ",
                    accent = sec,
                    tag = "attach_option_3d_studio",
                    onClick = {
                        showAttachSheet = false
                        onOpenThreeDStudio()
                    }
                )
                AttachOptionRow(
                    icon = Icons.Default.Videocam,
                    title = "Video Studio",
                    subtitle = "Real video edit: trim, speed, cinematic grades + Gemini edit plan",
                    accent = sec,
                    tag = "attach_option_video_studio",
                    onClick = {
                        showAttachSheet = false
                        onOpenVideoStudio()
                    }
                )
                AttachOptionRow(
                    icon = Icons.Default.Code,
                    title = "AI Coding Studio",
                    subtitle = "Write, fix, debug & explain code (Python, Kotlin, JS, Java, C++)",
                    accent = ter,
                    tag = "attach_option_coding_studio",
                    onClick = {
                        showAttachSheet = false
                        onOpenCodingStudio()
                    }
                )
                AttachOptionRow(
                    icon = Icons.Default.Android,
                    title = "Code / HTML / ZIP → APK",
                    subtitle = "Convert web code or ZIP archive into app project",
                    accent = ter,
                    tag = "attach_option_apk",
                    onClick = {
                        showAttachSheet = false
                        onOpenApkConverter()
                    }
                )
                AttachOptionRow(
                    icon = Icons.Default.AutoAwesome,
                    title = "AI Style Remix Studio",
                    subtitle = "Noir, Anime, Cyberpunk & Sketch • No deepfake/face-swap",
                    accent = sec,
                    tag = "attach_option_style_remix",
                    onClick = {
                        showAttachSheet = false
                        onOpenStyleRemix()
                    }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showClearChatDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete all chat?") },
            text = { Text("This clears all saved messages with Goldy from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearChatDialog = false
                        onClearChat()
                    },
                    modifier = Modifier.testTag("confirm_clear_chat_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AttachOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
    val glass = LocalGoldyGlass.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = glass.pillSurface,
        modifier = Modifier.border(
            1.dp,
            glass.pillBorder,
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
                tint = MaterialTheme.colorScheme.secondary,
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
private fun ChatBubble(
    message: ChatMessageEntity,
    isSpeakingThis: Boolean = false,
    onSpeakClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val isUser = message.role == "user"
    val glass = LocalGoldyGlass.current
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
            if (isUser && onDeleteClick != null) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_bubble_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete message",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (isUser) 20.dp else 8.dp,
                    topEnd = if (isUser) 8.dp else 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 20.dp
                ),
                color = if (isUser) MaterialTheme.colorScheme.primary else glass.pillSurface,
                modifier = if (!isUser) {
                    Modifier.border(
                        1.dp,
                        glass.pillBorder,
                        RoundedCornerShape(topStart = 8.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                    )
                } else Modifier
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    if (!isUser) {
                        Spacer(Modifier.height(4.dp))
                        val badgeColor = when (message.engineBadge) {
                            "GEMINI", "JARVIS", "CODE" -> MaterialTheme.colorScheme.tertiary
                            "WEB", "CONNECTOR", "FRIDAY", "AUTO" -> MaterialTheme.colorScheme.secondary
                            "ULTRON" -> Color(0xFFA78BFA)
                            "VISION" -> Color(0xFFFB7185)
                            "SKILL", "VOICE", "GOLDY", "CONFIG" -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val baseLabel = when (message.engineBadge) {
                            "GEMINI" -> "Gemini"
                            "WEB" -> "Live Web"
                            "CONNECTOR" -> "Connector"
                            "SKILL" -> "Skill"
                            "VOICE" -> "Voice Tone"
                            "THINKING" -> "Thinking"
                            "GOLDY" -> "Goldy"
                            "JARVIS" -> "J.A.R.V.I.S."
                            "FRIDAY" -> "F.R.I.D.A.Y."
                            "ULTRON" -> "U.L.T.R.O.N."
                            "VISION" -> "V.I.S.I.O.N."
                            "CODE" -> "Pro Code"
                            "AUTO" -> "Auto"
                            "CONFIG" -> "Setup"
                            else -> "Offline"
                        }
                        val label = buildString {
                            append(baseLabel)
                            val detail = message.connectorAction
                                ?.trim()
                                ?.removePrefix("$baseLabel • ")
                                ?.removePrefix("Goldy • ")
                                ?.takeIf { it.isNotBlank() && !it.equals(baseLabel, ignoreCase = true) }
                            if (detail != null) {
                                append(" • ")
                                append(detail)
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            StatusPill(label = label, accentColor = badgeColor)
                            if (message.id > 0L && onSpeakClick != null) {
                                IconButton(
                                    onClick = onSpeakClick,
                                    modifier = Modifier.testTag("speak_bubble_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isSpeakingThis) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isSpeakingThis) "Stop speaking" else "Speak reply aloud",
                                        tint = if (isSpeakingThis) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (onDeleteClick != null) {
                                IconButton(
                                    onClick = onDeleteClick,
                                    modifier = Modifier.testTag("delete_bubble_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete message",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
