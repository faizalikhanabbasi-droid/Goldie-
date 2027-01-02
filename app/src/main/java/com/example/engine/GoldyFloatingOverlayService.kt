package com.example.engine

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import androidx.core.content.ContextCompat
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.text.method.ScrollingMovementMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.repository.SettingsRepository
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Liquid Glass Gemini-style draggable floating Goldy orb + expandable live voice & screen pill.
 *
 * Capabilities:
 * - Translucent Liquid Glass iridescent orb positioned safely on the right side (never over clock/status bar)
 * - Smooth drag + automatic edge snapping clamped inside safe screen margins
 * - Expandable Liquid Glass voice card with FULL scrollable reply text (never truncated mid-word)
 * - Built-in "Screen" share/read button wired to GoldyScreenService (AccessibilityService)
 * - Live voice commands from any app: auto-type ("type hello"), tap ("tap send"), scroll, back, home,
 *   Instagram/WhatsApp/CapCut/Blender launch, plus all offline Goldy smart replies & TTS!
 */
class GoldyFloatingOverlayService : Service(), TextToSpeech.OnInitListener {

    companion object {
        private const val CHANNEL_ID = "goldy_floating_overlay"
        private const val NOTIFICATION_ID = 4401
        const val ACTION_STOP = "com.example.goldy.OVERLAY_STOP"
        const val ACTION_REFRESH_WAKE = "com.example.goldy.OVERLAY_REFRESH_WAKE"
        const val ACTION_PAUSE_WAKE = "com.example.goldy.OVERLAY_PAUSE_WAKE"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var isAppInForeground: Boolean = false

        fun canDrawOverlay(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else true

        fun hasMicPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        fun start(context: Context) {
            if (!canDrawOverlay(context)) return
            val intent = Intent(context, GoldyFloatingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GoldyFloatingOverlayService::class.java))
        }

        fun notifyWakeSettingChanged(context: Context) {
            if (!isRunning) return
            runCatching {
                context.startService(
                    Intent(context, GoldyFloatingOverlayService::class.java).apply {
                        action = ACTION_REFRESH_WAKE
                    }
                )
            }
        }

        fun pauseWakeForApp(context: Context) {
            if (!isRunning) return
            runCatching {
                context.startService(
                    Intent(context, GoldyFloatingOverlayService::class.java).apply {
                        action = ACTION_PAUSE_WAKE
                    }
                )
            }
        }
    }

    private lateinit var windowManager: WindowManager
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var connectorManager: PhoneConnectorManager
    private lateinit var localEngine: LocalAssistantEngine
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var bubbleView: GeminiFloatingOrbView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var pillView: View? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var subtitleView: TextView? = null
    private var subtitleParams: WindowManager.LayoutParams? = null

    private var statusTextView: TextView? = null
    private var replyTextView: TextView? = null
    private var micButtonView: TextView? = null
    private var wakeButtonView: TextView? = null
    private var autoVoiceButtonView: TextView? = null
    private var subtitleToggleView: TextView? = null
    private var screenShareButtonView: TextView? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var isListening = false
    private var isSpeaking = false
    private var isWakeModeActive = false
    private var autoVoiceMode = true
    private var userPausedMic = false
    private var wakeRestartPending = false
    private var autoRelistenPending = false
    private var wakeConsecutiveErrors = 0
    private var activeConsecutiveErrors = 0
    private var isPillExpanded = false
    private var isScreenShareActive = false
    private var subtitleHideRunnable: Runnable? = null
    private var subtitleTickerRunnable: Runnable? = null

    private val wakeRestartRunnable = Runnable {
        wakeRestartPending = false
        if (isRunning && !isAppInForeground && !isListening && !isSpeaking && shouldRunBackgroundWake()) {
            startBackgroundWakeListening()
        }
    }

