package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.VoiceListenState
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Pure black badge with crisp white "G" logo mark as explicitly requested by the user.
 */
@Composable
fun GoldyLogoMark(
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp,
    showSubtleBorder: Boolean = true,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.goldy_icon_g_gothic_1798660950448)
    } else null

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(PureBlack)
            .then(
                if (showSubtleBorder) {
                    Modifier.border(
                        width = 1.dp,
                        color = ObsidianBorder,
                        shape = RoundedCornerShape(cornerRadius)
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = R.drawable.goldy_icon_g_gothic_1798660950448,
            contentDescription = stringResource(R.string.goldy_logo_desc),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Interactive pulsing Voice Orb displaying Goldy's pure black & white G mark
 * surrounded by animated monochrome / champagne-gold voice rings.
 */
@Composable
fun GoldyVoiceOrb(
    voiceState: VoiceListenState,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = voiceState is VoiceListenState.ActiveListening ||
        voiceState is VoiceListenState.WakeListening ||
        voiceState is VoiceListenState.Speaking ||
        voiceState is VoiceListenState.Processing

    val transition = rememberInfiniteTransition(label = "orb_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    is VoiceListenState.ActiveListening -> 1100
                    is VoiceListenState.Speaking -> 900
                    is VoiceListenState.Processing -> 1200
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val ringColor = when (voiceState) {
        is VoiceListenState.ActiveListening -> MaterialTheme.colorScheme.secondary
        is VoiceListenState.Speaking -> MaterialTheme.colorScheme.primary
        is VoiceListenState.WakeListening -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
        is VoiceListenState.Processing -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
        is VoiceListenState.Error -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = modifier
            .size(216.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.30f
            val maxRadius = size.minDimension * 0.49f

            // Subtle ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = if (isActive) 0.22f else 0.08f),
                        Color.Transparent
                    ),
                    radius = maxRadius
                ),
                radius = maxRadius
            )

            // Outer pulsing wave rings
            val waveCount = if (isActive) 3 else 1
            for (i in 0 until waveCount) {
                val offset = (pulse + i / waveCount.toFloat()) % 1f
                val boost = if (voiceState is VoiceListenState.ActiveListening) rmsLevel * 18f else 0f
                val r = baseRadius + offset * (maxRadius - baseRadius) + boost
                val alpha = (1f - offset) * if (isActive) 0.58f else 0.22f
                drawCircle(
                    color = ringColor.copy(alpha = alpha),
                    radius = r.coerceAtMost(maxRadius),
                    style = Stroke(width = if (isActive) 2.5.dp.toPx() else 1.2.dp.toPx())
                )
            }

            // Crisp ring directly framing the G circle
            drawCircle(
                color = ringColor.copy(alpha = if (isActive) 0.9f else 0.38f),
                radius = baseRadius + 4.dp.toPx(),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Core pure black circle with white G logo
        GoldyLogoMark(
            size = 112.dp,
            cornerRadius = 56.dp,
            showSubtleBorder = false
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    accentColor: Color,
    dotColor: Color = accentColor,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.32f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp
            ),
            color = accentColor,
            maxLines = 1
        )
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun sharePlainText(context: Context, title: String, content: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, content)
    }
    context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
