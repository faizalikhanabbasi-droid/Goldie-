package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import com.example.engine.UltraPackInfo
import com.example.engine.UltraPackManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.outlined.OfflineBolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.EngineMode
import com.example.data.VoiceTone
import com.example.engine.DataPackStatus
import com.example.ui.components.GoldyLogoMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GothicDisplayFontFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun SettingsScreen(
    settings: AssistantSettings,
    onUpdateUserName: (String) -> Unit,
    onUpdateWakeWord: (String) -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSelectEngineMode: (EngineMode) -> Unit,
    onUpdateLocalAiEndpoint: (String) -> Unit = {},
    onUpdateGeminiApiKey: (String) -> Unit = {},
    onTestGeminiApiKey: () -> Unit = {},
    onSelectVoiceTone: (VoiceTone) -> Unit = {},
    onToggleAiFemaleVoice: (Boolean) -> Unit = {},
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onUpdateSpeechRate: (Float) -> Unit,
    onUpdateSpeechPitch: (Float) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit = {},
    isScreenAccessEnabled: Boolean = false,
    canDrawOverlay: Boolean = false,
    onToggleFloatingOverlay: (Boolean) -> Unit = {},
    onOpenOverlayPermission: () -> Unit = {},
    onOpenOverlayAppList: () -> Unit = {},
    onOpenAppInfoSettings: () -> Unit = {},
    onToggleAutoAnswerCalls: (Boolean) -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenDefaultAssistantSettings: () -> Unit = {},
    onOpenSmartLockSettings: () -> Unit = {},
    dataPackStatus: DataPackStatus = DataPackStatus(),
    ultraPackInfo: UltraPackInfo? = null,
    ultraPackProgress: Int? = null,
    onDownloadUltraPack: () -> Unit = {},
    onAttachUltraPack: (Uri) -> Unit = {},
    onRefreshUltraPack: () -> Unit = {},
    onExportUltraPack: () -> Unit = {},
    onConnectDataPack: (Uri) -> Unit = {},
    onReverifyDataPack: () -> Unit = {},
    onDisconnectDataPack: () -> Unit = {},
    onClearChat: () -> Unit,
    onClearProjects: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nameDraft by remember(settings.userName) { mutableStateOf(settings.userName) }
    var wakeDraft by remember(settings.wakeWord) { mutableStateOf(settings.wakeWord) }
    var keyVisible by remember { mutableStateOf(false) }
    val dataPackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onConnectDataPack(uri)
        }
    }
    val ultraPackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onAttachUltraPack(uri)
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Personalize Goldy for ${settings.userName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Identity Card
            item(key = "identity") {
                SettingsSectionCard(title = "Identity & Wake Phrase", icon = Icons.Default.Person) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = {
                            nameDraft = it
                            onUpdateUserName(it)
                        },
                        label = { Text("Your Name (Goldy replies with this)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_user_name_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = wakeDraft,
                        onValueChange = {
                            wakeDraft = it
                            onUpdateWakeWord(it)
                        },
                        label = { Text("Wake Word") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_wake_word_input")
                    )
                }
            }

            // Language Selection (EN / HI / Hinglish)
            item(key = "language") {
                SettingsSectionCard(title = "Language", icon = Icons.Default.Language) {
                    AssistantLanguage.entries.forEach { lang ->
                        val selected = settings.language == lang
                        Surface(
                            onClick = { onSelectLanguage(lang) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) GoldAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .border(
                                    1.dp,
                                    if (selected) GoldAccent else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("lang_option_${lang.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lang.displayName, style = MaterialTheme.typography.titleSmall)
                                    val sub = when (lang) {
                                        AssistantLanguage.ENGLISH -> "English voice recognition & replies"
                                        AssistantLanguage.HINDI -> "हिन्दी आवाज़ और देवनागरी जवाब"
                                        AssistantLanguage.HINGLISH -> "Hindi + English mix (Roman script)"
                                    }
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = GoldAccent)
                                }
                            }
                        }
                    }
                }
            }

            // AI Engine Mode (Hybrid vs Offline Local Only)
            item(key = "engine") {
                SettingsSectionCard(title = "AI Engine Mode", icon = Icons.Outlined.OfflineBolt) {
                    EngineMode.entries.forEach { mode ->
                        val selected = settings.engineMode == mode
                        val accent = if (mode == EngineMode.OFFLINE_ONLY) EmeraldReady else SkyInfo
                        Surface(
                            onClick = { onSelectEngineMode(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .border(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("engine_option_${mode.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                    val desc = when (mode) {
                                        EngineMode.HYBRID -> "Local phone commands offline + smart AI when online"
                                        EngineMode.OFFLINE_ONLY -> "100% on-device local mode — zero cloud AI calls"
                                    }
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = accent)
                                }
                            }
                        }
                    }
                }
            }

            // Gemini Cloud AI — direct API key (works without Firebase / google-services.json)
            item(key = "gemini_cloud") {
                SettingsSectionCard(title = "Gemini Cloud AI (API Key)", icon = Icons.Default.VpnKey) {
                    Text(
                        text = "Paste a free Google AI Studio API key to enable real Gemini chat, natural expressive female voice, Image Studio, and AI agents. Stored only on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.geminiApiKey,
                        onValueChange = onUpdateGeminiApiKey,
                        label = { Text("Gemini API key") },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    imageVector = if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (keyVisible) "Hide key" else "Show key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (settings.geminiApiKey.isBlank()) "Not connected"
                            else "Key saved on device",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.geminiApiKey.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else EmeraldReady,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onTestGeminiApiKey,
                            enabled = settings.geminiApiKey.isNotBlank()
                        ) {
                            Text("Test key")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Get a free key at aistudio.google.com/apikey — no credit card needed. Cloud features activate instantly after saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Goldy Ultra Pack — downloadable / attachable content pack
            item(key = "ultra_pack") {
                SettingsSectionCard(title = "Goldy Ultra Pack", icon = Icons.Default.FolderOpen) {
                    val info = ultraPackInfo
                    Text(
                        text = if (info == null || !info.installed) {
                            "Not attached. Download the content pack (3D models, app blueprints, style presets, video presets) or attach a .zip from your phone."
                        } else {
                            "Installed v${info.version} • ${info.totalFiles} files • ${info.modelCount} 3D models • ${info.blueprintCount} blueprints • ${info.styleCount} styles"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (ultraPackProgress != null && ultraPackProgress!! > 0 && ultraPackProgress!! < 100) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (ultraPackProgress != null) "Downloading… ${ultraPackProgress}%" else "Ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onDownloadUltraPack) {
                            Text("Download (~1 MB)")
                        }
                        Button(onClick = { ultraPackPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")) }) {
                            Text("Attach .zip")
                        }
                        IconButton(onClick = onRefreshUltraPack) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Ultra Pack info")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onExportUltraPack,
                        enabled = info?.installed == true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (info?.installed == true) "Export installed pack as .zip" else "Export (attach a pack first)")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pack contents: 3d_models/*.obj (open in Blender), app_blueprints/*.json (extra app ideas), style_presets/*.json (anime/Ghibli/cyber styles), video_presets.json (edit recipes).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Skydive Live IDE — local OpenAI-compatible LLM endpoint
            item(key = "local_ai") {
                SettingsSectionCard(title = "Skydive Local LLM", icon = Icons.Outlined.OfflineBolt) {
                    Text(
                        text = "Runs a real local model on your phone (llama-server / Ollama) with OpenAI-compatible streaming. No API key or internet needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.localAiEndpoint,
                        onValueChange = onUpdateLocalAiEndpoint,
                        label = { Text("Local AI endpoint") },
                        placeholder = { Text("http://127.0.0.1:8080") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_ai_endpoint")
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Default: http://127.0.0.1:8080 (start with ./goldie.sh). Skydive Live IDE uses this first, then falls back to Gemini or offline starter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Voice & Speech Controls
            item(key = "voice") {
                SettingsSectionCard(title = "Female Voice & Vocal Tone", icon = Icons.Default.RecordVoiceOver) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Natural AI Female Voice", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Uses expressive Gemini studio voice (online) instead of robotic TTS",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.useAiFemaleVoice,
                            onCheckedChange = onToggleAiFemaleVoice,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = GoldAccent)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Vocal Tone / Mood",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    VoiceTone.entries.forEach { tone ->
                        val selected = settings.voiceTone == tone
                        Surface(
                            onClick = { onSelectVoiceTone(tone) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) GoldAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .border(
                                    1.dp,
                                    if (selected) GoldAccent else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("tone_option_${tone.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${tone.displayName}  •  ${tone.geminiVoiceName}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = tone.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = GoldAccent)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hands-free Wake Listener", style = MaterialTheme.typography.titleSmall)
                            Text("Keep listening for \"${settings.wakeWord}\" while app is open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.wakeWordEnabled,
                            onCheckedChange = onToggleWakeWord,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = GoldAccent)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Speak Replies Aloud", style = MaterialTheme.typography.titleSmall)
                            Text("Automatically read answers to ${settings.userName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.autoSpeakEnabled,
                            onCheckedChange = onToggleAutoSpeak,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = GoldAccent)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Offline Speech Rate: %.1fx".format(settings.speechRate), style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = settings.speechRate,
                        onValueChange = onUpdateSpeechRate,
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent)
                    )
                    Text("Offline Voice Pitch: %.1fx".format(settings.speechPitch), style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = settings.speechPitch,
                        onValueChange = onUpdateSpeechPitch,
                        valueRange = 0.6f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent)
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_voice_button")
                    ) {
                        Icon(Icons.Default.Hearing, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Test ${settings.voiceTone.displayName} Female Voice")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenSystemTtsSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_tts_settings_button")
                    ) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Change Google Voice Pack (Phone Settings)")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tip: Say \"flirty mode\", \"angry mode\", \"polite mode\", or \"normal mode\" anytime to switch Goldy's female voice tone!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // System Integration, Screen Companion & Replace Google Assistant
            item(key = "system_assistant") {
                SettingsSectionCard(title = "Replace Google & Screen Access", icon = Icons.Default.PhoneAndroid) {
                    Text(
                        text = "Make Goldy your phone's default Digital Assistant, enable optional screen reading & gestures, or configure Smart Lock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onOpenDefaultAssistantSettings,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("set_default_assistant_button")
                    ) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Set Goldy as Default Assistant")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_accessibility_button")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isScreenAccessEnabled) "Screen Companion: ON (Manage)" else "Enable Screen Access (Accessibility)"
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenSmartLockSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_smart_lock_button")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Smart Lock / Extend Unlock Settings")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Note: For security, Android blocks all apps from bypassing PIN, pattern, or fingerprint lock via voice. Swipe-only locks dismiss automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Liquid Glass Floating Bubble Overlay & Auto-Answer Calls
            item(key = "liquid_overlay_and_calls") {
                SettingsSectionCard(title = "Liquid Glass Overlay & Auto-Call", icon = Icons.Default.Layers) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liquid Glass Floating Orb", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Gemini-style draggable home screen orb with Screen Share, auto-type, Instagram & CapCut launch",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.floatingOverlayEnabled && canDrawOverlay,
                            onCheckedChange = onToggleFloatingOverlay,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = GoldAccent),
                            modifier = Modifier.testTag("floating_overlay_switch")
                        )
                    }
                    if (!canDrawOverlay) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = GoldAccent.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, GoldAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Settings mein option nahi dikh raha?",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldAccent
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Android 13–16 par sideloaded APK ke liye pehle App Info → top-right ⋮ → \"Allow restricted settings\" ON karna padta hai. Phir \"Display over other apps\" dikhega/unlock hoga. (In-app Goldy orb bina permission ke bhi chalta hai!)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onOpenAppInfoSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_app_info_restricted_button")
                                ) {
                                    Text("1. Open App Info (⋮ → Allow Restricted)")
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = onOpenOverlayAppList,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_overlay_list_button")
                                ) {
                                    Text("2. Open Overlay App List (Find Goldy)")
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = onOpenOverlayPermission,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("grant_overlay_permission_button")
                                ) {
                                    Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("3. Direct Goldy Overlay Page")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Call, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Auto-Answer Incoming Calls", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "Automatically attend ringing calls and send you a high-priority alert notification",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoAnswerCalls,
                            onCheckedChange = onToggleAutoAnswerCalls,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = GoldAccent),
                            modifier = Modifier.testTag("auto_answer_calls_switch")
                        )
                    }
                }
            }

            // External Data Pack / OBB / Local Knowledge File
            item(key = "external_data_pack") {
                val badgeText = when {
                    dataPackStatus.isVerifying -> "CHECKING"
                    dataPackStatus.isConnected -> "CONNECTED"
                    !dataPackStatus.uriString.isNullOrBlank() -> "MISSING"
                    else -> "NOT LINKED"
                }
                val badgeColor = when {
                    dataPackStatus.isConnected -> EmeraldReady
                    dataPackStatus.isVerifying -> SkyInfo
                    !dataPackStatus.uriString.isNullOrBlank() -> MaterialTheme.colorScheme.error
                    else -> GoldAccent
                }
                SettingsSectionCard(title = "Data Files (OBB / Data Pack)", icon = Icons.Default.FolderOpen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Link external downloaded data or knowledge files",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill(label = badgeText, accentColor = badgeColor)
                    }

                    if (!dataPackStatus.uriString.isNullOrBlank() || !dataPackStatus.displayName.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    badgeColor.copy(alpha = 0.55f),
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = dataPackStatus.displayName ?: "Linked Data File",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                val typeLabel = if (dataPackStatus.isTextKnowledge) {
                                    "Knowledge Pack • ${dataPackStatus.indexedChunkCount} sections"
                                } else {
                                    "Binary / OBB Pack"
                                }
                                Text(
                                    text = "${dataPackStatus.formattedSize}  •  $typeLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GoldAccent
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = dataPackStatus.statusNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Keep the APK small (~26 MB) and select any downloaded data file (.txt, .md, .json, .csv, .bin, .obb, .zip, .gguf) right from your phone. Goldy reconnects it automatically on launch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { dataPackPicker.launch(arrayOf("*/*")) },
                        enabled = !dataPackStatus.isVerifying,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_data_pack_button")
                    ) {
                        if (dataPackStatus.isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = PureBlack,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Connecting Data File…")
                        } else {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (dataPackStatus.uriString.isNullOrBlank()) "Select Data File" else "Change Data File"
                            )
                        }
                    }

                    if (!dataPackStatus.uriString.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onReverifyDataPack,
                                enabled = !dataPackStatus.isVerifying,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reverify_data_pack_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Re-check")
                            }
                            OutlinedButton(
                                onClick = onDisconnectDataPack,
                                enabled = !dataPackStatus.isVerifying,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("disconnect_data_pack_button")
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }

            // Appearance & Storage
            item(key = "appearance_storage") {
                SettingsSectionCard(title = "Appearance & Local Data", icon = Icons.Default.DarkMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Obsidian Dark Theme", style = MaterialTheme.typography.titleSmall)
                            Text("Matches Goldy's pure black & white G logo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.darkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = GoldAccent)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onClearChat,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Chat")
                        }
                        OutlinedButton(
                            onClick = onClearProjects,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Builds")
                        }
                    }
                }
            }

            // Brand About Card
            item(key = "about") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PureBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GoldyLogoMark(size = 56.dp, cornerRadius = 16.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                "Goldy",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = GothicDisplayFontFamily
                                ),
                                color = PureWhite
                            )
                            Text(
                                "Created by Faiz • Built for ${settings.userName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldAccent
                            )
                            Text(
                                "English • हिन्दी • Hinglish • Offline Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            item(key = "bottom_pad") { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
