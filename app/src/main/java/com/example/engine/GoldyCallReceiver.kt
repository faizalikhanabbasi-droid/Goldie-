package com.example.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.SettingsRepository

/**
 * Optional opt-in BroadcastReceiver that automatically answers incoming calls when
 * the user enables "Auto-Answer Calls" in Goldy Settings, and immediately notifies
 * Faiz with a high-priority alert notification.
 */
class GoldyCallReceiver : BroadcastReceiver() {

    companion object {
        private const val CHANNEL_ID = "goldy_call_alerts"
        private const val NOTIFICATION_ID = 4402
        private const val ANSWER_DELAY_MS = 1800L
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return

        val settings = SettingsRepository(context.applicationContext).settings.value
        if (!settings.autoAnswerCalls) return

        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            ?.takeIf { it.isNotBlank() } ?: "Unknown Caller"

        val hasAnswerPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ANSWER_PHONE_CALLS
            ) == PackageManager.PERMISSION_GRANTED
        } else false

        if (!hasAnswerPerm) {
            postCallNotification(
                context,
                "Goldy: Incoming Call",
                "${settings.userName}, call aa rahi hai ($incomingNumber) — auto-answer ke liye Phone permission ON karo."
            )
            return
        }

        val pendingResult = goAsync()
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    tm?.acceptRingingCall()
                    postCallNotification(
                        context,
                        "Goldy Attended Call",
                        "${settings.userName}, maine $incomingNumber ki call attend kar li hai! Tap karke baat karo."
                    )
                }
            } catch (_: SecurityException) {
                postCallNotification(
                    context,
                    "Goldy: Could Not Auto-Answer",
                    "${settings.userName}, Android ne $incomingNumber ki call auto-answer block kar di — Phone permission check karo."
                )
            } catch (_: Throwable) {
                // Keep receiver safe on OEM ROM restrictions
            } finally {
                pendingResult.finish()
            }
        }, ANSWER_DELAY_MS)
    }

    private fun postCallNotification(context: Context, title: String, message: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Goldy Call Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts from Goldy when an incoming call is auto-attended."
            }
            nm.createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }
}
