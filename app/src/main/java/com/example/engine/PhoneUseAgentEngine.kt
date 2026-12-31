package com.example.engine

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class PhoneActionType {
    TAP_ELEMENT,
    TAP,
    LONG_PRESS,
    SWIPE,
    TYPE,
    SYSTEM,
    WAIT,
    GUIDE,
    DONE,
    ASK_CONFIRM
}

data class PhoneAction(
    val type: PhoneActionType,
    val target: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val shortSpeech: String = "",
    val reason: String = ""
)

data class PhoneAgentStepLog(
    val id: String = UUID.randomUUID().toString(),
    val stepNumber: Int,
    val phase: String, // OBSERVE / PLAN / ACT / VERIFY / GUARDRAIL / GUIDE
    val summary: String,
    val verified: Boolean = true,
    val timestampLabel: String = SimpleDateFormat("hh:mm:ss", Locale.getDefault()).format(Date())
)

data class PhoneUseUiState(
    val serviceEnabled: Boolean = false,
    val isRunning: Boolean = false,
    val pausedForConfirmation: Boolean = false,
    val pendingAction: PhoneAction? = null,
    val pendingGuardrailReason: String = "",
    val activeGoal: String = "",
    val currentPackage: String = "",
    val elementCount: Int = 0,
    val hasSpinner: Boolean = false,
    val hasKeyboard: Boolean = false,
    val hasPermissionDialog: Boolean = false,
    val statusLine: String = "Ready. Describe what to do on screen.",
    val steps: List<PhoneAgentStepLog> = emptyList()
)

object PhoneUseSafetyGuard {
    private val SENSITIVE_PACKAGES = listOf(
        "phonepe", "paytm", "google.android.apps.nbu.paisa", "tez", "bhim", "amazon.mshop",
        "sbi", "hdfc", "icici", "axis", "kotak", "upi", "bank", "wallet", "paypal"
    )

    private val PAYMENT_TERMS = listOf(
        "pay", "upi", "send money", "transfer", "checkout", "buy now", "purchase",
        "subscribe", "order now", "proceed to pay", "enter pin", "bank"
    )

    private val MESSAGE_SEND_TERMS = listOf(
        "send message", "send sms", "send email", "send mail", "send", "post", "reply",
        "submit", "publish", "tweet", "share now"
    )

    private val CALL_TERMS = listOf(
        "video call", "voice call", "call ", "dial", "phone call"
    )

    private val DELETE_TERMS = listOf(
        "delete", "remove", "uninstall", "erase", "clear all", "factory reset", "format"
    )

    private val SETTINGS_TERMS = listOf(
        "wi-fi", "wifi", "bluetooth", "permission", "security", "password", "allow while",
        "only this time", "don't allow", "allow all", "hotspot", "airplane", "mobile data"
    )

    fun evaluateGuardrailReason(snapshot: ScreenSnapshot, action: PhoneAction, goal: String): String? {
        if (action.type == PhoneActionType.DONE ||
            action.type == PhoneActionType.WAIT ||
            action.type == PhoneActionType.GUIDE
        ) return null

        if (action.type == PhoneActionType.ASK_CONFIRM) {
            return action.reason.ifBlank { action.shortSpeech.ifBlank { "Please confirm this action before continuing." } }
        }

        if (snapshot.hasPermissionDialog) {
            return "A permission pop-up is on screen. Confirm how you want to handle it."
        }

        val pkgLower = snapshot.packageName.lowercase()
        val combinedAction = "${action.target} ${action.reason} ${action.shortSpeech}".lowercase()
        val goalLower = goal.lowercase()

        if (SENSITIVE_PACKAGES.any { pkgLower.contains(it) }) {
            return "Active app looks like a banking/UPI/payment app (${snapshot.packageName}). Confirm before acting."
        }
        if (PAYMENT_TERMS.any { combinedAction.contains(it) } ||
            (action.type == PhoneActionType.TAP_ELEMENT && PAYMENT_TERMS.any { action.target.lowercase().contains(it) })
        ) {
            return "This looks like a payment or purchase action."
        }
        if (DELETE_TERMS.any { combinedAction.contains(it) }) {
            return "This may delete data, files, or uninstall an app."
        }
        if (CALL_TERMS.any { combinedAction.contains(it) } &&
            action.type in listOf(PhoneActionType.TAP_ELEMENT, PhoneActionType.TAP, PhoneActionType.LONG_PRESS)
        ) {
            return "Confirm before placing a phone or video call."
        }
        if (MESSAGE_SEND_TERMS.any { action.target.lowercase() == it || action.target.lowercase().startsWith("$it ") } &&
            action.type in listOf(PhoneActionType.TAP_ELEMENT, PhoneActionType.TAP)
        ) {
            return "Confirm before sending a message, email, or post."
        }
        if (pkgLower.contains("android.settings") && SETTINGS_TERMS.any { combinedAction.contains(it) || goalLower.contains(it) }) {
            return "Confirm before changing Android system settings."
        }
        if (SETTINGS_TERMS.any { action.target.lowercase().contains(it) } &&
            action.type in listOf(PhoneActionType.TAP_ELEMENT, PhoneActionType.TAP)
        ) {
            return "Confirm before changing a system setting or permission."
        }
        return null
    }
}

