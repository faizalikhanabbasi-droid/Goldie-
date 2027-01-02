package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AssistantSettings
import com.example.data.VoiceListenState
import com.example.data.local.ChatMessageEntity
import com.example.engine.LiveScreenShareState
import com.example.engine.SquadAgentId
import com.example.engine.SquadUiState
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite

private val GeminiBlue = Color(0xFF4285F4)
private val GeminiViolet = Color(0xFF9B72CB)
private val GeminiRose = Color(0xFFD96570)
private val GeminiCyan = Color(0xFF38BDF8)

/**
 * Floating Google Gemini-style overlay for Goldy (Chief Manager) & her 4-agent squad
 * (JARVIS, FRIDAY, ULTRON, VISION), with continuous live screen sharing that stays open
 * until the user explicitly stops it.
 */
@Composable
fun GoldyAssistantOverlay(
    visible: Boolean,
    settings: AssistantSettings,
    voiceState: VoiceListenState,
    rmsLevel: Float,
    partialTranscript: String,
    streamingReply: String?,
    latestGoldyMessage: ChatMessageEntity?,
    squadState: SquadUiState = SquadUiState(),
    screenShareState: LiveScreenShareState = LiveScreenShareState(),
    overlayAutoVoice: Boolean = true,
    onToggleOverlayAutoVoice: () -> Unit = {},
    onToggleScreenShare: () -> Unit = {},
    onSelectAgent: (SquadAgentId) -> Unit = {},
    onRunVisionAudit: () -> Unit = {},
    onSubmitQuickPrompt: (String) -> Unit = {},
    onMicOrStopClick: () -> Unit,
    onReplayLatest: () -> Unit,
    onOpenFullChat: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "gemini_overlay_glow")
    val pulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "border_sweep"
    )

    var quickInput by remember { mutableStateOf("") }

    val activeAgent = squadState.activeAgent
    val borderBrush = Brush.horizontalGradient(
        colors = listOf(
            GeminiBlue.copy(alpha = 0.65f + 0.3f * sweep),
            GeminiViolet.copy(alpha = 0.85f),
            GeminiRose.copy(alpha = 0.6f + 0.35f * (1f - sweep)),
            activeAgent.accentColor.copy(alpha = 0.85f)
        )
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Lighter scrim when live screen share is active so the screen behind stays clear
                .background(
                    if (screenShareState.isSharing) Color.Black.copy(alpha = 0.28f)
                    else Color.Black.copy(alpha = 0.56f)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + scaleIn(initialScale = 0.94f) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + scaleOut(targetScale = 0.94f) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color(0xF511131A),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 580.dp)
                        .shadow(24.dp, RoundedCornerShape(30.dp), ambientColor = GeminiBlue, spotColor = GeminiViolet)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .border(width = 2.dp, brush = borderBrush, shape = RoundedCornerShape(30.dp))
                        .testTag("goldy_assistant_overlay")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top Gemini floating handle bar
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(listOf(GeminiBlue, GeminiViolet, GoldAccent))
                                )
                        )
                        Spacer(Modifier.height(10.dp))

                        // Header: Sparkle + Goldy Manager + Vision badge + Screen Share / Minimize / Close
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(GeminiBlue, GeminiViolet, activeAgent.accentColor))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Goldy Floating AI",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (activeAgent == SquadAgentId.GOLDY) "Goldy" else "Goldy → ${activeAgent.displayName}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = when {
                                        screenShareState.isSharing -> "LIVE SCREEN • ${screenShareState.formattedDuration} • FRIDAY watching"
                                        voiceState is VoiceListenState.ActiveListening && overlayAutoVoice -> "Auto-Voice ON • Sun rahi hoon, bolte raho…"
                                        voiceState is VoiceListenState.ActiveListening -> "Listening to ${settings.userName}…"
                                        voiceState is VoiceListenState.Processing -> "${activeAgent.displayName} working…"
                                        voiceState is VoiceListenState.Speaking && overlayAutoVoice -> "Speaking… (auto-mic after)"
                                        voiceState is VoiceListenState.Speaking -> "Speaking…"
                                        voiceState is VoiceListenState.Error -> voiceState.message
                                        overlayAutoVoice -> "Auto-Voice ON • Waiting for ${settings.userName}"
                                        else -> "${activeAgent.roleTitle} ready"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (screenShareState.isSharing || (overlayAutoVoice && voiceState is VoiceListenState.ActiveListening)) EmeraldReady else activeAgent.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Continuous Auto-Voice toggle pill (Gemini Live-style hands-free loop)
                            Surface(
                                onClick = onToggleOverlayAutoVoice,
                                shape = RoundedCornerShape(50),
                                color = if (overlayAutoVoice) EmeraldReady.copy(alpha = 0.2f) else PureWhite.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(
                                        width = 1.dp,
                                        color = if (overlayAutoVoice) EmeraldReady else PureWhite.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .testTag("overlay_auto_voice_toggle")
                            ) {
                                Text(
                                    text = if (overlayAutoVoice) "AUTO ON" else "AUTO",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (overlayAutoVoice) EmeraldReady else PureWhite.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }

                            // Vision quick audit button
                            IconButton(
                                onClick = onRunVisionAudit,
                                modifier = Modifier.testTag("overlay_vision_audit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BugReport,
                                    contentDescription = "Run Vision Bug Audit",
                                    tint = if (squadState.visionBugCount > 0) Color(0xFFFB7185) else EmeraldReady,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Minimize (keeps Screen Share active!)
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("overlay_close_button")
                            ) {
                                Icon(
                                    imageVector = if (screenShareState.isSharing) Icons.Default.KeyboardArrowDown else Icons.Default.Close,
                                    contentDescription = if (screenShareState.isSharing) "Minimize while screen sharing" else "Close overlay",
                                    tint = PureWhite.copy(alpha = 0.85f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Live Screen Share control banner (Persistent — never drops after 1s)
                        Surface(
                            onClick = onToggleScreenShare,
                            shape = RoundedCornerShape(16.dp),
                            color = if (screenShareState.isSharing) EmeraldReady.copy(alpha = 0.14f) else PureWhite.copy(alpha = 0.06f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = if (screenShareState.isSharing) EmeraldReady.copy(alpha = 0.7f) else PureWhite.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("overlay_screen_share_toggle")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (screenShareState.isSharing && screenShareState.lastFrameBitmap != null) {
                                    Image(
                                        bitmap = screenShareState.lastFrameBitmap.asImageBitmap(),
                                        contentDescription = "Live screen preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 34.dp, height = 46.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(1.dp, EmeraldReady, RoundedCornerShape(6.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                } else {
                                    Icon(
                                        imageVector = if (screenShareState.isSharing) Icons.Default.StopScreenShare else Icons.Default.PresentToAll,
                                        contentDescription = null,
                                        tint = if (screenShareState.isSharing) EmeraldReady else GeminiCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (screenShareState.isSharing) {
                                            "Screen Sharing LIVE (${screenShareState.formattedDuration})"
                                        } else {
                                            "Share Screen Live with Goldy & FRIDAY"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (screenShareState.isSharing) EmeraldReady else PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (screenShareState.isSharing) {
                                            "${screenShareState.framesCaptured} frames • ${screenShareState.statusNote}"
                                        } else {
                                            "Continuous stream — stays ON until you tap Stop"
                                        },
                                        fontSize = 11.sp,
                                        color = PureWhite.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    label = if (screenShareState.isSharing) "STOP" else "SHARE",
                                    accentColor = if (screenShareState.isSharing) Color(0xFFFB7185) else GeminiCyan
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // 5-member Agent Squad switcher (Goldy Manager + 4 AI Specialists)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SquadAgentId.entries.forEach { agent ->
                                val selected = agent == activeAgent
                                Surface(
                                    onClick = { onSelectAgent(agent) },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) agent.accentColor.copy(alpha = 0.22f) else PureWhite.copy(alpha = 0.06f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(
                                            width = if (selected) 1.2.dp else 1.dp,
                                            color = if (selected) agent.accentColor else PureWhite.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(50)
                                        )
                                        .testTag("overlay_agent_${agent.code.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(agent.accentColor)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = agent.code,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) agent.accentColor else PureWhite.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Reactive Gemini waveform
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(34.dp)
                        ) {
                            val colors = listOf(GeminiBlue, GeminiViolet, GoldAccent, GeminiRose, GeminiCyan)
                            val weights = listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f)
                            weights.forEachIndexed { idx, w ->
                                val lvl = when (voiceState) {
                                    is VoiceListenState.ActiveListening -> (0.28f + rmsLevel * 0.9f) * w
                                    is VoiceListenState.Speaking, is VoiceListenState.Processing -> {
                                        val wave = if (idx % 2 == 0) pulse else (1.4f - pulse)
                                        (0.32f + wave * 0.52f) * w
                                    }
                                    else -> if (screenShareState.isSharing) (0.25f + 0.35f * pulse) * w else 0.22f * w
                                }.coerceIn(0.18f, 1f)
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(32.dp * lvl)
                                        .clip(RoundedCornerShape(50))
                                        .background(colors[idx])
                                )
                            }
                        }

                        // Live transcript or latest manager/agent reply
                        val replyText = streamingReply?.takeIf { it.isNotBlank() } ?: latestGoldyMessage?.text
                        if (partialTranscript.isNotBlank() || !replyText.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PureWhite.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, PureWhite.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (partialTranscript.isNotBlank()) "\"$partialTranscript\"" else replyText.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PureWhite,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (latestGoldyMessage != null && streamingReply.isNullOrBlank() && partialTranscript.isBlank()) {
                                        IconButton(
                                            onClick = onReplayLatest,
                                            modifier = Modifier.testTag("overlay_replay_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Replay voice reply",
                                                tint = GoldAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Gemini floating bottom input bar: text ask + open chat + glowing Mic/Stop
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = quickInput,
                                onValueChange = { quickInput = it },
                                placeholder = {
                                    Text(
                                        text = "Ask ${activeAgent.displayName}…",
                                        fontSize = 13.sp,
                                        color = PureWhite.copy(alpha = 0.55f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(50),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = PureWhite,
                                    unfocusedTextColor = PureWhite,
                                    focusedContainerColor = PureWhite.copy(alpha = 0.08f),
                                    unfocusedContainerColor = PureWhite.copy(alpha = 0.06f),
                                    focusedBorderColor = activeAgent.accentColor,
                                    unfocusedBorderColor = PureWhite.copy(alpha = 0.16f)
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val txt = quickInput.trim()
                                        if (txt.isNotEmpty()) {
                                            onSubmitQuickPrompt(txt)
                                            quickInput = ""
                                        }
                                    }
                                ),
                                trailingIcon = {
                                    if (quickInput.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                val txt = quickInput.trim()
                                                if (txt.isNotEmpty()) {
                                                    onSubmitQuickPrompt(txt)
                                                    quickInput = ""
                                                }
                                            },
                                            modifier = Modifier.testTag("overlay_send_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Send prompt",
                                                tint = activeAgent.accentColor,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overlay_quick_input")
                            )

                            val showStop = voiceState is VoiceListenState.ActiveListening ||
                                voiceState is VoiceListenState.Speaking
                            IconButton(
                                onClick = onMicOrStopClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (showStop) {
                                            Brush.linearGradient(listOf(GoldAccent, GeminiRose))
                                        } else {
                                            Brush.linearGradient(listOf(GeminiBlue, GeminiViolet))
                                        }
                                    )
                                    .testTag("overlay_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (showStop) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (showStop) "Stop" else "Speak to Goldy",
                                    tint = if (showStop) PureBlack else PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Open Full Workspace",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenFullChat)
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                    .testTag("overlay_open_chat_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact floating Gemini pill shown when the overlay is minimized
 * so Live Screen Share stays visibly active and re-openable in 1 tap.
 */
@Composable
fun FloatingGeminiPill(
    isScreenSharing: Boolean,
    shareDuration: String,
    activeAgent: SquadAgentId,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mini_gemini_pill")
    val glow by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(950),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mini_glow"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color(0xF011131A),
        tonalElevation = 10.dp,
        modifier = modifier
            .shadow(16.dp, RoundedCornerShape(50), ambientColor = GeminiBlue, spotColor = GeminiViolet)
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        if (isScreenSharing) EmeraldReady.copy(alpha = glow) else GeminiBlue,
                        GeminiViolet,
                        activeAgent.accentColor
                    )
                ),
                shape = RoundedCornerShape(50)
            )
            .testTag("floating_gemini_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(GeminiBlue, GeminiViolet, activeAgent.accentColor))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Open Floating Goldy",
                    tint = PureWhite,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isScreenSharing) "LIVE $shareDuration" else "Goldy AI",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isScreenSharing) EmeraldReady else PureWhite
            )
        }
    }
}
