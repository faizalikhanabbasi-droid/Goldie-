package com.example.engine

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CallLog
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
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

    fun hasCallPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnswerCallsPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) ==
                PackageManager.PERMISSION_GRANTED
        } else false

    fun openDialer(phoneNumber: String? = null): ConnectorExecutionResult = launchIntent(
        intent = Intent(Intent.ACTION_DIAL).apply {
            data = if (!phoneNumber.isNullOrBlank()) Uri.parse("tel:$phoneNumber") else Uri.parse("tel:")
        },
        label = "Phone Dialer",
        successMsg = if (!phoneNumber.isNullOrBlank()) "Opening dialer for $phoneNumber." else "Opening phone dialer."
    )

    /**
     * Places a real call by phone number OR contact name.
     * Uses ACTION_CALL when CALL_PHONE is granted, otherwise falls back safely to ACTION_DIAL.
     */
    fun placeCall(targetOrNumber: String): ConnectorExecutionResult {
        val raw = targetOrNumber.trim()
        if (raw.isEmpty()) return openDialer()

        val looksNumeric = raw.any { it.isDigit() } && raw.all { it.isDigit() || it in "+- ()" }
        val (displayName, number) = if (looksNumeric) {
            raw to raw.filter { it.isDigit() || it == '+' }
        } else {
            val match = ContactLookupHelper.findByName(context, raw)
            if (match?.phoneNumber != null) {
                match.displayName to match.phoneNumber.filter { it.isDigit() || it == '+' }
            } else {
                return if (!ContactLookupHelper.hasContactsPermission(context)) {
                    openDialer()
                    ConnectorExecutionResult(
                        false,
                        "Grant Contacts permission on the Connectors tab so I can look up '$raw', or say the phone number.",
                        "Call Manager"
                    )
                } else {
                    ConnectorExecutionResult(false, "Couldn't find a phone number for '$raw' in your contacts.", "Call Manager")
                }
            }
        }

        val uri = Uri.parse("tel:$number")
        return if (hasCallPhonePermission()) {
            launchIntent(
                intent = Intent(Intent.ACTION_CALL, uri),
                label = "Call $displayName",
                successMsg = "Calling $displayName ($number) now!"
            )
        } else {
            launchIntent(
                intent = Intent(Intent.ACTION_DIAL, uri),
                label = "Dial $displayName",
                successMsg = "Opening dialer for $displayName ($number). Grant Call permission to dial directly!"
            )
        }
    }

    @Suppress("DEPRECATION")
    fun answerIncomingCall(): ConnectorExecutionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return ConnectorExecutionResult(false, "Answering calls by voice requires Android 8+.", "Call Manager")
        }
        if (!hasAnswerCallsPermission()) {
            return ConnectorExecutionResult(
                false,
                "Please enable Call Controls permission on the Connectors tab so I can answer incoming calls.",
                "Call Manager"
            )
        }
        val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            ?: return ConnectorExecutionResult(false, "Telecom service unavailable on this device.", "Call Manager")
        return try {
            tm.acceptRingingCall()
            ConnectorExecutionResult(true, "Answering incoming call now!", "Call Answered")
        } catch (e: Exception) {
            Log.e(TAG, "acceptRingingCall failed", e)
            ConnectorExecutionResult(false, "No ringing call to answer right now.", "Call Manager")
        }
    }

    @Suppress("DEPRECATION")
    fun endCurrentCall(): ConnectorExecutionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return ConnectorExecutionResult(false, "Ending calls by voice requires Android 9+.", "Call Manager")
        }
        if (!hasAnswerCallsPermission()) {
            return ConnectorExecutionResult(
                false,
                "Please enable Call Controls permission on the Connectors tab so I can end calls.",
                "Call Manager"
            )
        }
        val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            ?: return ConnectorExecutionResult(false, "Telecom service unavailable on this device.", "Call Manager")
        return try {
            val ended = tm.endCall()
            if (ended) ConnectorExecutionResult(true, "Call ended.", "Call Ended")
            else ConnectorExecutionResult(false, "No active call to end right now.", "Call Manager")
        } catch (e: Exception) {
            Log.e(TAG, "endCall failed", e)
            ConnectorExecutionResult(false, "Could not end call: ${e.localizedMessage}", "Call Manager")
        }
    }

    fun openCallLogs(): ConnectorExecutionResult {
        val logRes = launchIntent(
            intent = Intent(Intent.ACTION_VIEW).apply {
                type = CallLog.Calls.CONTENT_TYPE
            },
            label = "Call History",
            successMsg = "Opening recent calls."
        )
        return if (logRes.success) logRes else openDialer()
    }

    fun openSms(numberOrName: String? = null, body: String? = null): ConnectorExecutionResult {
        val raw = numberOrName?.trim().orEmpty()
        val resolvedNumber = when {
            raw.isEmpty() -> ""
            raw.any { it.isDigit() } && raw.all { it.isDigit() || it in "+- ()" } -> raw.filter { it.isDigit() || it == '+' }
            else -> ContactLookupHelper.findByName(context, raw)?.phoneNumber?.filter { it.isDigit() || it == '+' }.orEmpty()
        }
        return launchIntent(
            intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$resolvedNumber")
                if (!body.isNullOrBlank()) putExtra("sms_body", body)
            },
            label = "SMS Messages",
            successMsg = if (resolvedNumber.isNotBlank()) "Opening SMS to $raw." else "Opening Messages app."
        )
    }

    fun openWhatsApp(message: String? = null): ConnectorExecutionResult =
        sendWhatsAppMessage(recipientOrPhone = null, message = message)

    /**
     * Opens a real WhatsApp chat with message pre-filled.
     * Resolves contact names via ContactsContract when READ_CONTACTS is granted.
     */
    fun sendWhatsAppMessage(recipientOrPhone: String?, message: String?): ConnectorExecutionResult {
        val encodedText = URLEncoder.encode(message.orEmpty(), "UTF-8")
        val rawTarget = recipientOrPhone?.trim().orEmpty()
        var displayName = rawTarget
        var waDigits = ""

        if (rawTarget.isNotEmpty()) {
            val looksNumeric = rawTarget.any { it.isDigit() } && rawTarget.all { it.isDigit() || it in "+- ()" }
            if (looksNumeric) {
                waDigits = ContactLookupHelper.normalizeForWhatsApp(rawTarget)
            } else {
                val match = ContactLookupHelper.findByName(context, rawTarget)
                if (match?.phoneNumber != null) {
                    displayName = match.displayName
                    waDigits = ContactLookupHelper.normalizeForWhatsApp(match.phoneNumber)
                }
            }
        }

        val url = if (waDigits.isNotBlank()) {
            "https://api.whatsapp.com/send?phone=$waDigits&text=$encodedText"
        } else {
            "https://api.whatsapp.com/send?text=$encodedText"
        }

        val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b")
            .firstOrNull { pkg -> isPackageInstalled(pkg) }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (waPkg != null) {
                setPackage(waPkg)
            }
        }

        val msg = when {
            waDigits.isNotBlank() && !message.isNullOrBlank() -> "Opening WhatsApp chat with $displayName with your message ready!"
            waDigits.isNotBlank() -> "Opening WhatsApp chat with $displayName!"
            rawTarget.isNotEmpty() && !ContactLookupHelper.hasContactsPermission(context) ->
                "Opening WhatsApp with your draft! Grant Contacts permission to jump directly to $rawTarget's chat."
            !message.isNullOrBlank() -> "Opening WhatsApp with your message ready to send!"
            else -> "Opening WhatsApp."
        }
        return launchIntent(intent, "WhatsApp", msg)
    }

    /**
     * Opens a real Instagram DM thread (https://ig.me/m/<username>) or share-to-DM picker.
     * Automatically copies the drafted message to clipboard so Faiz can paste and hit send in 1 tap.
     */
    fun openInstagramMessage(username: String? = null, message: String? = null): ConnectorExecutionResult {
        val cleanUser = username.orEmpty().trim().removePrefix("@").replace(" ", "")
        val cleanMsg = message.orEmpty().trim()
        if (cleanMsg.isNotEmpty()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Goldy Instagram DM", cleanMsg))
            }
        }

        val igPkg = listOf("com.instagram.android", "com.instagram.lite")
            .firstOrNull { pkg -> isPackageInstalled(pkg) }

        // If no username given but we have a message, send straight into Instagram share/DM picker
        if (cleanUser.isEmpty() && cleanMsg.isNotEmpty() && igPkg != null) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, cleanMsg)
                setPackage(igPkg)
            }
            val res = launchIntent(
                sendIntent,
                "Instagram DM",
                "Opening Instagram to send your message (also copied to clipboard)!"
            )
            if (res.success) return res
        }

        if (cleanUser.isNotEmpty()) {
            val dmIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ig.me/m/$cleanUser")).apply {
                if (igPkg != null) setPackage(igPkg)
            }
            val dmRes = launchIntent(
                dmIntent,
                "Instagram @$cleanUser",
                if (cleanMsg.isNotEmpty()) {
                    "Opening Instagram DM with @$cleanUser — message copied to clipboard, just paste & send!"
                } else {
                    "Opening Instagram DM with @$cleanUser!"
                }
            )
            if (dmRes.success) return dmRes

            val profileIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/$cleanUser"))
            return launchIntent(profileIntent, "Instagram @$cleanUser", "Opening @$cleanUser on Instagram.")
        }

        val launch = igPkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/direct/inbox/"))
        return launchIntent(
            launch,
            "Instagram",
            if (cleanMsg.isNotEmpty()) "Opening Instagram — your message is copied to clipboard!" else "Opening Instagram."
        )
    }

    fun openEmail(subject: String = "", body: String = "", toOrName: String = ""): ConnectorExecutionResult {
        val rawTo = toOrName.trim()
        val resolvedEmail = when {
            rawTo.isEmpty() -> ""
            rawTo.contains("@") -> rawTo
            else -> ContactLookupHelper.findByName(context, rawTo)?.email.orEmpty()
        }

        val uri = if (resolvedEmail.isNotBlank()) {
            Uri.parse("mailto:${Uri.encode(resolvedEmail)}")
        } else {
            Uri.parse("mailto:")
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = uri
            if (resolvedEmail.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(resolvedEmail))
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
        }
        val msg = when {
            resolvedEmail.isNotBlank() -> "Opening email to $resolvedEmail with your draft ready!"
            rawTo.isNotEmpty() -> "Opening email composer! (Couldn't find an email address for '$rawTo'.)"
            else -> "Opening email composer."
        }
        val mailRes = launchIntent(intent, "Email", msg)
        if (mailRes.success) return mailRes

        val fallbackSend = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            if (resolvedEmail.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(resolvedEmail))
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
        }
        return launchIntent(Intent.createChooser(fallbackSend, "Send Email"), "Email", msg)
    }

    private fun isPackageInstalled(packageName: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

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

    /**
     * Opens turn-by-turn navigation directions to a destination in Google Maps.
     * Falls back to a generic geo: search when Google Maps is not installed.
     */
    fun navigateTo(destination: String): ConnectorExecutionResult {
        val dest = destination.trim()
        if (dest.isEmpty()) return openMaps()
        return if (isPackageInstalled("com.google.android.apps.maps")) {
            val url = "https://www.google.com/maps/dir/?api=1&destination=${URLEncoder.encode(dest, "UTF-8")}"
            launchIntent(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    setPackage("com.google.android.apps.maps")
                },
                "Navigation",
                "Navigating to $dest now!"
            )
        } else {
            openMaps(dest)
        }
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
        val clean = query.trim()
        return if (clean.isEmpty()) {
            launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")), "Google", "Opening Google.")
        } else {
            val url = "https://www.google.com/search?q=${URLEncoder.encode(clean, "UTF-8")}"
            launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Web Search", "Searching Google for '$clean'.")
        }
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

    private fun normalizeAppName(raw: String): String = raw.trim().lowercase()
        .replace(Regex("^(?:my|the|a|an|mera|meri|mere)\\s+"), "")
        .replace(Regex("\\s+(?:app|please|kholo|khol do|open|launch)$"), "")
        .replace(Regex("[^a-z0-9\\u0900-\\u097f]+"), " ")
        .trim()

    /** Finds the best matching installed launchable app across ALL packages on the phone. */
    fun findLaunchableApp(name: String): LaunchableApp? {
        val cleaned = normalizeAppName(name)
        if (cleaned.length < 2 || cleaned in setOf("app", "apps", "drawer", "phone", "please")) return null
        val apps = getLaunchableApps()
        if (apps.isEmpty()) return null

        fun score(label: String, pkg: String): Int {
            val norm = normalizeAppName(label)
            val normPkg = normalizeAppName(pkg.substringAfterLast('.'))
            if (norm == cleaned || normPkg == cleaned) return 1000
            if (norm.startsWith(cleaned) || normPkg.startsWith(cleaned)) return 800 - (norm.length - cleaned.length)
            val words = norm.split(' ').filter { it.isNotBlank() }
            if (words.any { it == cleaned }) return 750
            if (words.any { it.startsWith(cleaned) }) return 650
            if (norm.contains(cleaned) || normPkg.contains(cleaned)) return 500 - (norm.length - cleaned.length)
            if (cleaned.length >= 4) {
                val common = cleaned.toSet().intersect(norm.toSet()).size
                if (common >= (cleaned.toSet().size * 0.8).toInt()) return 300 + common
            }
            return 0
        }

        return apps.map { app -> score(app.label, app.packageName) to app }
            .filter { it.first > 0 }
            .maxByOrNull { it.first }
            ?.second
    }

    fun launchAppByName(name: String): ConnectorExecutionResult {
        val cleaned = normalizeAppName(name)
        val stopWords = setOf("my", "the", "a", "an", "app", "this", "that", "it", "mera", "meri", "mere", "open", "launch", "please")
        if (cleaned.isEmpty() || cleaned in stopWords) {
            return ConnectorExecutionResult(false, "Please say the full app name to open.", "Launch App")
        }
        val match = findLaunchableApp(cleaned)
            ?: return ConnectorExecutionResult(false, "Couldn't find an installed app matching '$cleaned'.", "Launch App")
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
        val hasWa = isPackageInstalled("com.whatsapp") || isPackageInstalled("com.whatsapp.w4b")
        val hasIg = isPackageInstalled("com.instagram.android") || isPackageInstalled("com.instagram.lite")
        val hasCallControls = hasCallPhonePermission() && hasAnswerCallsPermission()
        return listOf(
            ConnectorDescriptor(ConnectorId.PHONE_DIALER, "Phone Dialer", "Dial numbers or contacts by voice", enabled(ConnectorId.PHONE_DIALER), true, "Ready"),
            ConnectorDescriptor(ConnectorId.CALL_MANAGER, "Call Manager", "Place, answer, end calls & view recents", enabled(ConnectorId.CALL_MANAGER), true, if (hasCallControls) "Active" else "Setup"),
            ConnectorDescriptor(ConnectorId.SMS_MESSAGES, "SMS & Messages", "Draft texts to contacts by voice", enabled(ConnectorId.SMS_MESSAGES), true, "Ready"),
            ConnectorDescriptor(ConnectorId.WHATSAPP, "WhatsApp", "Open real chats with contact lookup & draft", enabled(ConnectorId.WHATSAPP), true, if (hasWa) "Installed" else "Web"),
            ConnectorDescriptor(ConnectorId.INSTAGRAM, "Instagram DM", "Jump to @user DM & auto-copy message", enabled(ConnectorId.INSTAGRAM), true, if (hasIg) "Installed" else "Web"),
            ConnectorDescriptor(ConnectorId.EMAIL, "Email Composer", "Send drafts with To, Subject & Body", enabled(ConnectorId.EMAIL), true, "Ready"),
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
