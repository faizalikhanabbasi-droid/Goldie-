package com.example.engine

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

enum class AutomationActionType(val label: String, val needsParameter: Boolean = false, val paramHint: String = "") {
    TORCH_ON("Flashlight ON"),
    TORCH_OFF("Flashlight OFF"),
    BATTERY_STATUS("Read Battery Status"),
    STORAGE_STATUS("Read Storage Info"),
    MORNING_BRIEF("Time + Battery + Storage Brief"),
    OPEN_WIFI("Open Wi-Fi Settings"),
    OPEN_BLUETOOTH("Open Bluetooth Settings"),
    OPEN_SETTINGS("Open System Settings"),
    OPEN_CAMERA("Open Camera"),
    OPEN_YOUTUBE("Open YouTube"),
    OPEN_DIALER("Open Phone Dialer"),
    SET_TIMER_25("Start 25-Min Timer"),
    SET_TIMER_15("Start 15-Min Timer"),
    LAUNCH_APP("Open App by Name", needsParameter = true, paramHint = "e.g., WhatsApp, Calculator"),
    FIXED_REPLY("Send Fixed Reply Only", needsParameter = true, paramHint = "Exact response text")
}

enum class AutomationMatchMode(val label: String) {
    EXACT("Exact match"),
    CONTAINS("Contains phrase")
}

data class AutomationRule(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val triggerPhrase: String,
    val matchMode: AutomationMatchMode = AutomationMatchMode.EXACT,
    val action: AutomationActionType,
    val parameter: String = "",
    val fixedReply: String = "",
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = false
)

data class AutomationRunLog(
    val id: String = UUID.randomUUID().toString(),
    val timestampLabel: String,
    val ruleTitle: String,
    val triggerUsed: String,
    val actionLabel: String,
    val success: Boolean,
    val output: String
)

data class AutomationExecutionOutcome(
    val rule: AutomationRule,
    val success: Boolean,
    val reply: String,
    val actionLabel: String,
    val logEntry: AutomationRunLog
)

/**
 * Strictly deterministic, rule-based automation engine.
 * - Predictable: exact same input always triggers the exact same fixed action and reply.
 * - Does not learn, adapt, or call generative AI models.
 * - Simple, transparent IF -> THEN command execution.
 */
