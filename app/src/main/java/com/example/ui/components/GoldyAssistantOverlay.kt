package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val GeminiBlue = Color(0xFF4285F4)
private val GeminiViolet = Color(0xFF9B72CB)
private val GeminiRose = Color(0xFFD96570)
private val GeminiCyan = Color(0xFF38BDF8)
private val LiveRed = Color(0xFFEF4444)

/**
 * Cosmic Gemini-inspired living orb with real-time concentric listening ripples
 * and multi-frequency speech vibrations.
 */
@Composable
fun GeminiVibrationOrb(
    voiceState: VoiceListenState,
    rmsLevel: Float,
    accentColor: Color,
    isScreenSharing: Boolean = false,
    orbSize: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "gemini_orb")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )
    val ripple by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_ripple"
    )

    val isListening = voiceState is VoiceListenState.ActiveListening
    val isSpeaking = voiceState is VoiceListenState.Speaking
    val isProcessing = voiceState is VoiceListenState.Processing

    val liveEnergy = when {
        isListening -> (0.45f + rmsLevel * 0.95f).coerceIn(0.35f, 1.35f)
        isSpeaking -> (0.72f + 0.35f * sin(phase * 2f)).coerceIn(0.45f, 1.25f)
        isProcessing -> (0.45f + 0.25f * cos(phase)).coerceIn(0.3f, 0.85f)
        isScreenSharing -> 0.38f
        else -> 0.22f
    }

    Canvas(modifier = modifier.size(orbSize)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f
        val coreR = maxR * if (isListening || isSpeaking) 0.72f else 0.78f

        // 1. Expanding outer sonar / voice vibration rings while listening or speaking
        if (isListening || isSpeaking || isProcessing) {
            val ringCount = if (isListening || isSpeaking) 3 else 2
            for (i in 0 until ringCount) {
                val p = (ripple + i / ringCount.toFloat()) % 1f
                val ringRadius = coreR + (maxR - coreR * 0.75f) * p * (0.65f + 0.45f * liveEnergy)
                val alpha = ((1f - p) * (if (isSpeaking) 0.62f else 0.55f)).coerceIn(0f, 0.75f)
                val ringColor = when {
                    isScreenSharing && i == 0 -> LiveRed
                    isSpeaking && i % 2 == 1 -> GeminiRose
                    i % 2 == 0 -> GeminiCyan
                    else -> GeminiViolet
                }
                drawCircle(
                    color = ringColor.copy(alpha = alpha),
                    radius = ringRadius.coerceAtMost(maxR * 1.12f),
                    center = center,
                    style = Stroke(width = (maxR * 0.055f) * (1f - p * 0.5f))
                )
            }
        } else if (isScreenSharing) {
            // Subtle crisp red live ring during screen share
            drawCircle(
                color = LiveRed.copy(alpha = 0.65f),
                radius = coreR * 1.16f,
                center = center,
                style = Stroke(width = maxR * 0.06f)
            )
        }

        // 2. Outer cosmic aura halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GeminiCyan.copy(alpha = 0.34f * liveEnergy),
                    GeminiViolet.copy(alpha = 0.22f * liveEnergy),
                    Color.Transparent
                ),
                center = center,
                radius = maxR
            ),
            radius = maxR,
            center = center
        )

        // 3. Translucent iridescent liquid sphere body (matching Gemini Chrome screenshot!)
        val swirlX = center.x + cos(phase) * coreR * 0.28f
        val swirlY = center.y + sin(phase) * coreR * 0.24f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE0F2FE).copy(alpha = 0.85f),
                    GeminiCyan.copy(alpha = 0.82f),
                    GeminiBlue.copy(alpha = 0.90f),
                    GeminiViolet.copy(alpha = 0.92f),
                    Color(0xFF0A0F1E)
                ),
                center = Offset(swirlX, swirlY),
                radius = coreR * 1.25f
            ),
            radius = coreR,
            center = center
        )

        // 4. Inner multi-frequency acoustic vibration waveform / bars
        if (isListening || isSpeaking) {
            val wavePath = Path()
            val samples = 24
            val leftX = center.x - coreR * 0.68f
            val spanX = coreR * 1.36f
            val amp = coreR * (if (isSpeaking) 0.34f else (0.18f + rmsLevel * 0.28f))
            for (s in 0..samples) {
                val t = s / samples.toFloat()
                val x = leftX + spanX * t
                val envelope = sin(t * PI).toFloat()
                val waveY = sin(t * 9f + phase * (if (isSpeaking) 3f else 2f)) *
                    cos(t * 4f - phase) * amp * envelope
                val y = center.y + waveY
                if (s == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = PureWhite.copy(alpha = 0.95f),
                style = Stroke(width = (coreR * 0.095f).coerceAtLeast(2.5f), cap = StrokeCap.Round)
            )

            // Companion harmonic wave
            val secondPath = Path()
            for (s in 0..samples) {
                val t = s / samples.toFloat()
                val x = leftX + spanX * t
                val envelope = sin(t * PI).toFloat()
                val waveY = cos(t * 7f - phase * 2.4f) * amp * 0.65f * envelope
                val y = center.y + waveY
                if (s == 0) secondPath.moveTo(x, y) else secondPath.lineTo(x, y)
            }
            drawPath(
                path = secondPath,
                color = accentColor.copy(alpha = 0.78f),
                style = Stroke(width = (coreR * 0.06f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            )
        } else {
            // Subtle breathing inner light bar when idle or screen sharing
            val barW = coreR * 0.56f
            drawLine(
                color = PureWhite.copy(alpha = 0.75f),
                start = Offset(center.x - barW * 0.45f, center.y),
                end = Offset(center.x + barW * 0.45f, center.y),
                strokeWidth = (coreR * 0.075f).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
        }

        // 5. Crisp specular glass rim
        drawCircle(
            color = if (isScreenSharing) LiveRed.copy(alpha = 0.9f) else PureWhite.copy(alpha = 0.55f),
            radius = coreR,
            center = center,
            style = Stroke(width = (coreR * 0.065f).coerceAtLeast(1.5f))
        )
    }
}

/**
 * Floating Google Gemini-style overlay for Goldy (Chief Manager) & her 4-agent squad
 * (JARVIS, FRIDAY, ULTRON, VISION), featuring an enlarged living vibration orb,
 * continuous live screen sharing, and real-time Gemini-style Subtitles ("CC").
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
    liveSpeakingCaption: String = "",
    squadState: SquadUiState = SquadUiState(),
    screenShareState: LiveScreenShareState = LiveScreenShareState(),
    overlayAutoVoice: Boolean = true,
    onToggleOverlayAutoVoice: () -> Unit = {},
    onToggleSubtitles: () -> Unit = {},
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
                .background(
                    if (screenShareState.isSharing) Color.Black.copy(alpha = 0.28f)
                    else Color.Black.copy(alpha = 0.58f)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + scaleIn(initialScale = 0.92f) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + scaleOut(targetScale = 0.92f) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Gemini-style translucent Live Subtitle Box right above the popup sheet!
                    val subtitleDisplay = when {
                        partialTranscript.isNotBlank() -> partialTranscript
                        voiceState is VoiceListenState.Speaking && liveSpeakingCaption.isNotBlank() -> liveSpeakingCaption
                        !streamingReply.isNullOrBlank() -> streamingReply
                        voiceState is VoiceListenState.Speaking && latestGoldyMessage != null -> latestGoldyMessage.text
                        else -> ""
                    }.trim()

                    if (settings.subtitlesEnabled && subtitleDisplay.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xD90E1017),
                            tonalElevation = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .border(1.dp, PureWhite.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                                .testTag("overlay_live_subtitle_box")
                        ) {
                            Text(
                                text = subtitleDisplay,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Medium,
                                color = PureWhite,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }

                    // Main large expanded Gemini popup sheet
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = Color(0xF511131A),
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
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
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.horizontalGradient(listOf(GeminiBlue, GeminiViolet, GoldAccent))
                                    )
                            )
                            Spacer(Modifier.height(10.dp))

                            // Header: Big Title + CC Subtitle toggle + Auto-Voice toggle + Vision + Minimize
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (activeAgent == SquadAgentId.GOLDY) "Goldy Live" else "Goldy → ${activeAgent.displayName}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            screenShareState.isSharing -> "LIVE SCREEN • ${screenShareState.formattedDuration} • FRIDAY watching"
                                            voiceState is VoiceListenState.ActiveListening -> "Sun rahi hoon ${settings.userName} Sir… bolte raho"
                                            voiceState is VoiceListenState.Processing -> "${activeAgent.displayName} soch raha hai…"
                                            voiceState is VoiceListenState.Speaking -> "Goldy bol rahi hai…"
                                            voiceState is VoiceListenState.Error -> voiceState.message
                                            overlayAutoVoice -> "Auto-Voice ON • Ready for ${settings.userName} Sir"
                                            else -> "${activeAgent.roleTitle} ready"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            screenShareState.isSharing -> Color(0xFFFCA5A5)
                                            voiceState is VoiceListenState.ActiveListening -> GeminiCyan
                                            voiceState is VoiceListenState.Speaking -> GeminiRose
                                            else -> activeAgent.accentColor
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Subtitles (CC) toggle chip
                                Surface(
                                    onClick = onToggleSubtitles,
                                    shape = RoundedCornerShape(50),
                                    color = if (settings.subtitlesEnabled) GeminiCyan.copy(alpha = 0.22f) else PureWhite.copy(alpha = 0.08f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(
                                            width = 1.dp,
                                            color = if (settings.subtitlesEnabled) GeminiCyan else PureWhite.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(50)
                                        )
                                        .testTag("overlay_subtitles_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ClosedCaption,
                                            contentDescription = "Toggle Live Subtitles",
                                            tint = if (settings.subtitlesEnabled) GeminiCyan else PureWhite.copy(alpha = 0.72f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (settings.subtitlesEnabled) "CC" else "OFF",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (settings.subtitlesEnabled) GeminiCyan else PureWhite.copy(alpha = 0.72f)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(6.dp))

                                // Auto-Voice toggle chip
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
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }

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

                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("overlay_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Minimize overlay",
                                        tint = PureWhite.copy(alpha = 0.85f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // Large central reactive Gemini Voice Vibration Orb (expanded & pulsing!)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onMicOrStopClick)
                                    .padding(4.dp)
                                    .testTag("overlay_center_vibration_orb")
                            ) {
                                GeminiVibrationOrb(
                                    voiceState = voiceState,
                                    rmsLevel = rmsLevel,
                                    accentColor = activeAgent.accentColor,
                                    isScreenSharing = screenShareState.isSharing,
                                    orbSize = 82.dp
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            // Live Screen Share control banner
                            Surface(
                                onClick = onToggleScreenShare,
                                shape = RoundedCornerShape(16.dp),
                                color = if (screenShareState.isSharing) LiveRed.copy(alpha = 0.14f) else PureWhite.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = if (screenShareState.isSharing) LiveRed.copy(alpha = 0.72f) else PureWhite.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .testTag("overlay_screen_share_toggle")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (screenShareState.isSharing && screenShareState.lastFrameBitmap != null) {
                                        Image(
                                            bitmap = screenShareState.lastFrameBitmap.asImageBitmap(),
                                            contentDescription = "Live screen preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 32.dp, height = 44.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .border(1.dp, LiveRed, RoundedCornerShape(6.dp))
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    } else {
                                        Icon(
                                            imageVector = if (screenShareState.isSharing) Icons.Default.StopScreenShare else Icons.Default.PresentToAll,
                                            contentDescription = null,
                                            tint = if (screenShareState.isSharing) LiveRed else GeminiCyan,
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
                                            color = if (screenShareState.isSharing) Color(0xFFFCA5A5) else PureWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (screenShareState.isSharing) {
                                                "${screenShareState.framesCaptured} frames • ${screenShareState.statusNote}"
                                            } else {
                                                "Share entire screen or single app live"
                                            },
                                            fontSize = 11.sp,
                                            color = PureWhite.copy(alpha = 0.7f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusPill(
                                        label = if (screenShareState.isSharing) "STOP" else "SHARE",
                                        accentColor = if (screenShareState.isSharing) LiveRed else GeminiCyan
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // 5-member Agent Squad switcher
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

                            // Latest reply summary card inside overlay
                            val replyText = streamingReply?.takeIf { it.isNotBlank() } ?: latestGoldyMessage?.text
                            if (!replyText.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = PureWhite.copy(alpha = 0.06f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, PureWhite.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = replyText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PureWhite,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (latestGoldyMessage != null && streamingReply.isNullOrBlank()) {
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

                            // Gemini floating bottom input bar + glowing Mic/Stop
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
}

/**
 * Compact round Gemini-style animated vibration orb when minimized.
 * Shrinks to a tiny unobtrusive 44.dp sphere during Screen Share and expands big when popped up.
 */
@Composable
fun FloatingGeminiPill(
    isScreenSharing: Boolean,
    shareDuration: String,
    activeAgent: SquadAgentId,
    voiceState: VoiceListenState = VoiceListenState.Idle,
    rmsLevel: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetOrbSize by animateDpAsState(
        targetValue = when {
            isScreenSharing -> 44.dp
            voiceState is VoiceListenState.ActiveListening || voiceState is VoiceListenState.Speaking -> 62.dp
            else -> 54.dp
        },
        animationSpec = spring(dampingRatio = 0.72f),
        label = "floating_orb_size"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .shadow(16.dp, CircleShape, ambientColor = GeminiBlue, spotColor = GeminiViolet)
            .clickable(onClick = onClick)
            .testTag("floating_gemini_pill")
    ) {
        GeminiVibrationOrb(
            voiceState = voiceState,
            rmsLevel = rmsLevel,
            accentColor = activeAgent.accentColor,
            isScreenSharing = isScreenSharing,
            orbSize = targetOrbSize
        )
    }
}
