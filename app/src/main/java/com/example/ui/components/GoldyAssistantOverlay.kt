package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.example.data.AssistantSettings
import com.example.data.VoiceListenState
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GothicDisplayFontFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

/**
 * Floating Gemini-style voice overlay that rises from the bottom when "Hey Goldy"
 * triggers or Goldy is launched via Android's Digital Assistant gesture.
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
    onMicOrStopClick: () -> Unit,
    onReplayLatest: () -> Unit,
    onOpenFullChat: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "goldy_overlay_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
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
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
            ) {
                val activeGlowAlpha = when (voiceState) {
                    is VoiceListenState.ActiveListening -> (0.45f + rmsLevel * 0.5f).coerceIn(0.45f, 1f)
                    is VoiceListenState.Speaking, is VoiceListenState.Processing -> pulse
                    else -> 0.32f
                }
                val glowColor = when (voiceState) {
                    is VoiceListenState.ActiveListening -> PureWhite
                    is VoiceListenState.Speaking -> GoldAccent
                    is VoiceListenState.Processing -> SkyInfo
                    else -> PureWhite.copy(alpha = 0.5f)
                }

                Surface(
                    shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                    color = Color(0xFF0A0A0D),
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .border(
                            width = 1.5.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    glowColor.copy(alpha = activeGlowAlpha * 0.4f),
                                    glowColor.copy(alpha = activeGlowAlpha),
                                    GoldAccent.copy(alpha = activeGlowAlpha * 0.7f)
                                )
                            ),
                            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                        )
                        .testTag("goldy_assistant_overlay")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top drag handle
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(PureWhite.copy(alpha = 0.25f))
                        )
                        Spacer(Modifier.height(14.dp))

                        // Header row: G mark + Goldy + Mood pill + Close
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GoldyLogoMark(size = 34.dp, cornerRadius = 10.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Goldy",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = GothicDisplayFontFamily
                                    ),
                                    color = PureWhite
                                )
                                Text(
                                    text = when (voiceState) {
                                        is VoiceListenState.ActiveListening -> "Listening to ${settings.userName}…"
                                        is VoiceListenState.Processing -> "Thinking…"
                                        is VoiceListenState.Speaking -> "Speaking…"
                                        is VoiceListenState.Error -> voiceState.message
                                        else -> "Hi ${settings.userName}, how can I help?"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glowColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                label = settings.voiceTone.displayName.uppercase(),
                                accentColor = GoldAccent
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("overlay_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close voice overlay",
                                    tint = PureWhite.copy(alpha = 0.78f)
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // Gemini-style 5-bar reactive waveform
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(44.dp)
                        ) {
                            val heights = listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f)
                            heights.forEachIndexed { idx, weight ->
                                val level = when (voiceState) {
                                    is VoiceListenState.ActiveListening -> (0.25f + rmsLevel * 0.9f) * weight
                                    is VoiceListenState.Speaking, is VoiceListenState.Processing -> {
                                        val shifted = if (idx % 2 == 0) pulse else (1.3f - pulse)
                                        (0.32f + shifted * 0.52f) * weight
                                    }
                                    else -> 0.22f * weight
                                }.coerceIn(0.18f, 1f)
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .height((42.dp * level))
                                        .clip(RoundedCornerShape(50))
                                        .background(if (idx == 2) GoldAccent else glowColor)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Live partial transcript or reply card
                        val replyText = streamingReply?.takeIf { it.isNotBlank() }
                            ?: latestGoldyMessage?.text
                        if (partialTranscript.isNotBlank()) {
                            Text(
                                text = "\"$partialTranscript\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (!replyText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = PureWhite.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, PureWhite.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = replyText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = PureWhite,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(max = 180.dp)
                                            .verticalScroll(rememberScrollState())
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

                        Spacer(Modifier.height(18.dp))

                        // Bottom action bar: Open Chat + Big glowing Mic/Stop button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onOpenFullChat,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("overlay_open_chat_button")
                            ) {
                                Text("Open Chat", color = PureWhite)
                            }
                            val showStop = voiceState is VoiceListenState.ActiveListening ||
                                voiceState is VoiceListenState.Speaking
                            IconButton(
                                onClick = onMicOrStopClick,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(if (showStop) GoldAccent else PureWhite)
                                    .testTag("overlay_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (showStop) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (showStop) "Stop" else "Speak to Goldy",
                                    tint = PureBlack,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
