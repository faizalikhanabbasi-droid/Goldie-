package com.example.engine

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 60fps hardware-accelerated Gemini-style cosmic floating orb for the system overlay.
 * - Idle: serene breathing cosmic blue/violet glass sphere.
 * - Screen Sharing (minimized): tiny unobtrusive glowing orb with red live ring.
 * - Listening: expanding sonar vibration rings + live RMS reactive inner sound wave.
 * - Speaking: multi-frequency glowing harmonic waveform dancing inside & around the sphere.
 */
class GeminiFloatingOrbView(context: Context) : View(context) {

    enum class OrbMode {
        IDLE,
        LISTENING,
        SPEAKING,
        THINKING
    }

    var orbMode: OrbMode = OrbMode.IDLE
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var isScreenSharing: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private var smoothedRms: Float = 0f
    private var targetRms: Float = 0f
    private var phase: Float = 0f
    private var rippleProgress: Float = 0f

    private val wavePath = Path()
    private val secondWavePath = Path()

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val spherePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val secondWavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var animator: ValueAnimator? = null

    fun setVoiceRms(rmsDb: Float) {
        val norm = ((rmsDb + 2f) / 11f).coerceIn(0f, 1f)
        targetRms = norm
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startTicker()
    }

    override fun onDetachedFromWindow() {
        stopTicker()
        super.onDetachedFromWindow()
    }

    private fun startTicker() {
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val frac = anim.animatedFraction
                phase = (phase + 0.11f) % (2f * PI.toFloat())
                rippleProgress = frac
                smoothedRms += (targetRms - smoothedRms) * 0.25f
                if (orbMode == OrbMode.IDLE) {
                    targetRms *= 0.85f
                }
                invalidate()
            }
            start()
        }
    }

    private fun stopTicker() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val maxR = min(w, h) / 2f
        val activeVibrating = orbMode == OrbMode.LISTENING || orbMode == OrbMode.SPEAKING
        val coreR = maxR * (if (activeVibrating) 0.68f else 0.78f)

        val energy = when (orbMode) {
            OrbMode.LISTENING -> (0.48f + smoothedRms * 0.95f).coerceIn(0.35f, 1.35f)
            OrbMode.SPEAKING -> (0.75f + 0.3f * sin(phase * 2.2f)).coerceIn(0.45f, 1.25f)
            OrbMode.THINKING -> 0.52f
            OrbMode.IDLE -> if (isScreenSharing) 0.35f else 0.22f
        }

        // 1. Expanding outer sonar / acoustic vibration rings
        if (activeVibrating || orbMode == OrbMode.THINKING) {
            val ringCount = if (activeVibrating) 3 else 2
            for (i in 0 until ringCount) {
                val p = (rippleProgress + i / ringCount.toFloat()) % 1f
                val r = coreR + (maxR - coreR * 0.72f) * p * (0.65f + 0.38f * energy)
                val alpha = ((1f - p) * (if (orbMode == OrbMode.SPEAKING) 180f else 160f))
                    .toInt()
                    .coerceIn(0, 210)
                ringPaint.color = when {
                    isScreenSharing && i == 0 -> Color.argb(alpha, 239, 68, 68)
                    orbMode == OrbMode.SPEAKING && i % 2 == 1 -> Color.argb(alpha, 217, 101, 112)
                    i % 2 == 0 -> Color.argb(alpha, 56, 189, 248)
                    else -> Color.argb(alpha, 155, 114, 203)
                }
                ringPaint.strokeWidth = (maxR * 0.06f * (1f - p * 0.45f)).coerceAtLeast(2f)
                canvas.drawCircle(cx, cy, r.coerceAtMost(maxR * 0.98f), ringPaint)
            }
        }

        // 2. Cosmic outer aura glow
        val auraAlpha = (95 * energy).toInt().coerceIn(24, 150)
        haloPaint.shader = RadialGradient(
            cx,
            cy,
            maxR,
            intArrayOf(
                Color.argb(auraAlpha, 56, 189, 248),
                Color.argb(auraAlpha / 2, 155, 114, 203),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.25f, 0.7f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, maxR, haloPaint)

        // 3. Swirling iridescent Gemini sphere core (deep cosmic blue/cyan/violet liquid glass)
        val swirlX = cx + cos(phase) * coreR * 0.28f
        val swirlY = cy + sin(phase) * coreR * 0.24f
        spherePaint.shader = RadialGradient(
            swirlX,
            swirlY,
            coreR * 1.28f,
            intArrayOf(
                Color.parseColor("#DCEEFF"),
                Color.parseColor("#38BDF8"),
                Color.parseColor("#4285F4"),
                Color.parseColor("#7C3AED"),
                Color.parseColor("#0B0F1D")
            ),
            floatArrayOf(0.05f, 0.28f, 0.56f, 0.80f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, coreR, spherePaint)

        // 4. Inner real-time vibration soundwaves (listening or speaking)
        if (activeVibrating) {
            wavePath.reset()
            secondWavePath.reset()
            val samples = 24
            val leftX = cx - coreR * 0.68f
            val spanX = coreR * 1.36f
            val amp = coreR * (if (orbMode == OrbMode.SPEAKING) 0.34f else (0.18f + smoothedRms * 0.30f))
            for (s in 0..samples) {
                val t = s / samples.toFloat()
                val x = leftX + spanX * t
                val env = sin(t * PI).toFloat()
                val y1 = cy + sin(t * 9.5f + phase * (if (orbMode == OrbMode.SPEAKING) 3.2f else 2.1f)) *
                    cos(t * 4.2f - phase) * amp * env
                val y2 = cy + cos(t * 7.5f - phase * 2.5f) * amp * 0.62f * env
                if (s == 0) {
                    wavePath.moveTo(x, y1)
                    secondWavePath.moveTo(x, y2)
                } else {
                    wavePath.lineTo(x, y1)
                    secondWavePath.lineTo(x, y2)
                }
            }
            wavePaint.color = Color.argb(245, 255, 255, 255)
            wavePaint.strokeWidth = (coreR * 0.095f).coerceAtLeast(2.4f)
            canvas.drawPath(wavePath, wavePaint)

            secondWavePaint.color = Color.argb(200, 125, 211, 252)
            secondWavePaint.strokeWidth = (coreR * 0.06f).coerceAtLeast(1.8f)
            canvas.drawPath(secondWavePath, secondWavePaint)
        } else {
            // Breathing inner shimmer bar when idle or screen-sharing
            wavePaint.color = Color.argb(185, 255, 255, 255)
            wavePaint.strokeWidth = (coreR * 0.075f).coerceAtLeast(2f)
            val halfBar = coreR * 0.25f * (0.9f + 0.15f * sin(phase))
            canvas.drawLine(cx - halfBar, cy, cx + halfBar, cy, wavePaint)
        }

        // 5. Specular rim (glowing red when screen-sharing, luminous white/cyan otherwise)
        rimPaint.strokeWidth = (coreR * 0.065f).coerceAtLeast(1.6f)
        rimPaint.color = when {
            isScreenSharing -> Color.parseColor("#EF4444")
            orbMode == OrbMode.SPEAKING -> Color.parseColor("#E0F2FE")
            orbMode == OrbMode.LISTENING -> Color.parseColor("#7DD3FC")
            else -> Color.argb(145, 226, 232, 240)
        }
        canvas.drawCircle(cx, cy, coreR, rimPaint)
    }
}