object PhoneUseParser {
    fun parseActionLine(raw: String): PhoneAction {
        val text = raw.trim()
        val actionLine = text.lines()
            .firstOrNull { it.trim().startsWith("ACTION:", ignoreCase = true) }
            ?.substringAfter(":")?.trim()
            ?: return PhoneAction(PhoneActionType.GUIDE, shortSpeech = text.take(120).ifBlank { "Please check your screen and tell me what to tap." })

        val sayLine = text.lines()
            .firstOrNull { it.trim().startsWith("SAY:", ignoreCase = true) }
            ?.substringAfter(":")?.trim()
            .orEmpty()
            .take(120)

        val reasonLine = text.lines()
            .firstOrNull { it.trim().startsWith("REASON:", ignoreCase = true) }
            ?.substringAfter(":")?.trim()
            .orEmpty()
            .take(140)

        val upper = actionLine.uppercase()
        return when {
            upper.startsWith("TAP_ELEMENT(") -> {
                val target = actionLine.substringAfter("(").substringBeforeLast(")").trim().trim('"', '\'')
                PhoneAction(PhoneActionType.TAP_ELEMENT, target = target, shortSpeech = sayLine.ifBlank { "Tapping $target." }, reason = reasonLine)
            }
            upper.startsWith("TAP(") -> {
                val coords = actionLine.substringAfter("(").substringBeforeLast(")").split(",")
                val x = coords.getOrNull(0)?.trim()?.toFloatOrNull() ?: 0f
                val y = coords.getOrNull(1)?.trim()?.toFloatOrNull() ?: 0f
                PhoneAction(PhoneActionType.TAP, x = x, y = y, shortSpeech = sayLine.ifBlank { "Tapping screen." }, reason = reasonLine)
            }
            upper.startsWith("LONG_PRESS(") -> {
                val coords = actionLine.substringAfter("(").substringBeforeLast(")").split(",")
                val x = coords.getOrNull(0)?.trim()?.toFloatOrNull() ?: 0f
                val y = coords.getOrNull(1)?.trim()?.toFloatOrNull() ?: 0f
                PhoneAction(PhoneActionType.LONG_PRESS, x = x, y = y, shortSpeech = sayLine.ifBlank { "Long-pressing item." }, reason = reasonLine)
            }
            upper.startsWith("SWIPE(") -> {
                val dir = actionLine.substringAfter("(").substringBeforeLast(")").trim().lowercase()
                PhoneAction(PhoneActionType.SWIPE, target = dir, shortSpeech = sayLine.ifBlank { "Swiping $dir." }, reason = reasonLine)
            }
            upper.startsWith("TYPE(") -> {
                val value = actionLine.substringAfter("(").substringBeforeLast(")").trim().trim('"', '\'')
                PhoneAction(PhoneActionType.TYPE, target = value, shortSpeech = sayLine.ifBlank { "Typing text." }, reason = reasonLine)
            }
            upper.startsWith("SYSTEM(") -> {
                val sys = actionLine.substringAfter("(").substringBeforeLast(")").trim().lowercase()
                PhoneAction(PhoneActionType.SYSTEM, target = sys, shortSpeech = sayLine.ifBlank { "Opening $sys." }, reason = reasonLine)
            }
            upper.startsWith("WAIT") -> {
                PhoneAction(PhoneActionType.WAIT, shortSpeech = sayLine.ifBlank { "Waiting for screen to finish loading." }, reason = reasonLine)
            }
            upper.startsWith("ASK_CONFIRM(") -> {
                val msg = actionLine.substringAfter("(").substringBeforeLast(")").trim().trim('"', '\'')
                PhoneAction(PhoneActionType.ASK_CONFIRM, target = msg, shortSpeech = sayLine.ifBlank { msg }, reason = msg)
            }
            upper.startsWith("DONE") -> {
                PhoneAction(PhoneActionType.DONE, shortSpeech = sayLine.ifBlank { "Done." }, reason = reasonLine)
            }
            else -> {
                val guideText = actionLine.removePrefix("GUIDE(").removeSuffix(")").trim().trim('"', '\'')
                PhoneAction(PhoneActionType.GUIDE, target = guideText, shortSpeech = sayLine.ifBlank { guideText }, reason = reasonLine)
            }
        }
    }

