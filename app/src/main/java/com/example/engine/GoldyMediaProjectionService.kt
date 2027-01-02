package com.example.engine

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaProjectionSnapshot(
    val isActive: Boolean = false,
    val durationSeconds: Int = 0,
    val framesCaptured: Int = 0,
    val latestBitmap: Bitmap? = null,
    val statusNote: String = "Idle"
) {
    val formattedDuration: String
        get() = "%02d:%02d".format(durationSeconds / 60, durationSeconds % 60)
}

/**
 * Foreground MediaProjection service providing real Android system screen-sharing
 * ("Share entire screen" or "Share a single app") with a persistent red status-bar timer
 * notification & floating top red timer capsule (`[📺] 00:03`).
 */
class GoldyMediaProjectionService : Service() {

    companion object {
        private const val TAG = "GoldyMediaProjection"
        private const val CHANNEL_ID = "goldy_live_screen_share"
        private const val NOTIFICATION_ID = 4402
        const val ACTION_START = "com.example.goldy.PROJECTION_START"
        const val ACTION_STOP = "com.example.goldy.PROJECTION_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private val _state = MutableStateFlow(MediaProjectionSnapshot())
        val state: StateFlow<MediaProjectionSnapshot> = _state.asStateFlow()

        fun startWithConsent(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, GoldyMediaProjectionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, GoldyMediaProjectionService::class.java))
            }
            _state.value = MediaProjectionSnapshot()
        }
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var startedAtMs: Long = 0L
    private var lastFrameCapturedMs: Long = 0L

    private var windowManager: WindowManager? = null
    private var topRedPillView: View? = null
    private var topRedTimerText: TextView? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post {
                teardownCapture()
                stopSelf()
            }
        }
    }

    private val timerTickRunnable = object : Runnable {
        override fun run() {
            val cur = _state.value
            if (!cur.isActive) return
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(0)
            _state.value = cur.copy(durationSeconds = elapsedSec)
            topRedTimerText?.text = _state.value.formattedDuration
            mainHandler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            teardownCapture()
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        startedAtMs = System.currentTimeMillis()
        val notification = buildRedLiveNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startCaptureSession(resultCode, data)
        return START_NOT_STICKY
    }

    private fun startCaptureSession(resultCode: Int, data: Intent) {
        teardownCapture()
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        val projection = runCatching { mgr?.getMediaProjection(resultCode, data) }.getOrNull()
        if (projection == null) {
            stopSelf()
            return
        }
        mediaProjection = projection
        projection.registerCallback(projectionCallback, mainHandler)

        val metrics = resources.displayMetrics
        val targetWidth = 720
        val scale = targetWidth.toFloat() / metrics.widthPixels.coerceAtLeast(1)
        val targetHeight = (metrics.heightPixels * scale).toInt().coerceAtLeast(320)
        val densityDpi = metrics.densityDpi.coerceAtLeast(160)

        val thread = HandlerThread("GoldyScreenCapture").apply { start() }
        captureThread = thread
        val bgHandler = Handler(thread.looper)
        captureHandler = bgHandler

        val reader = ImageReader.newInstance(targetWidth, targetHeight, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        reader.setOnImageAvailableListener({ ir ->
            val img = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastFrameCapturedMs >= 1600L) {
                    lastFrameCapturedMs = now
                    val plane = img.planes.firstOrNull() ?: return@setOnImageAvailableListener
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * targetWidth
                    val padded = Bitmap.createBitmap(
                        targetWidth + rowPadding / pixelStride,
                        targetHeight,
                        Bitmap.Config.ARGB_8888
                    )
                    padded.copyPixelsFromBuffer(buffer)
                    val cropped = if (rowPadding > 0) {
                        Bitmap.createBitmap(padded, 0, 0, targetWidth, targetHeight).also {
                            padded.recycle()
                        }
                    } else padded
                    val cur = _state.value
                    _state.value = cur.copy(
                        latestBitmap = cropped,
                        framesCaptured = cur.framesCaptured + 1,
                        statusNote = "Live MediaProjection stream active"
                    )
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Frame capture skipped", e)
            } finally {
                runCatching { img.close() }
            }
        }, bgHandler)

        virtualDisplay = projection.createVirtualDisplay(
            "GoldyLiveScreen",
            targetWidth,
            targetHeight,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            bgHandler
        )

        startedAtMs = System.currentTimeMillis()
        _state.value = MediaProjectionSnapshot(
            isActive = true,
            durationSeconds = 0,
            framesCaptured = 0,
            latestBitmap = null,
            statusNote = "Live MediaProjection stream active"
        )
        showTopStatusTimerPill()
        mainHandler.removeCallbacks(timerTickRunnable)
        mainHandler.post(timerTickRunnable)
    }

    private fun showTopStatusTimerPill() {
        if (topRedPillView != null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#E6161820"))
                setStroke(dp(1), Color.parseColor("#FFEF4444"))
            }
            elevation = dp(10).toFloat()
            setOnClickListener {
                teardownCapture()
                stopSelf()
            }
        }

        val redCastBadge = TextView(this).apply {
            text = "▣"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(2), dp(7), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#FFDC2626"))
            }
        }
        val timerView = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(8), 0, dp(4), 0)
        }
        topRedTimerText = timerView

        val stopTxt = TextView(this).apply {
            text = "■"
            setTextColor(Color.parseColor("#FFFCA5A5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(4), 0, dp(2), 0)
        }

        pill.addView(redCastBadge)
        pill.addView(timerView)
        pill.addView(stopTxt)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(6)
        }

        topRedPillView = pill
        runCatching { wm.addView(pill, params) }.onFailure {
            topRedPillView = null
            topRedTimerText = null
        }
    }

    private fun removeTopStatusTimerPill() {
        topRedPillView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        topRedPillView = null
        topRedTimerText = null
    }

    private fun teardownCapture() {
        mainHandler.removeCallbacks(timerTickRunnable)
        removeTopStatusTimerPill()
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }
        mediaProjection = null
        _state.value = MediaProjectionSnapshot()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Goldy Live Screen Share",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows active red timer while sharing your screen with Goldy & F.R.I.D.A.Y."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildRedLiveNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, GoldyMediaProjectionService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Sharing screen with Goldy Live")
            .setContentText("F.R.I.D.A.Y. can see your screen — tap Stop anytime")
            .setColor(Color.parseColor("#DC2626"))
            .setColorized(true)
            .setUsesChronometer(true)
            .setWhen(startedAtMs)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop Sharing", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    override fun onDestroy() {
        teardownCapture()
        super.onDestroy()
    }
}