    private val autoRelistenRunnable = Runnable {
        autoRelistenPending = false
        if (isRunning && isPillExpanded && autoVoiceMode && !userPausedMic && !isListening && !isSpeaking && !VoiceEchoGuard.isSpeakingNow) {
            startListening(wakeMode = false)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        settingsRepo = SettingsRepository(applicationContext)
        connectorManager = PhoneConnectorManager(applicationContext)
        localEngine = LocalAssistantEngine(connectorManager)
        tts = TextToSpeech(this, this)
        // Ensure only one Goldy mic/TTS owner at any instant
        GoldyVoiceController.onBeforeAppVoice = {
            mainHandler.post {
                cancelAutoRelisten()
                pauseWakeListenerOnly()
                isSpeaking = false
                runCatching { tts?.stop() }
            }
        }

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fgsType = if (hasMicPermission(this)) {
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            try {
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } catch (_: SecurityException) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (canDrawOverlay(this) || hasMicPermission(this)) {
            // Start in background wake word mode (no 24/7 bubble clutter on screen, like Siri/Gemini)
            mainHandler.postDelayed({
                if (shouldRunBackgroundWake() && !isAppInForeground) {
                    startBackgroundWakeListening()
                }
            }, 500L)
        } else {
            stopSelf()
        }

        // Observe MediaProjection state so floating orb automatically shrinks during Screen Share
        serviceScope.launch {
            var lastActive = GoldyMediaProjectionService.state.value.isActive
            GoldyMediaProjectionService.state.collect { snap ->
                if (snap.isActive != lastActive) {
                    lastActive = snap.isActive
                    mainHandler.post {
                        isScreenShareActive = snap.isActive
                        if (snap.isActive && isPillExpanded) {
                            hideVoicePill()
                        }
                        syncOrbVisualState()
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                settingsRepo.update { it.copy(floatingOverlayEnabled = false) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_WAKE -> {
                pauseWakeListenerOnly()
                return START_STICKY
            }
            ACTION_REFRESH_WAKE -> {
                if (shouldRunBackgroundWake() && !isAppInForeground) {
                    startBackgroundWakeListening()
                } else {
                    pauseWakeListenerOnly()
                }
                updateWakeButtonUi()
                return START_STICKY
            }
        }
        return START_STICKY
    }

    private fun shouldRunBackgroundWake(): Boolean =
        settingsRepo.settings.value.wakeWordEnabled &&
            hasMicPermission(this) &&
            SpeechRecognizer.isRecognitionAvailable(this)

    private fun pauseWakeListenerOnly() {
        mainHandler.removeCallbacks(wakeRestartRunnable)
        wakeRestartPending = false
        isWakeModeActive = false
        if (isListening) {
            isListening = false
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
            micButtonView?.text = "Speak"
        }
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        if (!shouldRunBackgroundWake() || isAppInForeground || wakeRestartPending) return
        wakeRestartPending = true
        mainHandler.postDelayed(wakeRestartRunnable, delayMs)
    }

    private fun playWakeChime() {
        runCatching {
            val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 45)
            tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 120)
            mainHandler.postDelayed({ runCatching { tg.release() } }, 220L)
        }
    }

    private fun updateWakeButtonUi() {
        val wakeOn = settingsRepo.settings.value.wakeWordEnabled
        wakeButtonView?.let { btn ->
            btn.text = if (wakeOn) "Wake ON" else "Wake"
            btn.setTextColor(if (wakeOn) Color.BLACK else Color.WHITE)
            btn.background = makeButtonDrawable(filled = wakeOn)
        }
    }

    private fun scheduleAutoRelisten(delayMs: Long) {
        if (!isRunning || !isPillExpanded || !autoVoiceMode || userPausedMic) return
        if (autoRelistenPending) mainHandler.removeCallbacks(autoRelistenRunnable)
        autoRelistenPending = true
        mainHandler.postDelayed(autoRelistenRunnable, delayMs)
    }

    private fun cancelAutoRelisten() {
        mainHandler.removeCallbacks(autoRelistenRunnable)
        autoRelistenPending = false
    }

    private fun updateAutoVoiceButtonUi() {
        autoVoiceButtonView?.let { btn ->
            btn.text = if (autoVoiceMode) "Auto ON" else "Auto"
            btn.setTextColor(if (autoVoiceMode) Color.BLACK else Color.WHITE)
            btn.background = makeButtonDrawable(filled = autoVoiceMode)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsLocale()
            tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                    VoiceEchoGuard.markSpeakingStarted(replyTextView?.text?.toString().orEmpty())
                    mainHandler.post {
                        statusTextView?.text = "Speaking… (auto-mic after)"
                        syncOrbVisualState()
                    }
                }

                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                    VoiceEchoGuard.markSpeakingEnded()
                    mainHandler.post {
                        stopSubtitleTicker()
                        syncOrbVisualState()
                        scheduleHideSubtitle(1800L)
                        if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                            statusTextView?.text = "Listening again…"
                            scheduleAutoRelisten(1250L)
                        } else if (!isAppInForeground) {
                            scheduleWakeRestart(1250L)
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                    VoiceEchoGuard.markSpeakingEnded()
                    mainHandler.post {
                        if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                            scheduleAutoRelisten(1100L)
                        } else if (!isAppInForeground) {
                            scheduleWakeRestart(1200L)
                        }
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    isSpeaking = false
                    VoiceEchoGuard.markSpeakingEnded()
                    mainHandler.post {
                        if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                            scheduleAutoRelisten(1100L)
                        } else if (!isAppInForeground) {
                            scheduleWakeRestart(1200L)
                        }
                    }
                }
            })
        }
    }

