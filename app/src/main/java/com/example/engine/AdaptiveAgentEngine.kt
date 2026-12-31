package com.example.engine

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

enum class AgentTool(val label: String, val isExternalOrHardware: Boolean = false) {
    BATTERY_STATUS("Battery Check"),
    STORAGE_STATUS("Storage Check"),
    WEB_SEARCH("Live Web Search"),
    DATA_PACK_SEARCH("Data Pack Search"),
    TORCH_ON("Flashlight ON", isExternalOrHardware = true),
    TORCH_OFF("Flashlight OFF", isExternalOrHardware = true),
    SET_TIMER("Set Timer", isExternalOrHardware = true),
    OPEN_WIFI("Wi-Fi Settings", isExternalOrHardware = true),
    OPEN_BLUETOOTH("Bluetooth Settings", isExternalOrHardware = true),
    OPEN_YOUTUBE("Open YouTube", isExternalOrHardware = true),
    OPEN_APP("Launch App", isExternalOrHardware = true),
    REASON("Reasoning Step")
}

enum class AgentStepStatus {
    PENDING,
    RUNNING,
    DONE,
    SKIPPED,
    FAILED
}

data class AgentStep(
    val id: String = UUID.randomUUID().toString(),
    val tool: AgentTool,
    val parameter: String,
    val rationale: String,
    val status: AgentStepStatus = AgentStepStatus.PENDING,
    val observation: String = ""
)

data class AgentMemoryLesson(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val source: String = "Experience",
    val confidence: Float = 0.7f,
    val usesCount: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

data class AgentToolScore(
    val toolName: String,
    val successCount: Int = 0,
    val failCount: Int = 0,
    val helpfulVotes: Int = 0,
    val negativeVotes: Int = 0
) {
    val reliability: Float
        get() {
            val total = (successCount + failCount + helpfulVotes + negativeVotes).coerceAtLeast(1)
            val good = successCount + helpfulVotes * 2
            return (good.toFloat() / (total + helpfulVotes).coerceAtLeast(1)).coerceIn(0.1f, 1.0f)
        }
}

data class AgentRunSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val goal: String,
    val isRunning: Boolean = false,
    val awaitingConfirmation: Boolean = false,
    val usedCloudPlanner: Boolean = false,
    val steps: List<AgentStep> = emptyList(),
    val finalAnswer: String = "",
    val learnedLesson: String = "",
    val feedbackGiven: Int = 0, // 0 = none, 1 = helpful, -1 = adjust
    val timestampLabel: String = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
    val error: String? = null
)

data class AdaptiveAgentUiState(
    val autoPilot: Boolean = true,
    val activeRun: AgentRunSnapshot? = null,
    val recentRuns: List<AgentRunSnapshot> = emptyList(),
    val memoryLessons: List<AgentMemoryLesson> = emptyList(),
    val toolScores: List<AgentToolScore> = emptyList()
)

/**
 * Intelligent, adaptive autonomous agent engine:
 * - Plans multi-step actions from high-level goals (Gemini planner online, scored heuristic offline)
 * - Executes safe real tools autonomously with optional confirmation for hardware/app steps
 * - Persists real experience memory & tool reliability scores, adapting future plans from feedback
 */
