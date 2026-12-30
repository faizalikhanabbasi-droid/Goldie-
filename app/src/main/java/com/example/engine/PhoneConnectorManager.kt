package com.example.engine

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.example.data.ConnectorDescriptor
import com.example.data.ConnectorId
import com.example.data.LaunchableApp
import java.net.URLEncoder

private const val TAG = "PhoneConnectorManager"

data class ConnectorExecutionResult(
    val success: Boolean,
    val message: String,
    val actionLabel: String
)

class PhoneConnectorManager(private val context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var torchEnabled = false

    fun isTorchOn(): Boolean = torchEnabled

    private fun findFlashCameraId(): String? = runCatching {
        cameraManager?.cameraIdList?.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    fun hasFlashlight(): Boolean = findFlashCameraId() != null

    fun setFlashlight(on: Boolean): ConnectorExecutionResult {
        val camId = findFlashCameraId()
            ?: return ConnectorExecutionResult(false, "Flashlight is not available on this device.", "Flashlight")
        return try {
            cameraManager?.setTorchMode(camId, on)
            torchEnabled = on
            ConnectorExecutionResult(
                true,
                if (on) "Flashlight turned ON." else "Flashlight turned OFF.",
                if (on) "Torch ON" else "Torch OFF"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Torch toggle failed", e)
            ConnectorExecutionResult(false, "Could not toggle flashlight: ${e.localizedMessage}", "Flashlight")
        }
    }

    fun getBatterySummary(): String {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val charging = bm?.isCharging ?: false
        return if (pct in 0..100) {
            val status = if (charging) "charging" else "on battery"
            "Battery is at $pct% ($status)."
        } else {
            "Battery status is unavailable right now."
        }
    }

    fun getStorageSummary(): String = runCatching {
        val stat = StatFs(context.filesDir.absolutePath)
        val availGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
        "Storage: %.1f GB free of %.1f GB.".format(availGb, totalGb)
    }.getOrDefault("Storage info unavailable.")

    fun openDialer(phoneNumber: String? = null): ConnectorExecutionResult = launchIntent(
        intent = Intent(Intent.ACTION_DIAL).apply {
            data = if (!phoneNumber.isNullOrBlank()) Uri.parse("tel:$phoneNumber") else Uri.parse("tel:")
        },
        label = "Phone Dialer",
        successMsg = if (!phoneNumber.isNullOrBlank()) "Opening dialer for $phoneNumber." else "Opening phone dialer."
    )

    fun openSms(number: String? = null, body: String? = null): ConnectorExecutionResult = launchIntent(
        intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${number.orEmpty()}")
            if (!body.isNullOrBlank()) putExtra("sms_body", body)
        },
        label = "SMS Messages",
        successMsg = "Opening Messages app."
    )

    fun openWhatsApp(message: String? = null): ConnectorExecutionResult {
        val encoded = URLEncoder.encode(message.orEmpty(), "UTF-8")
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?text=$encoded"))
        return launchIntent(
            intent = waIntent,
            label = "WhatsApp",
            successMsg = "Opening WhatsApp."
        )
    }

    fun openEmail(subject: String = "", body: String = ""): ConnectorExecutionResult = launchIntent(
        intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
        },
        label = "Email",
        successMsg = "Opening email composer."
    )

    fun setAlarm(hour: Int, minute: Int, message: String = "Goldy Alarm"): ConnectorExecutionResult =
        launchIntent(
            intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            },
            label = "Alarm %02d:%02d".format(hour, minute),
            successMsg = "Alarm requested for %02d:%02d.".format(hour, minute)
        )

    fun setTimer(seconds: Int, message: String = "Goldy Timer"): ConnectorExecutionResult =
        launchIntent(
            intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            },
            label = "Timer",
            successMsg = "Timer set for $seconds seconds."
        )

    fun openCalendarEvent(title: String = "Reminder from Goldy"): ConnectorExecutionResult =
        launchIntent(
            intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
            },
            label = "Calendar",
            successMsg = "Opening Calendar to add '$title'."
        )

    fun openWifiSettings(): ConnectorExecutionResult {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_INTERNET_CONNECTIVITY
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        return launchIntent(Intent(action), "Wi-Fi Settings", "Opening Wi-Fi controls.")
    }

    fun openBluetoothSettings(): ConnectorExecutionResult =
        launchIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth", "Opening Bluetooth settings.")

    fun openSystemSettings(): ConnectorExecutionResult =
        launchIntent(Intent(Settings.ACTION_SETTINGS), "Settings", "Opening device Settings.")

    fun openCamera(): ConnectorExecutionResult =
        launchIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE), "Camera", "Opening Camera.")

    fun openMaps(query: String = ""): ConnectorExecutionResult {
        val uri = if (query.isNotBlank()) {
            Uri.parse("geo:0,0?q=${URLEncoder.encode(query, "UTF-8")}")
        } else {
            Uri.parse("geo:0,0?q=nearby")
        }
        return launchIntent(Intent(Intent.ACTION_VIEW, uri), "Maps", "Opening Maps${if (query.isNotBlank()) " for $query" else ""}.")
    }

    fun openYouTube(query: String = ""): ConnectorExecutionResult {
        val url = if (query.isNotBlank()) {
            "https://www.youtube.com/results?search_query=${URLEncoder.encode(query, "UTF-8")}"
        } else {
            "https://www.youtube.com"
        }
        return launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "YouTube", "Opening YouTube${if (query.isNotBlank()) " for $query" else ""}.")
    }

    fun openWebSearch(query: String): ConnectorExecutionResult {
        val url = "https://www.google.com/search?q=${URLEncoder.encode(query.trim().ifBlank { "Goldy" }, "UTF-8")}"
        return launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Web Search", "Searching the web for '$query'.")
    }

    fun getLaunchableApps(): List<LaunchableApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm).toString().trim()
                    if (label.isBlank()) return@mapNotNull null
                    LaunchableApp(label = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun launchAppByName(name: String): ConnectorExecutionResult {
        val target = name.trim().lowercase()
        val match = getLaunchableApps().firstOrNull { app ->
            app.label.lowercase() == target || app.label.lowercase().contains(target)
        } ?: return ConnectorExecutionResult(false, "Couldn't find an installed app matching '$name'.", "Launch App")
        return launchAppPackage(match.packageName, match.label)
    }

    fun launchAppPackage(packageName: String, label: String): ConnectorExecutionResult {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ConnectorExecutionResult(false, "Cannot launch $label on this device.", "Launch App")
        return launchIntent(intent, label, "Launching $label.")
    }

    fun buildConnectorCatalog(enabledMap: Map<String, Boolean>): List<ConnectorDescriptor> {
        fun enabled(id: ConnectorId) = enabledMap[id.key] ?: true
        val appsCount = getLaunchableApps().size
        return listOf(
            ConnectorDescriptor(ConnectorId.PHONE_DIALER, "Phone Dialer", "Dial numbers & place calls safely", enabled(ConnectorId.PHONE_DIALER), true, "Ready"),
            ConnectorDescriptor(ConnectorId.SMS_MESSAGES, "SMS & Messages", "Compose text messages with voice", enabled(ConnectorId.SMS_MESSAGES), true, "Ready"),
            ConnectorDescriptor(ConnectorId.WHATSAPP, "WhatsApp", "Open chats with drafted voice text", enabled(ConnectorId.WHATSAPP), true, "Intent"),
            ConnectorDescriptor(ConnectorId.EMAIL, "Email Composer", "Draft and open emails quickly", enabled(ConnectorId.EMAIL), true, "Ready"),
            ConnectorDescriptor(ConnectorId.ALARMS, "Alarms & Timers", "Set alarms & countdown timers", enabled(ConnectorId.ALARMS), true, "Ready"),
            ConnectorDescriptor(ConnectorId.CALENDAR, "Calendar Events", "Insert reminders & meetings", enabled(ConnectorId.CALENDAR), true, "Ready"),
            ConnectorDescriptor(
                ConnectorId.FLASHLIGHT,
                "Flashlight / Torch",
                "Toggle hardware torch instantly",
                enabled(ConnectorId.FLASHLIGHT),
                hasFlashlight(),
                if (torchEnabled) "ON" else if (hasFlashlight()) "Ready" else "N/A"
            ),
            ConnectorDescriptor(ConnectorId.BATTERY_INFO, "Battery & Storage", "Read live device power & space", enabled(ConnectorId.BATTERY_INFO), true, "Live"),
            ConnectorDescriptor(ConnectorId.WIFI_SETTINGS, "Wi-Fi Controls", "Open system internet panel", enabled(ConnectorId.WIFI_SETTINGS), true, "Ready"),
            ConnectorDescriptor(ConnectorId.BLUETOOTH_SETTINGS, "Bluetooth", "Open Bluetooth devices panel", enabled(ConnectorId.BLUETOOTH_SETTINGS), true, "Ready"),
            ConnectorDescriptor(ConnectorId.SYSTEM_SETTINGS, "Device Settings", "Quick jump to phone settings", enabled(ConnectorId.SYSTEM_SETTINGS), true, "Ready"),
            ConnectorDescriptor(ConnectorId.CAMERA, "Camera", "Launch camera for photos or video", enabled(ConnectorId.CAMERA), true, "Ready"),
            ConnectorDescriptor(ConnectorId.MAPS, "Maps & Navigation", "Search places & routes", enabled(ConnectorId.MAPS), true, "Ready"),
            ConnectorDescriptor(ConnectorId.YOUTUBE, "YouTube", "Open videos & search queries", enabled(ConnectorId.YOUTUBE), true, "Ready"),
            ConnectorDescriptor(ConnectorId.WEB_SEARCH, "Web Search", "Search browser directly by voice", enabled(ConnectorId.WEB_SEARCH), true, "Ready"),
            ConnectorDescriptor(
                ConnectorId.APP_LAUNCHER,
                "App Launcher",
                "Open installed apps ($appsCount visible)",
                enabled(ConnectorId.APP_LAUNCHER),
                appsCount > 0,
                "$appsCount apps"
            )
        )
    }

    private fun launchIntent(intent: Intent, label: String, successMsg: String): ConnectorExecutionResult {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ConnectorExecutionResult(true, successMsg, label)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch $label", e)
            ConnectorExecutionResult(false, "No app available to handle $label on this device.", label)
        }
    }
}