    private fun applyTtsLocale() {
        val cfg = settingsRepo.settings.value
        val engine = tts ?: return
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            AudioAttributes.USAGE_ASSISTANT
                        } else {
                            AudioAttributes.USAGE_MEDIA
                        }
                    )
                    .build()
            )
        }
        val exactVoice = if (!cfg.preferredSystemVoice.equals("Auto", ignoreCase = true)) {
            runCatching { engine.voices?.firstOrNull { it.name == cfg.preferredSystemVoice } }.getOrNull()
        } else null

        if (exactVoice != null) {
            runCatching {
                engine.setLanguage(exactVoice.locale)
                engine.voice = exactVoice
            }
        } else {
            val locale = Locale.forLanguageTag(cfg.language.ttsLocaleTag)
            val res = engine.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fb = engine.setLanguage(Locale.forLanguageTag("en-IN"))
                if (fb == TextToSpeech.LANG_MISSING_DATA || fb == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
            }
            // Prefer locally installed voice so overlay replies speak immediately offline
            runCatching {
                val offlineVoice = engine.voices
                    ?.filter { !it.isNetworkConnectionRequired && it.locale.language.equals(locale.language, true) }
                    ?.maxByOrNull { v ->
                        val n = v.name.lowercase()
                        v.quality +
                            (if (n.contains("natural") || n.contains("neural") || n.contains("wavenet")) 300 else 0) +
                            (if (n.contains("female") || n.contains("-x-enc") || n.contains("-x-ena") || n.contains("-x-hia")) 180 else 0)
                    }
                if (offlineVoice != null) engine.voice = offlineVoice
            }
        }
        engine.setSpeechRate(cfg.speechRate)
        engine.setPitch(cfg.speechPitch)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun makeLiquidOrbDrawable(active: Boolean): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        if (active) {
            intArrayOf(
                Color.parseColor("#E638BDF8"), // luminous cyan glass
                Color.parseColor("#E66366F1"), // soft indigo core
                Color.parseColor("#E6EC4899")  // iridescent glow
            )
        } else {
            intArrayOf(
                Color.parseColor("#CC1E293B"), // frosted obsidian glass
                Color.parseColor("#DD0A0A10"), // deep liquid core
                Color.parseColor("#CC1F2937")  // specular rim base
            )
        }
    ).apply {
        shape = GradientDrawable.OVAL
        setStroke(
            dp(if (active) 2 else 1),
            Color.parseColor(if (active) "#FFFFFFFF" else "#99E2E8F0")
        )
    }

    private fun makeLiquidGlassCardDrawable(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            Color.parseColor("#DE1A1C26"), // frosted top sheen
            Color.parseColor("#E80B0C12"), // liquid dark glass body
            Color.parseColor("#F008090E")  // grounded obsidian base
        )
    ).apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(28).toFloat()
        setStroke(dp(1), Color.parseColor("#73FFFFFF"))
    }

    private fun currentDesiredOrbSizeDp(): Int = when {
        isPillExpanded || (isListening && !isWakeModeActive) || isSpeaking -> 74
        isScreenShareActive -> 44
        else -> 58
    }

    private fun syncOrbVisualState() {
        val orb = bubbleView ?: return
        orb.isScreenSharing = isScreenShareActive
        orb.orbMode = when {
            isSpeaking -> GeminiFloatingOrbView.OrbMode.SPEAKING
            isListening && !isWakeModeActive -> GeminiFloatingOrbView.OrbMode.LISTENING
            isPillExpanded -> GeminiFloatingOrbView.OrbMode.THINKING
            else -> GeminiFloatingOrbView.OrbMode.IDLE
        }

        val params = bubbleParams ?: return
        val desiredPx = dp(currentDesiredOrbSizeDp())
        if (params.width != desiredPx || params.height != desiredPx) {
            val metrics = resources.displayMetrics
            val margin = dp(12)
            val oldW = params.width
            params.width = desiredPx
            params.height = desiredPx
            // Keep right-aligned orbs pinned smoothly to the right edge when shrinking/growing
            if (params.x + oldW / 2 >= metrics.widthPixels / 2) {
                params.x = (metrics.widthPixels - desiredPx - margin).coerceAtLeast(margin)
            }
            val minY = dp(86)
            val maxY = (metrics.heightPixels - desiredPx - dp(96)).coerceAtLeast(minY)
            params.y = params.y.coerceIn(minY, maxY)
            runCatching { windowManager.updateViewLayout(orb, params) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        if (bubbleView != null) return
        val metrics = resources.displayMetrics
        val bubbleSize = dp(currentDesiredOrbSizeDp())
        val margin = dp(12)

        val orbView = GeminiFloatingOrbView(this).apply {
            isScreenSharing = isScreenShareActive
            orbMode = GeminiFloatingOrbView.OrbMode.IDLE
        }

        val params = WindowManager.LayoutParams(
            bubbleSize,
            bubbleSize,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Default safely near bottom-right like Gemini orb, clamped inside safe margins
            x = metrics.widthPixels - bubbleSize - margin
            y = (metrics.heightPixels - bubbleSize - dp(120)).coerceAtLeast(dp(156))
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        orbView.setOnTouchListener { _, event ->
            val currentSize = params.width
            val maxW = resources.displayMetrics.widthPixels - currentSize - margin
            val minY = dp(86)
            val maxY = resources.displayMetrics.heightPixels - currentSize - dp(96)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) moved = true
                    params.x = (startX + dx).coerceIn(margin, maxW.coerceAtLeast(margin))
                    params.y = (startY + dy).coerceIn(minY, maxY.coerceAtLeast(minY))
                    try {
                        windowManager.updateViewLayout(orbView, params)
                    } catch (_: Throwable) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleVoicePill()
                    } else {
                        val center = params.x + currentSize / 2
                        params.x = if (center < resources.displayMetrics.widthPixels / 2) margin else maxW
                        try {
                            windowManager.updateViewLayout(orbView, params)
                        } catch (_: Throwable) {}
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = orbView
        bubbleParams = params
        try {
            windowManager.addView(orbView, params)
        } catch (_: Throwable) {
            bubbleView = null
            stopSelf()
        }
    }

    private fun updateBubbleGlow(@Suppress("UNUSED_PARAMETER") active: Boolean) {
        syncOrbVisualState()
    }

    private fun toggleVoicePill() {
        if (isPillExpanded) hideVoicePill() else showVoicePill()
    }

    private fun showVoicePill() {
        if (pillView != null) {
            isPillExpanded = true
            return
        }
        val cfg = settingsRepo.settings.value
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeLiquidGlassCardDrawable()
            elevation = dp(18).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        // Top glass handle bar
        val handle = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99).toFloat()
                setColor(Color.parseColor("#55FFFFFF"))
            }
        }
        root.addView(
            handle,
            LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(10)
            }
        )

        // Header row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleView = TextView(this).apply {
            text = "Goldy Live"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val screenBadge = if (GoldyScreenService.instance != null) "Screen Access ON" else "Screen Access OFF"
        val statusView = TextView(this).apply {
            text = "Liquid Glass • ${cfg.language.shortLabel} • $screenBadge"
            setTextColor(Color.parseColor("#FFCBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        statusTextView = statusView
        titleCol.addView(titleView)
        titleCol.addView(statusView)

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener { hideVoicePill() }
        }
        header.addView(titleCol)
        header.addView(closeBtn)
        root.addView(header)

        // Full scrollable reply text (never truncated mid-word!)
        val replyView = TextView(this).apply {
            text = when (cfg.language) {
                AssistantLanguage.HINDI -> "नमस्ते ${cfg.userName} सर! Screen दबाकर स्क्रीन शेयर करें या Speak दबाएँ — मैं आपकी सेवा में हूँ।"
                AssistantLanguage.HINGLISH -> "Ji ${cfg.userName} Sir! Screen tap karke screen share/read karein ya Speak dabayein — auto-type, coding, 3D Studio sab ready hai Sir."
                AssistantLanguage.ENGLISH -> "At your service, ${cfg.userName} Sir! Tap Screen to share/read, or Speak for auto-type, coding & 3D Studio."
            }
            setTextColor(Color.parseColor("#FFF8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setLineSpacing(dp(3).toFloat(), 1f)
            maxLines = 7
            isVerticalScrollBarEnabled = true
            movementMethod = ScrollingMovementMethod.getInstance()
            setPadding(0, dp(10), 0, dp(12))
        }
        replyTextView = replyView
        root.addView(replyView)

        // Liquid Glass capsule action bar: Screen Share • Open Chat • Hide • Speak
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val screenBtn = makePillButton("Screen", filled = isScreenShareActive) {
            toggleScreenShare()
        }
        screenShareButtonView = screenBtn

        val wakeBtn = makePillButton(
            label = if (cfg.wakeWordEnabled) "Wake ON" else "Wake",
            filled = cfg.wakeWordEnabled
        ) {
            val next = !settingsRepo.settings.value.wakeWordEnabled
            settingsRepo.update { it.copy(wakeWordEnabled = next) }
            updateWakeButtonUi()
            if (next) {
                if (!hasMicPermission(this)) {
                    statusTextView?.text = "Mic permission needed in Goldy app"
                    replyTextView?.text = "Pehle Goldy app open karke Mic permission Allow karein, phir Wake ON karein."
                } else {
                    statusTextView?.text = "Hands-free ON • Say \"${cfg.wakeWord}\""
                    if (!isAppInForeground) startBackgroundWakeListening()
                }
            } else {
                pauseWakeListenerOnly()
                statusTextView?.text = "Hands-free Wake OFF"
            }
        }
        wakeButtonView = wakeBtn

        val autoBtn = makePillButton(
            label = if (autoVoiceMode) "Auto ON" else "Auto",
            filled = autoVoiceMode
        ) {
            autoVoiceMode = !autoVoiceMode
            userPausedMic = !autoVoiceMode
            updateAutoVoiceButtonUi()
            if (autoVoiceMode) {
                statusTextView?.text = "Auto-Voice ON • Waiting…"
                if (!isListening && !isSpeaking) startListening(wakeMode = false)
            } else {
                cancelAutoRelisten()
                stopListening()
                statusTextView?.text = "Manual Mic mode"
            }
        }
        autoVoiceButtonView = autoBtn

        val ccBtn = makePillButton(
            label = if (cfg.subtitlesEnabled) "CC ON" else "CC",
            filled = cfg.subtitlesEnabled
        ) {
            val next = !settingsRepo.settings.value.subtitlesEnabled
            settingsRepo.update { it.copy(subtitlesEnabled = next) }
            updateSubtitleToggleUi()
            if (!next) {
                hideLiveSubtitle()
            } else {
                showLiveSubtitle(replyTextView?.text?.toString()?.take(180).orEmpty())
            }
        }
        subtitleToggleView = ccBtn

        val openBtn = makePillButton("Chat", filled = false) {
            hideVoicePill()
            val launch = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(launch)
        }
        val hideBtn = makePillButton("Hide", filled = false) {
            settingsRepo.update { it.copy(floatingOverlayEnabled = false) }
            stopSelf()
        }
        val micBtn = makePillButton("Speak", filled = true) {
            if (isListening && !isWakeModeActive) {
                userPausedMic = true
                cancelAutoRelisten()
                stopListening()
                statusTextView?.text = "Mic paused — tap Speak anytime"
            } else {
                userPausedMic = false
                tts?.stop()
                isSpeaking = false
                startListening(wakeMode = false)
            }
        }
        micButtonView = micBtn

        val scrollActions = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val scrollInner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scrollInner.addView(screenBtn)
        scrollInner.addView(spacer(dp(4)))
        scrollInner.addView(ccBtn)
        scrollInner.addView(spacer(dp(4)))
        scrollInner.addView(autoBtn)
        scrollInner.addView(spacer(dp(4)))
        scrollInner.addView(wakeBtn)
        scrollInner.addView(spacer(dp(4)))
        scrollInner.addView(openBtn)
        scrollInner.addView(spacer(dp(4)))
        scrollInner.addView(hideBtn)
        scrollActions.addView(scrollInner)

        actions.addView(scrollActions)
        actions.addView(spacer(dp(6)))
        actions.addView(micBtn)
        root.addView(actions)

        val width = (resources.displayMetrics.widthPixels - dp(24)).coerceAtMost(dp(460))
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(76)
        }

        pillView = root
        pillParams = params
        isPillExpanded = true
        syncOrbVisualState()
        try {
            windowManager.addView(root, params)
        } catch (_: Throwable) {
            pillView = null
            isPillExpanded = false
            syncOrbVisualState()
        }
    }

    private fun updateSubtitleToggleUi() {
        val ccOn = settingsRepo.settings.value.subtitlesEnabled
        subtitleToggleView?.let { btn ->
            btn.text = if (ccOn) "CC ON" else "CC"
            btn.setTextColor(if (ccOn) Color.BLACK else Color.WHITE)
            btn.background = makeButtonDrawable(filled = ccOn)
        }
    }

    private fun showLiveSubtitle(text: String) {
        if (!settingsRepo.settings.value.subtitlesEnabled) {
            hideLiveSubtitle()
            return
        }
        val clean = text.trim()
        if (clean.isBlank()) return
        subtitleHideRunnable?.let { mainHandler.removeCallbacks(it) }

        val existing = subtitleView
        if (existing != null) {
            existing.text = clean
            return
        }

        val tv = TextView(this).apply {
            this.text = clean
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setLineSpacing(dp(3).toFloat(), 1f)
            maxLines = 3
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#E00C0F17"))
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            elevation = dp(16).toFloat()
        }
        val width = (resources.displayMetrics.widthPixels - dp(28)).coerceAtMost(dp(440))
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = if (isPillExpanded) dp(305) else dp(84)
        }
        subtitleView = tv
        subtitleParams = params
        runCatching { windowManager.addView(tv, params) }.onFailure {
            subtitleView = null
            subtitleParams = null
        }
    }

    private fun scheduleHideSubtitle(delayMs: Long) {
        subtitleHideRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { hideLiveSubtitle() }
        subtitleHideRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun hideLiveSubtitle() {
        subtitleHideRunnable?.let { mainHandler.removeCallbacks(it) }
        subtitleHideRunnable = null
        subtitleView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        subtitleView = null
        subtitleParams = null
    }

    private fun stopSubtitleTicker() {
        subtitleTickerRunnable?.let { mainHandler.removeCallbacks(it) }
        subtitleTickerRunnable = null
    }

    private fun startOverlaySubtitleTicker(fullText: String) {
        stopSubtitleTicker()
        if (!settingsRepo.settings.value.subtitlesEnabled) return
        val words = fullText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return
        if (words.size <= 14) {
            showLiveSubtitle(fullText)
            return
        }
        val chunkSize = 11
        var index = 0
        val ticker = object : Runnable {
            override fun run() {
                if (!isRunning || (!isSpeaking && index > 0)) return
                val end = (index + chunkSize).coerceAtMost(words.size)
                val slice = words.subList(index, end).joinToString(" ")
                showLiveSubtitle(slice)
                index += chunkSize
                if (index < words.size) {
                    mainHandler.postDelayed(this, 2400L)
                }
            }
        }
        subtitleTickerRunnable = ticker
        mainHandler.post(ticker)
    }

    private fun toggleScreenShare() {
        if (GoldyMediaProjectionService.state.value.isActive) {
            GoldyMediaProjectionService.stop(this)
            isScreenShareActive = false
            screenShareButtonView?.let { btn ->
                btn.text = "Screen"
                btn.setTextColor(Color.WHITE)
                btn.background = makeButtonDrawable(filled = false)
            }
            statusTextView?.text = "Screen Share Stopped"
            updateBubbleGlow(active = false)
            return
        }

        // Launch Android's native "Share entire screen / Share a single app" consent dialog + red status timer!
        val launchShare = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("request_screen_share", true)
        }
        startActivity(launchShare)

        val svc = GoldyScreenService.instance
        if (svc != null) {
            isScreenShareActive = true
            screenShareButtonView?.let { btn ->
                btn.text = "Sharing"
                btn.setTextColor(Color.BLACK)
                btn.background = makeButtonDrawable(filled = true)
            }
            val screenText = svc.readVisibleScreenText(maxChars = 900)
            statusTextView?.text = "Opening Share Screen popup…"
            if (screenText.isNotBlank()) {
                replyTextView?.text = "Screen share popup khol diya hai (Share entire screen / single app chunein).\n\nScreen preview:\n$screenText"
            }
            updateBubbleGlow(active = true)
        } else {
            statusTextView?.text = "Select 'Share screen' in popup"
            replyTextView?.text = "System 'Share your screen with Goldy' dialog khul raha hai — Share entire screen ya single app choose karein!"
        }
    }

    private fun makeButtonDrawable(filled: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(999).toFloat()
        setColor(if (filled) Color.WHITE else Color.parseColor("#33FFFFFF"))
        if (!filled) setStroke(dp(1), Color.parseColor("#55FFFFFF"))
    }

    private fun makePillButton(label: String, filled: Boolean, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(if (filled) Color.BLACK else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = makeButtonDrawable(filled)
            setOnClickListener { onClick() }
        }

    private fun spacer(widthPx: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(widthPx, 1)
    }

    private fun hideVoicePill() {
        cancelAutoRelisten()
        stopSubtitleTicker()
        hideLiveSubtitle()
        userPausedMic = false
        if (!isWakeModeActive) stopListening()
        pillView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Throwable) {}
        }
        pillView = null
        pillParams = null
        statusTextView = null
        replyTextView = null
        micButtonView = null
        wakeButtonView = null
        autoVoiceButtonView = null
        subtitleToggleView = null
        screenShareButtonView = null
        isPillExpanded = false
        syncOrbVisualState()
        if (shouldRunBackgroundWake() && !isAppInForeground && !isListening) {
            scheduleWakeRestart(600L)
        }
    }

    private fun startBackgroundWakeListening() {
        if (!shouldRunBackgroundWake() || isAppInForeground) return
        startListening(wakeMode = true)
    }

    private fun startListening(wakeMode: Boolean = false) {
        if (isSpeaking || VoiceEchoGuard.isSpeakingNow) return
        if (wakeMode && isAppInForeground) return
        // Release main app's recognizer/TTS before opening the overlay mic
        if (!wakeMode) {
            GoldyVoiceController.releaseActiveVoiceHardware()
        }
        if (!hasMicPermission(this)) {
            if (!wakeMode) {
                statusTextView?.text = "Mic permission needed"
                replyTextView?.text = "Pehle Goldy app open karke Microphone permission Allow karo, phir yahan Speak dabao."
            }
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            if (!wakeMode) statusTextView?.text = "Speech recognizer unavailable"
            return
        }
        if (!wakeMode) tts?.stop()
        mainHandler.removeCallbacks(wakeRestartRunnable)
        wakeRestartPending = false
        val cfg = settingsRepo.settings.value
        val sessionWakeMode = wakeMode
        isWakeModeActive = sessionWakeMode
        try {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        mainHandler.post {
                            syncOrbVisualState()
                            if (!sessionWakeMode) {
                                statusTextView?.text = "Listening to ${cfg.userName} Sir…"
                                micButtonView?.text = "Stop"
                            }
                        }
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        bubbleView?.setVoiceRms(rmsdB)
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        if (!sessionWakeMode) statusTextView?.text = "Thinking…"
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        if (sessionWakeMode) {
                            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || error == SpeechRecognizer.ERROR_AUDIO) {
                                isWakeModeActive = false
                                return
                            }
                            wakeConsecutiveErrors = (wakeConsecutiveErrors + 1).coerceAtMost(8)
                            val delayMs = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> 1400L
                                else -> (1000L * wakeConsecutiveErrors).coerceAtMost(4500L)
                            }
                            scheduleWakeRestart(delayMs)
                        } else {
                            val fatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                                error == SpeechRecognizer.ERROR_AUDIO
                            if (!fatal && isPillExpanded && autoVoiceMode && !userPausedMic && !isSpeaking) {
                                activeConsecutiveErrors = (activeConsecutiveErrors + 1).coerceAtMost(6)
                                val waitMsg = when (error) {
                                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                        "Auto-Voice waiting… bolo ${cfg.userName}"
                                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT ->
                                        "Resetting mic… waiting"
                                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                        "Network blip — retrying mic…"
                                    else -> "Still listening… ($error)"
                                }
                                statusTextView?.text = waitMsg
                                micButtonView?.text = "Stop"
                                updateBubbleGlow(active = true)
                                val delayMs = when (error) {
                                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 420L
                                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> 1150L
                                    else -> (950L * activeConsecutiveErrors).coerceAtMost(3500L)
                                }
                                scheduleAutoRelisten(delayMs)
                            } else {
                                micButtonView?.text = "Speak"
                                statusTextView?.text = when (error) {
                                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic permission needed"
                                    SpeechRecognizer.ERROR_AUDIO -> "Mic busy — close other audio apps"
                                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Check internet or offline voice pack"
                                    else -> "Tap Speak to try again ($error)"
                                }
                                updateBubbleGlow(active = isScreenShareActive)
                                scheduleWakeRestart(1200L)
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        wakeConsecutiveErrors = 0
                        activeConsecutiveErrors = 0
                        val matches = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        val spoken = if (sessionWakeMode && matches.size > 1) {
                            matches.firstOrNull { cand ->
                                val lc = cand.lowercase()
                                lc.contains("gold") || lc.contains("गोल्ड") ||
                                    lc.contains("jarvis") || lc.contains("friday") ||
                                    lc.contains("ultron") || lc.contains("vision")
                            } ?: matches.firstOrNull().orEmpty()
                        } else {
                            matches.firstOrNull().orEmpty()
                        }
                        // Anti-echo shield: ignore Goldy's own voice picked up by the mic
                        if (spoken.isNotBlank() && VoiceEchoGuard.isSelfEcho(spoken)) {
                            if (sessionWakeMode) {
                                scheduleWakeRestart(550L)
                            } else if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                                scheduleAutoRelisten(550L)
                            }
                            return
                        }
                        if (sessionWakeMode) {
                            val (hasWake, remainder) = localEngine.stripWakeWord(spoken, cfg.wakeWord)
                            if (!hasWake) {
                                scheduleWakeRestart(350L)
                                return
                            }
                            playWakeChime()
                            userPausedMic = false
                            showVoicePill()
                            if (remainder.isBlank()) {
                                val targetAgent = localEngine.detectWakeTargetAgent(spoken)
                                val greet = if (targetAgent != null && targetAgent != SquadAgentId.GOLDY) {
                                    "Ji ${cfg.userName} Sir! ${targetAgent.displayName} online hai, hukum karein."
                                } else {
                                    localEngine.wakeReply(cfg.userName, cfg.language, cfg.voiceTone)
                                }
                                showAndSpeak(greet, "Wake • ${targetAgent?.displayName ?: "Goldy"}")
                            } else {
                                handleOverlayCommand(spoken)
                            }
                        } else {
                            if (spoken.isNotBlank()) {
                                handleOverlayCommand(spoken)
                            } else if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                                statusTextView?.text = "Auto-Voice waiting… boliye ${cfg.userName} Sir"
                                scheduleAutoRelisten(420L)
                            } else {
                                micButtonView?.text = "Speak"
                                statusTextView?.text = "Didn't catch that — try again"
                            }
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                        if (!partial.isNullOrBlank()) {
                            if (sessionWakeMode) {
                                val (hasWakePartial, _) = localEngine.stripWakeWord(partial, cfg.wakeWord)
                                if (hasWakePartial && !isPillExpanded) {
                                    // Instant Gemini-style pop-up as soon as "Hey Goldy" is heard!
                                    bubbleView?.orbMode = GeminiFloatingOrbView.OrbMode.LISTENING
                                    showVoicePill()
                                    showLiveSubtitle("“$partial”")
                                }
                            } else {
                                replyTextView?.text = "“$partial”"
                                showLiveSubtitle("“$partial”")
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, cfg.language.speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, if (sessionWakeMode) 3 else 1)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, sessionWakeMode && wakeConsecutiveErrors >= 2)
                // Generous wait/pause times so user isn't cut off mid-sentence
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    if (sessionWakeMode) 1200L else 2800L
                )
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    if (sessionWakeMode) 900L else 2200L
                )
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                    if (sessionWakeMode) 4000L else 7000L
                )
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Throwable) {
            isListening = false
            if (sessionWakeMode) {
                scheduleWakeRestart(2000L)
            } else if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                scheduleAutoRelisten(1200L)
            } else {
                micButtonView?.text = "Speak"
                statusTextView?.text = "Allow Mic permission in Goldy app"
            }
        }
    }

    private fun stopListening() {
        mainHandler.removeCallbacks(wakeRestartRunnable)
        wakeRestartPending = false
        isWakeModeActive = false
        isListening = false
        micButtonView?.text = "Speak"
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Throwable) {}
        speechRecognizer = null
    }

    private fun tryLaunchPackage(vararg packages: String): Boolean {
        for (pkg in packages) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                return true
            }
        }
        return false
    }

    private fun handleOverlayCommand(command: String) {
        val cfg = settingsRepo.settings.value
        val (_, cleaned) = localEngine.stripWakeWord(command, cfg.wakeWord)
        val effective = cleaned.ifBlank { command }
        val lower = effective.lowercase()
        val svc = GoldyScreenService.instance

        // 1. Live auto-typing into ANY focused app field via Accessibility
        val typePrefix = Regex("^(?:type|likho|write|ye type karo|type karo)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(effective)
        if (typePrefix != null) {
            val textToType = typePrefix.groupValues[1].trim()
            val reply = if (svc == null) {
                "Auto-type ke liye Settings → Enable Screen Access (Accessibility) ON karein!"
            } else if (svc.typeIntoFocusedField(textToType)) {
                "Typed: \"$textToType\""
            } else {
                "Pehle kisi text box pe tap karo (jahan cursor blink ho), phir bolo 'type $textToType'."
            }
            showAndSpeak(reply, "Goldy • Auto-Type")
            return
        }

        // 2. Live screen tap / scroll / navigation commands
        val tapMatch = Regex("^(?:tap|click|press|dabao)\\s+(.+)$", RegexOption.IGNORE_CASE).find(effective)
        if (tapMatch != null) {
            val target = tapMatch.groupValues[1].trim()
            val reply = if (svc == null) {
                "Screen tap ke liye Accessibility ON karo!"
            } else if (svc.tapElementByLabelOrId(target)) {
                "Tapped \"$target\"!"
            } else {
                "Screen pe \"$target\" button nahi mila."
            }
            showAndSpeak(reply, "Goldy • Screen Control")
            return
        }
        if (lower.contains("scroll down") || lower.contains("neeche scroll")) {
            val ok = svc?.performScroll(scrollDown = true, times = 3) == true
            showAndSpeak(if (ok) "Scrolled down." else "Enable Screen Access first.", "Goldy • Screen Control")
            return
        }
        if (lower.contains("scroll up") || lower.contains("upar scroll")) {
            val ok = svc?.performScroll(scrollDown = false, times = 3) == true
            showAndSpeak(if (ok) "Scrolled up." else "Enable Screen Access first.", "Goldy • Screen Control")
            return
        }
        if (lower.contains("read screen") || lower.contains("screen pe kya") || lower.contains("share screen")) {
            toggleScreenShare()
            return
        }

        // 3. CapCut / Instagram / Blender quick launching with honest platform feedback
        if (lower.contains("capcut") || lower.contains("video edit")) {
            val opened = tryLaunchPackage("com.lemon.lvoverseas")
            val msg = if (opened) {
                "CapCut khol diya! Android apps ko directly timeline edit karne ka API nahi deta, par main screen tap/scroll aur text typing mein help kar sakti hoon."
            } else {
                "CapCut install nahi mila. Install hone par main seedha launch kar doongi!"
            }
            showAndSpeak(msg, "Goldy • App Control")
            return
        }
        if (lower.contains("blender") || lower.contains("3d model")) {
            val openChat = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("open_3d_prompt", effective)
            }
            startActivity(openChat)
            showAndSpeak(
                "Android pe Blender native editor API available nahi hai, isliye main Goldy 3D Studio khol rahi hoon — wahan live 3D model bana ke .OBJ Blender ke liye export karo!",
                "Goldy • 3D Studio"
            )
            return
        }
        if (lower.contains("instagram") || lower.contains("insta")) {
            val opened = tryLaunchPackage("com.instagram.android", "com.instagram.lite")
            val msg = if (opened) {
                "Instagram khol diya! Agar DM ya comment likhna hai to box pe tap karke bolo 'type ...'."
            } else {
                "Instagram app phone mein nahi mila."
            }
            showAndSpeak(msg, "Goldy • Instagram")
            return
        }

        // 4. Single-Voice Coordinator: Goldy handles & delegates unless Sir explicitly called another specialist
        val explicitTarget = AiSquadManager.detectExplicitDirectSwitch(command) ?: localEngine.detectWakeTargetAgent(command)
        val wakeTarget = explicitTarget ?: SquadAgentId.GOLDY
        val searchSpecialist = AiSquadManager.routeTask(effective, wakeTarget)
        if (InternetExplorerService.shouldSearchWeb(effective, searchSpecialist)) {
            statusTextView?.text = "${wakeTarget.displayName} • Searching live web…"
            replyTextView?.text = "Real-time web search chal raha hai for \"${effective.take(60)}\"…"
            serviceScope.launch {
                val bundle = InternetExplorerService.searchLiveWebForAgent(
                    rawQuery = effective,
                    agent = searchSpecialist,
                    preferHindi = cfg.language == AssistantLanguage.HINDI,
                    maxResults = 3
                )
                mainHandler.post {
                    if (!bundle.isEmpty) {
                        val readable = bundle.toReadableReply(cfg.userName, maxItems = 3)
                            .replace("**", "")
                        showAndSpeak(readable, "${wakeTarget.displayName} • ${bundle.badgeLabel}")
                    } else {
                        val outcome = localEngine.tryExecuteLocalCommand(
                            rawQuery = effective,
                            userName = cfg.userName,
                            language = cfg.language,
                            enabledConnectors = emptyMap(),
                            enabledSkills = emptyList(),
                            voiceTone = cfg.voiceTone
                        )
                        val fallback = if (outcome.handled) outcome.reply else localEngine.fallbackReply(
                            userName = cfg.userName,
                            query = effective,
                            language = cfg.language,
                            isHybrid = false,
                            voiceTone = cfg.voiceTone
                        )
                        showAndSpeak(fallback, "${wakeTarget.displayName} • Offline Reply")
                    }
                }
            }
            return
        }

        // 5. Default offline Goldy smart + logical engine
        val outcome = localEngine.tryExecuteLocalCommand(
            rawQuery = effective,
            userName = cfg.userName,
            language = cfg.language,
            enabledConnectors = emptyMap(),
            enabledSkills = emptyList(),
            voiceTone = cfg.voiceTone
        )
        val reply = if (outcome.handled) {
            outcome.reply
        } else {
            localEngine.fallbackReply(
                userName = cfg.userName,
                query = effective,
                language = cfg.language,
                isHybrid = false,
                voiceTone = cfg.voiceTone
            )
        }
        val badgeNote = if (wakeTarget == SquadAgentId.GOLDY && searchSpecialist != SquadAgentId.GOLDY) {
            "Goldy → ${searchSpecialist.displayName}"
        } else {
            "${wakeTarget.displayName} • Smart AI"
        }
        showAndSpeak(reply, badgeNote)
    }

    private fun showAndSpeak(reply: String, badge: String) {
        statusTextView?.text = badge
        replyTextView?.text = reply
        replyTextView?.scrollTo(0, 0)
        val cfg = settingsRepo.settings.value
        val spokenShort = reply.replace(Regex("[*_`#]"), "").take(320)
        startOverlaySubtitleTicker(spokenShort)
        if (cfg.autoSpeakEnabled && ttsReady) {
            GoldyVoiceController.releaseActiveVoiceHardware()
            isSpeaking = true
            syncOrbVisualState()
            VoiceEchoGuard.markSpeakingStarted(spokenShort)
            cancelAutoRelisten()
            mainHandler.postDelayed({
                applyTtsLocale()
                val queued = tts?.speak(spokenShort, TextToSpeech.QUEUE_FLUSH, null, "goldy_overlay_tts")
                if (queued == TextToSpeech.ERROR) {
                    isSpeaking = false
                    VoiceEchoGuard.markSpeakingEnded()
                    syncOrbVisualState()
                    if (isPillExpanded && autoVoiceMode && !userPausedMic) scheduleAutoRelisten(700L)
                }
            }, 180L)
        } else {
            scheduleHideSubtitle(3800L)
            if (isPillExpanded && autoVoiceMode && !userPausedMic) {
                // Even when muted (text-only reply), keep auto-listening after a short pause
                scheduleAutoRelisten(1100L)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Goldy Floating Bubble",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the draggable Liquid Glass Goldy orb ready over your apps."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GoldyFloatingOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Goldy Liquid Bubble Active")
            .setContentText("Tap the floating orb anytime for voice, screen share & auto-type.")
            .setContentIntent(openIntent)
            .addAction(0, "Hide Orb", stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        serviceScope.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        hideVoicePill()
        bubbleView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Throwable) {}
        }
        bubbleView = null
        bubbleParams = null
        try {
            speechRecognizer?.destroy()
        } catch (_: Throwable) {}
        speechRecognizer = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {}
        GoldyVoiceController.onBeforeAppVoice = null
        tts = null
        super.onDestroy()
    }
}