class AdaptiveAgentEngine(
    context: Context,
    private val connectors: PhoneConnectorManager,
    private val dataPackManager: DataPackManager
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadLessons(): List<AgentMemoryLesson> {
        val raw = prefs.getString(KEY_LESSONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AgentMemoryLesson(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            text = obj.optString("text"),
                            source = obj.optString("source").ifBlank { "Experience" },
                            confidence = obj.optDouble("confidence", 0.7).toFloat().coerceIn(0.1f, 1.0f),
                            usesCount = obj.optInt("usesCount", 1).coerceAtLeast(1),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.confidence * 10 + it.usesCount }
        }.getOrDefault(emptyList())
    }

    fun saveLessons(lessons: List<AgentMemoryLesson>) {
        val arr = JSONArray()
        lessons.take(MAX_LESSONS).forEach { lesson ->
            arr.put(
                JSONObject().apply {
                    put("id", lesson.id)
                    put("text", lesson.text)
                    put("source", lesson.source)
                    put("confidence", lesson.confidence.toDouble())
                    put("usesCount", lesson.usesCount)
                    put("updatedAt", lesson.updatedAt)
                }
            )
        }
        prefs.edit().putString(KEY_LESSONS, arr.toString()).apply()
    }

    fun loadToolScores(): List<AgentToolScore> {
        val raw = prefs.getString(KEY_TOOL_SCORES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AgentToolScore(
                            toolName = obj.optString("toolName"),
                            successCount = obj.optInt("successCount", 0),
                            failCount = obj.optInt("failCount", 0),
                            helpfulVotes = obj.optInt("helpfulVotes", 0),
                            negativeVotes = obj.optInt("negativeVotes", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveToolScores(scores: List<AgentToolScore>) {
        val arr = JSONArray()
        scores.forEach { score ->
            arr.put(
                JSONObject().apply {
                    put("toolName", score.toolName)
                    put("successCount", score.successCount)
                    put("failCount", score.failCount)
                    put("helpfulVotes", score.helpfulVotes)
                    put("negativeVotes", score.negativeVotes)
                }
            )
        }
        prefs.edit().putString(KEY_TOOL_SCORES, arr.toString()).apply()
    }

    fun loadAutoPilot(): Boolean = prefs.getBoolean(KEY_AUTO_PILOT, true)

    fun saveAutoPilot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PILOT, enabled).apply()
    }

    fun clearMemory() {
        prefs.edit().remove(KEY_LESSONS).remove(KEY_TOOL_SCORES).apply()
    }

    fun recordLesson(existing: List<AgentMemoryLesson>, lessonText: String, source: String): List<AgentMemoryLesson> {
        val clean = lessonText.trim().take(160)
        if (clean.length < 6) return existing
        val normalized = clean.lowercase()
        val matchIdx = existing.indexOfFirst { it.text.lowercase() == normalized }
        val updated = if (matchIdx >= 0) {
            existing.mapIndexed { idx, item ->
                if (idx == matchIdx) {
                    item.copy(
                        confidence = (item.confidence + 0.08f).coerceAtMost(1.0f),
                        usesCount = item.usesCount + 1,
                        updatedAt = System.currentTimeMillis()
                    )
                } else item
            }
        } else {
            listOf(
                AgentMemoryLesson(
                    text = clean,
                    source = source,
                    confidence = if (source == "Feedback") 0.9f else 0.65f,
                    usesCount = 1
                )
            ) + existing
        }.sortedByDescending { it.confidence * 10 + it.usesCount }.take(MAX_LESSONS)
        saveLessons(updated)
        return updated
    }

    fun updateToolOutcome(
        existing: List<AgentToolScore>,
        tool: AgentTool,
        success: Boolean,
        helpfulDelta: Int = 0,
        negativeDelta: Int = 0
    ): List<AgentToolScore> {
        val idx = existing.indexOfFirst { it.toolName == tool.name }
        val updated = if (idx >= 0) {
            existing.mapIndexed { i, s ->
                if (i == idx) {
                    s.copy(
                        successCount = s.successCount + if (success) 1 else 0,
                        failCount = s.failCount + if (!success && helpfulDelta == 0 && negativeDelta == 0) 1 else 0,
                        helpfulVotes = s.helpfulVotes + helpfulDelta,
                        negativeVotes = s.negativeVotes + negativeDelta
                    )
                } else s
            }
        } else {
            existing + AgentToolScore(
                toolName = tool.name,
                successCount = if (success) 1 else 0,
                failCount = if (!success && helpfulDelta == 0 && negativeDelta == 0) 1 else 0,
                helpfulVotes = helpfulDelta,
                negativeVotes = negativeDelta
            )
        }
        saveToolScores(updated)
        return updated
    }

    fun parseCloudPlan(rawPlan: String): List<AgentStep> {
        return rawPlan.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (!trimmed.startsWith("STEP:", ignoreCase = true)) return@mapNotNull null
            val payload = trimmed.substringAfter(":").trim()
            val parts = payload.split("|").map { it.trim() }
            if (parts.isEmpty()) return@mapNotNull null
            val tool = AgentTool.entries.firstOrNull {
                it.name.equals(parts[0], ignoreCase = true)
            } ?: return@mapNotNull null
            val param = parts.getOrNull(1).orEmpty()
            val rationale = parts.getOrNull(2).orEmpty().ifBlank { "Selected by autonomous planner" }
            AgentStep(tool = tool, parameter = param, rationale = rationale)
        }.take(4)
    }

    fun buildHeuristicPlan(
        goal: String,
        hasDataPack: Boolean,
        toolScores: List<AgentToolScore>
    ): List<AgentStep> {
        val lower = goal.lowercase()
        val steps = mutableListOf<AgentStep>()
        val scoreByTool = toolScores.associateBy { it.toolName }

        val asksLocalPackOnly = lower.containsAny("local data pack", "data pack", "my local data", "my notes", "my document")
        if (asksLocalPackOnly) {
            steps += AgentStep(
                tool = AgentTool.DATA_PACK_SEARCH,
                parameter = goal,
                rationale = if (hasDataPack) "Check connected local knowledge pack" else "Verify whether a local data pack is connected"
            )
        } else if (hasDataPack && lower.containsAny("data", "file", "pack", "note", "document", "search", "find")) {
            steps += AgentStep(
                tool = AgentTool.DATA_PACK_SEARCH,
                parameter = goal,
                rationale = "Check connected local knowledge pack first"
            )
        }
        if (lower.containsAny("battery", "charge", "power", "health", "status", "phone", "check")) {
            steps += AgentStep(
                tool = AgentTool.BATTERY_STATUS,
                parameter = "",
                rationale = "Assess current battery level and charging status"
            )
        }
        if (lower.containsAny("storage", "space", "memory", "health", "status", "phone", "clean")) {
            steps += AgentStep(
                tool = AgentTool.STORAGE_STATUS,
                parameter = "",
                rationale = "Measure available device storage"
            )
        }
        if (lower.containsAny("focus", "study", "pomodoro", "timer", "work", "minute", "min")) {
            val mins = Regex("(\\d{1,3})\\s*(?:min|minute)").find(lower)?.groupValues?.get(1) ?: "25"
            steps += AgentStep(
                tool = AgentTool.SET_TIMER,
                parameter = mins,
                rationale = "Start a $mins-minute focus timer autonomously"
            )
        }
        if (lower.containsAny("torch on", "light on", "flashlight on", "dark")) {
            steps += AgentStep(tool = AgentTool.TORCH_ON, parameter = "", rationale = "Turn on flashlight to assist in low light")
        } else if (lower.containsAny("torch off", "light off", "flashlight off", "sleep", "night")) {
            steps += AgentStep(tool = AgentTool.TORCH_OFF, parameter = "", rationale = "Ensure flashlight is off to save battery")
        }
        if (lower.containsAny("wifi", "wi-fi", "internet", "network")) {
            steps += AgentStep(tool = AgentTool.OPEN_WIFI, parameter = "", rationale = "Open Wi-Fi settings for quick adjustment")
        }
        if (lower.containsAny("bluetooth", "earbuds", "speaker")) {
            steps += AgentStep(tool = AgentTool.OPEN_BLUETOOTH, parameter = "", rationale = "Open Bluetooth settings")
        }
        if (lower.containsAny("youtube", "video", "song", "music")) {
            steps += AgentStep(tool = AgentTool.OPEN_YOUTUBE, parameter = goal, rationale = "Open YouTube for requested media")
        }
        if (!asksLocalPackOnly && lower.containsAny("research", "news", "latest", "who is", "what is", "explain", "search", "find")) {
            steps += AgentStep(
                tool = AgentTool.WEB_SEARCH,
                parameter = goal,
                rationale = "Gather live internet context for this goal"
            )
        }
        if (steps.isEmpty()) {
            steps += AgentStep(tool = AgentTool.BATTERY_STATUS, parameter = "", rationale = "Inspect current device context")
            steps += AgentStep(tool = AgentTool.WEB_SEARCH, parameter = goal, rationale = "Look up relevant information online")
        }

        // Adapt step order dynamically using learned tool reliability scores
        return steps
            .distinctBy { it.tool to it.parameter }
            .sortedByDescending { scoreByTool[it.tool.name]?.reliability ?: 0.5f }
            .take(4)
    }

    suspend fun executeStep(step: AgentStep, preferHindi: Boolean): Pair<Boolean, String> {
        return when (step.tool) {
            AgentTool.BATTERY_STATUS -> true to connectors.getBatterySummary()
            AgentTool.STORAGE_STATUS -> true to connectors.getStorageSummary()
            AgentTool.WEB_SEARCH -> {
                val res = InternetExplorerService.searchLiveWeb(step.parameter, preferHindi = preferHindi)
                if (res != null) {
                    true to "${res.title}: ${res.summary}"
                } else {
                    false to "No live web summary returned for '${step.parameter}'."
                }
            }
            AgentTool.DATA_PACK_SEARCH -> {
                val matches = dataPackManager.searchKnowledge(step.parameter, maxMatches = 3)
                if (matches.isNotEmpty()) {
                    true to matches.joinToString(" | ")
                } else if (dataPackManager.cachedSourceLabel().isNullOrBlank()) {
                    false to "No local data pack is connected yet. Attach a .txt/.md/.json/.csv file in Settings → Data Files."
                } else {
                    false to "No matching excerpts in connected local data pack."
                }
            }
            AgentTool.TORCH_ON -> {
                val res = connectors.setFlashlight(true)
                res.success to res.message
            }
            AgentTool.TORCH_OFF -> {
                val res = connectors.setFlashlight(false)
                res.success to res.message
            }
            AgentTool.SET_TIMER -> {
                val mins = step.parameter.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 180) ?: 25
                val res = connectors.setTimer(mins * 60, "Goldy AI Agent Timer")
                res.success to res.message
            }
            AgentTool.OPEN_WIFI -> {
                val res = connectors.openWifiSettings()
                res.success to res.message
            }
            AgentTool.OPEN_BLUETOOTH -> {
                val res = connectors.openBluetoothSettings()
                res.success to res.message
            }
            AgentTool.OPEN_YOUTUBE -> {
                val res = connectors.openYouTube(step.parameter)
                res.success to res.message
            }
            AgentTool.OPEN_APP -> {
                val target = step.parameter.trim()
                if (target.isEmpty()) false to "No app name specified."
                else {
                    val res = connectors.launchAppByName(target)
                    res.success to res.message
                }
            }
            AgentTool.REASON -> {
                true to "Synthesized note: ${step.parameter.ifBlank { step.rationale }}"
            }
        }
    }

    fun buildDeviceContextSummary(dataPackName: String?): String {
        val time = SimpleDateFormat("hh:mm a, EEE", Locale.getDefault()).format(Date())
        return buildString {
            append("Time: $time. ")
            append(connectors.getBatterySummary()).append(" ")
            append(connectors.getStorageSummary())
            if (!dataPackName.isNullOrBlank()) {
                append(" Connected data pack: $dataPackName.")
            }
        }
    }

    private fun String.containsAny(vararg words: String): Boolean = words.any { contains(it) }

    private companion object {
        const val PREFS_NAME = "goldy_adaptive_agent"
        const val KEY_LESSONS = "memory_lessons_json"
        const val KEY_TOOL_SCORES = "tool_scores_json"
        const val KEY_AUTO_PILOT = "auto_pilot_enabled"
        const val MAX_LESSONS = 30
    }
}