class AutomationEngine(
    context: Context,
    private val connectors: PhoneConnectorManager
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRules(): List<AutomationRule> {
        val raw = prefs.getString(KEY_RULES, null)
        if (raw.isNullOrBlank()) {
            val defaults = builtInRules()
            saveRules(defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val actionName = obj.optString("action")
                    val action = AutomationActionType.entries.firstOrNull { it.name == actionName }
                        ?: continue
                    val modeName = obj.optString("matchMode")
                    val mode = AutomationMatchMode.entries.firstOrNull { it.name == modeName }
                        ?: AutomationMatchMode.EXACT
                    add(
                        AutomationRule(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = obj.optString("title").ifBlank { "Rule" },
                            triggerPhrase = obj.optString("triggerPhrase").trim().lowercase(),
                            matchMode = mode,
                            action = action,
                            parameter = obj.optString("parameter"),
                            fixedReply = obj.optString("fixedReply"),
                            isEnabled = obj.optBoolean("isEnabled", true),
                            isBuiltIn = obj.optBoolean("isBuiltIn", false)
                        )
                    )
                }
            }
        }.getOrElse {
            val defaults = builtInRules()
            saveRules(defaults)
            defaults
        }
    }

    fun saveRules(rules: List<AutomationRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("title", rule.title)
                    put("triggerPhrase", rule.triggerPhrase.trim().lowercase())
                    put("matchMode", rule.matchMode.name)
                    put("action", rule.action.name)
                    put("parameter", rule.parameter)
                    put("fixedReply", rule.fixedReply)
                    put("isEnabled", rule.isEnabled)
                    put("isBuiltIn", rule.isBuiltIn)
                }
            )
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    fun findMatchingRule(rawInput: String, rules: List<AutomationRule>): AutomationRule? {
        val normalized = rawInput.trim().lowercase()
            .replace(Regex("[.!?]+$"), "")
            .replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return null

        val enabled = rules.filter { it.isEnabled && it.triggerPhrase.isNotBlank() }
        // Exact matches are checked first for strict predictability.
        enabled.firstOrNull {
            it.matchMode == AutomationMatchMode.EXACT && normalized == it.triggerPhrase.trim().lowercase()
        }?.let { return it }

        return enabled.firstOrNull {
            it.matchMode == AutomationMatchMode.CONTAINS &&
                normalized.contains(it.triggerPhrase.trim().lowercase())
        }
    }

    fun executeRule(rule: AutomationRule, triggerInput: String): AutomationExecutionOutcome {
        val (ok, defaultMsg) = when (rule.action) {
            AutomationActionType.TORCH_ON -> {
                val res = connectors.setFlashlight(true)
                res.success to res.message
            }
            AutomationActionType.TORCH_OFF -> {
                val res = connectors.setFlashlight(false)
                res.success to res.message
            }
            AutomationActionType.BATTERY_STATUS -> {
                true to connectors.getBatterySummary()
            }
            AutomationActionType.STORAGE_STATUS -> {
                true to connectors.getStorageSummary()
            }
            AutomationActionType.MORNING_BRIEF -> {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                true to "Time: $timeStr. ${connectors.getBatterySummary()} ${connectors.getStorageSummary()}"
            }
            AutomationActionType.OPEN_WIFI -> {
                val res = connectors.openWifiSettings()
                res.success to res.message
            }
            AutomationActionType.OPEN_BLUETOOTH -> {
                val res = connectors.openBluetoothSettings()
                res.success to res.message
            }
            AutomationActionType.OPEN_SETTINGS -> {
                val res = connectors.openSystemSettings()
                res.success to res.message
            }
            AutomationActionType.OPEN_CAMERA -> {
                val res = connectors.openCamera()
                res.success to res.message
            }
            AutomationActionType.OPEN_YOUTUBE -> {
                val res = connectors.openYouTube()
                res.success to res.message
            }
            AutomationActionType.OPEN_DIALER -> {
                val res = connectors.openDialer()
                res.success to res.message
            }
            AutomationActionType.SET_TIMER_25 -> {
                val res = connectors.setTimer(25 * 60, "Goldy Study Timer")
                res.success to res.message
            }
            AutomationActionType.SET_TIMER_15 -> {
                val res = connectors.setTimer(15 * 60, "Goldy Break Timer")
                res.success to res.message
            }
            AutomationActionType.LAUNCH_APP -> {
                val appName = rule.parameter.trim()
                if (appName.isEmpty()) {
                    false to "No app name configured for this rule."
                } else {
                    val res = connectors.launchAppByName(appName)
                    res.success to res.message
                }
            }
            AutomationActionType.FIXED_REPLY -> {
                val text = rule.fixedReply.ifBlank { rule.parameter }.trim()
                true to (text.ifBlank { "Rule '${rule.title}' executed." })
            }
        }

        val finalReply = when {
            rule.action == AutomationActionType.FIXED_REPLY -> defaultMsg
            rule.fixedReply.isNotBlank() && ok -> "${rule.fixedReply.trim()} ($defaultMsg)"
            else -> defaultMsg
        }
        val ts = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date())
        val log = AutomationRunLog(
            timestampLabel = ts,
            ruleTitle = rule.title,
            triggerUsed = triggerInput.ifBlank { rule.triggerPhrase },
            actionLabel = rule.action.label,
            success = ok,
            output = finalReply
        )
        return AutomationExecutionOutcome(
            rule = rule,
            success = ok,
            reply = finalReply,
            actionLabel = "Auto • ${rule.title}",
            logEntry = log
        )
    }

    fun builtInRules(): List<AutomationRule> = listOf(
        AutomationRule(
            id = "auto_torch_on",
            title = "Light On",
            triggerPhrase = "light on",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.TORCH_ON,
            fixedReply = "Light turned ON.",
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRule(
            id = "auto_torch_off",
            title = "Light Off",
            triggerPhrase = "light off",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.TORCH_OFF,
            fixedReply = "Light turned OFF.",
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRule(
            id = "auto_morning_brief",
            title = "Status Brief",
            triggerPhrase = "status brief",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.MORNING_BRIEF,
            fixedReply = "Fixed status report:",
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRule(
            id = "auto_study_timer",
            title = "Study Timer (25m)",
            triggerPhrase = "study timer",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.SET_TIMER_25,
            fixedReply = "25-minute timer started.",
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRule(
            id = "auto_break_timer",
            title = "Break Timer (15m)",
            triggerPhrase = "break timer",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.SET_TIMER_15,
            fixedReply = "15-minute timer started.",
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRule(
            id = "auto_wifi_panel",
            title = "Wi-Fi Panel",
            triggerPhrase = "wifi panel",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.OPEN_WIFI,
            fixedReply = "Opening Wi-Fi settings.",
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRule(
            id = "auto_bt_panel",
            title = "Bluetooth Panel",
            triggerPhrase = "bluetooth panel",
            matchMode = AutomationMatchMode.EXACT,
            action = AutomationActionType.OPEN_BLUETOOTH,
            fixedReply = "Opening Bluetooth settings.",
            isEnabled = true,
            isBuiltIn = true
        )
    )

    private companion object {
        const val PREFS_NAME = "goldy_automations"
        const val KEY_RULES = "rules_json"
    }
}