    fun executeAction(service: GoldyScreenService, action: PhoneAction): Pair<Boolean, String> {
        return when (action.type) {
            PhoneActionType.TAP_ELEMENT -> {
                val ok = service.tapElementByLabelOrId(action.target)
                ok to if (ok) "Tapped \"${action.target}\"." else "Could not find \"${action.target}\" on screen."
            }
            PhoneActionType.TAP -> {
                val ok = service.tapCoordinates(action.x, action.y)
                ok to if (ok) "Tapped (${action.x.toInt()}, ${action.y.toInt()})." else "Tap gesture failed."
            }
            PhoneActionType.LONG_PRESS -> {
                val ok = service.longPressCoordinates(action.x, action.y)
                ok to if (ok) "Long-pressed (${action.x.toInt()}, ${action.y.toInt()})." else "Long-press failed."
            }
            PhoneActionType.SWIPE -> {
                val ok = service.swipeDirection(action.target)
                ok to if (ok) "Swiped ${action.target}." else "Swipe failed."
            }
            PhoneActionType.TYPE -> {
                val ok = service.typeIntoFocusedField(action.target)
                ok to if (ok) "Typed into field." else "No active text box found."
            }
            PhoneActionType.SYSTEM -> {
                val ok = when (action.target) {
                    "back" -> service.goBack()
                    "home" -> service.goHome()
                    "recents" -> service.openRecents()
                    "notifications" -> service.openNotifications()
                    "quick_settings" -> service.openQuickSettings()
                    else -> false
                }
                ok to if (ok) "System action: ${action.target}." else "System action failed."
            }
            PhoneActionType.WAIT -> true to "Waited 2 seconds."
            PhoneActionType.GUIDE -> true to action.shortSpeech
            PhoneActionType.DONE -> true to action.shortSpeech
            PhoneActionType.ASK_CONFIRM -> false to action.reason
        }
    }

    fun fallbackSingleStep(snapshot: ScreenSnapshot, goal: String): PhoneAction {
        val lower = goal.lowercase()
        return when {
            snapshot.hasLoadingSpinner -> PhoneAction(PhoneActionType.WAIT, shortSpeech = "Still loading, checking again.")
            snapshot.hasPermissionDialog -> PhoneAction(PhoneActionType.ASK_CONFIRM, reason = "Permission pop-up visible — confirm Allow or Deny.")
            lower.contains("scroll down") || lower.contains("swipe up") ->
                PhoneAction(PhoneActionType.SWIPE, target = "up", shortSpeech = "Scrolling down.")
            lower.contains("scroll up") || lower.contains("swipe down") ->
                PhoneAction(PhoneActionType.SWIPE, target = "down", shortSpeech = "Scrolling up.")
            lower.contains("swipe left") ->
                PhoneAction(PhoneActionType.SWIPE, target = "left", shortSpeech = "Swiping left.")
            lower.contains("swipe right") ->
                PhoneAction(PhoneActionType.SWIPE, target = "right", shortSpeech = "Swiping right.")
            lower.contains("notification") ->
                PhoneAction(PhoneActionType.SYSTEM, target = "notifications", shortSpeech = "Opening notifications.")
            lower.contains("home") ->
                PhoneAction(PhoneActionType.SYSTEM, target = "home", shortSpeech = "Going home.")
            lower.contains("recent") ->
                PhoneAction(PhoneActionType.SYSTEM, target = "recents", shortSpeech = "Opening recent apps.")
            lower.contains("back") ->
                PhoneAction(PhoneActionType.SYSTEM, target = "back", shortSpeech = "Going back.")
            lower.startsWith("tap ") || lower.startsWith("click ") || lower.startsWith("open ") -> {
                val target = goal.replace(Regex("^(tap|click|open)\\s+", RegexOption.IGNORE_CASE), "").trim()
                if (snapshot.elements.any { it.label.contains(target, ignoreCase = true) || it.viewId.contains(target, ignoreCase = true) }) {
                    PhoneAction(PhoneActionType.TAP_ELEMENT, target = target, shortSpeech = "Tapping $target.")
                } else {
                    PhoneAction(PhoneActionType.GUIDE, shortSpeech = "Scroll to find \"$target\" and tap it.")
                }
            }
            lower.startsWith("type ") -> {
                val txt = goal.replace(Regex("^type\\s+", RegexOption.IGNORE_CASE), "").trim()
                PhoneAction(PhoneActionType.TYPE, target = txt, shortSpeech = "Typing text.")
            }
            else -> PhoneAction(PhoneActionType.GUIDE, shortSpeech = "Enable internet for AI screen planning, or say Tap/Scroll/Back.")
        }
    }
}
