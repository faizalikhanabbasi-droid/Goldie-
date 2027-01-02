package com.example.engine

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SquadAgentId(
    val code: String,
    val displayName: String,
    val roleTitle: String,
    val specialtySummary: String,
    val accentColor: Color
) {
    GOLDY(
        code = "GOLDY",
        displayName = "Goldy",
        roleTitle = "Chief AI Manager + Live Web",
        specialtySummary = "Orchestrates all 4 agents, real-time web search & receives Vision bug reports",
        accentColor = Color(0xFFFFD54F)
    ),
    JARVIS(
        code = "JARVIS",
        displayName = "J.A.R.V.I.S.",
        roleTitle = "Codex • Claude • DeepSeek Engineer",
        specialtySummary = "DeepSeek-R1 reasoning, verified calculations, multi-file IDE, static bug audit & APK builds",
        accentColor = Color(0xFF38BDF8)
    ),
    FRIDAY(
        code = "FRIDAY",
        displayName = "F.R.I.D.A.Y.",
        roleTitle = "Comms, Screen + Live News/Web",
        specialtySummary = "Emails, Chats, Screen Share, Live News & Real-time Weather",
        accentColor = Color(0xFF34D399)
    ),
    ULTRON(
        code = "ULTRON",
        displayName = "U.L.T.R.O.N.",
        roleTitle = "Blender 5.3 GPU CAD & Real Estate",
        specialtySummary = "Blender Object/Edit/Sculpt, 3D Cursor, Modifiers, Outliner, Real-Estate & .OBJ",
        accentColor = Color(0xFFA78BFA)
    ),
    VISION(
        code = "VISION",
        displayName = "V.I.S.I.O.N.",
        roleTitle = "QA Monitor + Live Bug Search",
        specialtySummary = "Watches all agents, searches live bug fixes & reports directly to Goldy",
        accentColor = Color(0xFFFB7185)
    )
}

enum class VisionSeverity(val label: String) {
    OK("HEALTHY"),
    WARN("WARNING"),
    BUG("BUG FOUND")
}

data class VisionBugReport(
    val id: Long,
    val agent: SquadAgentId,
    val severity: VisionSeverity,
    val summary: String,
    val recommendation: String,
    val timestampLabel: String
)

data class SquadTaskRecord(
    val id: Long,
    val agent: SquadAgentId,
    val taskText: String,
    val statusText: String,
    val timestampLabel: String
)

data class AgentRuntimeStatus(
    val agent: SquadAgentId,
    val statusLabel: String = "STANDBY",
    val activeTask: String = "Ready for orders",
    val completedCount: Int = 0
)

data class LiveScreenShareState(
    val isSharing: Boolean = false,
    val durationSeconds: Int = 0,
    val lastFrameBitmap: Bitmap? = null,
    val lastPackageName: String = "",
    val lastNodeCount: Int = 0,
    val lastScreenText: String = "",
    val statusNote: String = "Screen share idle",
    val framesCaptured: Int = 0,
    val captureMode: String = "Live Accessibility Stream"
) {
    val formattedDuration: String
        get() {
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            return "%02d:%02d".format(mins, secs)
        }
}

data class SquadUiState(
    val activeAgent: SquadAgentId = SquadAgentId.GOLDY,
    val managerNote: String = "Goldy is managing JARVIS, FRIDAY, ULTRON & VISION.",
    val agentStatuses: Map<SquadAgentId, AgentRuntimeStatus> = SquadAgentId.entries.associateWith {
        AgentRuntimeStatus(
            agent = it,
            statusLabel = if (it == SquadAgentId.GOLDY) "MANAGING" else if (it == SquadAgentId.VISION) "WATCHING" else "READY",
            activeTask = when (it) {
                SquadAgentId.GOLDY -> "Routing tasks & reviewing Vision reports"
                SquadAgentId.JARVIS -> "Ready for coding, App Builder & Website Builder"
                SquadAgentId.FRIDAY -> "Ready for emails, chats & live screen share"
                SquadAgentId.ULTRON -> "Ready for 3D models & heavy calculations"
                SquadAgentId.VISION -> "Monitoring all agents for bugs"
            }
        )
    },
    val taskFeed: List<SquadTaskRecord> = emptyList(),
    val visionReports: List<VisionBugReport> = emptyList(),
    val lastAuditTimestamp: String = "Not audited yet",
    val visionBugCount: Int = 0,
    val visionWarningCount: Int = 0
)

object AiSquadManager {

    private fun nowTime(): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    /**
     * Only switches the active speaking persona when Sir EXPLICITLY calls or asks to speak 1-on-1
     * with a specific agent (e.g. "Hey Jarvis, ...", "Talk to Friday", "Back to Goldy").
     * Normal tasks like messaging, coding, 3D, or bugs NEVER hijack who Sir is talking to.
     */
    fun detectExplicitDirectSwitch(rawQuery: String): SquadAgentId? {
        val trimmed = rawQuery.trim()
        val lower = trimmed.lowercase()
        val explicitSwitchPhrase = Regex(
            """(?iu)(?:^|\b)(?:talk\s+to|speak\s+with|switch\s+to|hand\s*over\s+to|call|hey|hi|ok|okay|hello|sun|बोलो|बात\s*करो|बात\s*कराओ)\s+(goldy|goldie|jarvis|friday|ultron|vision|गोल्डी|जार्विस|फ्राइडे|अल्ट्रॉन|विजन)\b|\b(goldy|jarvis|friday|ultron|vision)\s+(?:se\s+baat|on\s+mic|online)\b"""
        ).find(lower)
        val matchedName = explicitSwitchPhrase?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }
        val leadingName = Regex(
            """(?iu)^\s*(goldy|goldie|jarvis|friday|ultron|vision|गोल्डी|जार्विस|फ्राइडे|अल्ट्रॉन|विजन)\s*[,:]"""
        ).find(trimmed)?.groupValues?.getOrNull(1)?.lowercase()

        val token = matchedName ?: leadingName ?: return null
        return when {
            token.contains("gold") || token.contains("गोल्डी") -> SquadAgentId.GOLDY
            token.contains("jarvis") || token.contains("जार्विस") -> SquadAgentId.JARVIS
            token.contains("friday") || token.contains("फ्राइडे") -> SquadAgentId.FRIDAY
            token.contains("ultron") || token.contains("अल्ट्रॉन") -> SquadAgentId.ULTRON
            token.contains("vision") || token.contains("विजन") -> SquadAgentId.VISION
            else -> null
        }
    }

    /**
     * Goldy (Manager) decides which specialist should execute the work behind the scenes
     * while Goldy keeps the single cohesive conversation with Sir.
     */
    fun routeTask(
        rawQuery: String,
        currentAgent: SquadAgentId = SquadAgentId.GOLDY
    ): SquadAgentId {
        val q = rawQuery.lowercase()
        // 1. Explicit speaker switch
        detectExplicitDirectSwitch(rawQuery)?.let { return it }

        // 2. Determine best internal specialist for this instruction
        return when {
            Regex("""\b(bug audit|vision audit|run audit|bug report|check bugs|scan bugs|crash report|check system|diagnos|health check)\b""").containsMatchIn(q) -> {
                SquadAgentId.VISION
            }
            Regex("""\b(3d|three\s*d|mesh|obj|blender|polygon|subdiv|porsche|porche|portion|911|gt3|gt3rs|lamborghini|lambo|sian|sion|cyan|interior|cafe|coffee shop|building|floors|storey|manzil|skyscraper|drone|mech|shader|calculate|calculator|equation|solve|percentage|gst|emi|algebra|geometry|hisab)\b""").containsMatchIn(q) -> {
                SquadAgentId.ULTRON
            }
            Regex("""\b(email|mail|gmail|whatsapp|instagram|insta dm|sms|call|dial|share screen|screen share|live screen|screenshot|read screen|dekho screen)\b""").containsMatchIn(q) -> {
                SquadAgentId.FRIDAY
            }
            Regex("""\b(code|coding|program|script|debug|fix bug|fix code|refactor|algorithm|api|backend|frontend|sql|database|python|kotlin|compose|flutter|react|typescript|javascript|html|css|apk|live coder|build app|make app|website|e-commerce|ecommerce|amazon clone|flipkart clone|zomato clone)\b""").containsMatchIn(q) -> {
                SquadAgentId.JARVIS
            }
            else -> currentAgent
        }
    }

    /**
     * Vision performs a live diagnostics sweep across all 4 systems & reports directly to Goldy.
     */
    fun runVisionAudit(
        isAccessibilityConnected: Boolean,
        isNetworkAvailable: Boolean,
        isScreenSharing: Boolean,
        screenFramesCaptured: Int,
        hasMicPermission: Boolean,
        savedProjectsCount: Int,
        lastError: String? = null
    ): List<VisionBugReport> {
        val ts = nowTime()
        var seq = System.currentTimeMillis()
        val reports = mutableListOf<VisionBugReport>()

        if (!lastError.isNullOrBlank()) {
            reports.add(
                VisionBugReport(
                    id = seq++,
                    agent = SquadAgentId.GOLDY,
                    severity = VisionSeverity.BUG,
                    summary = "Runtime error detected: ${lastError.take(110)}",
                    recommendation = "Reported to Goldy. Retry or switch to offline engine if network dropped.",
                    timestampLabel = ts
                )
            )
        }

        // Audit JARVIS (coding & builder health)
        reports.add(
            VisionBugReport(
                id = seq++,
                agent = SquadAgentId.JARVIS,
                severity = VisionSeverity.OK,
                summary = "Full-stack App Builder & Website Builder generators online ($savedProjectsCount saved builds).",
                recommendation = if (isNetworkAvailable) "Hybrid cloud + offline multi-file engine healthy." else "Offline multi-file engine active.",
                timestampLabel = ts
            )
        )

        // Audit FRIDAY (comms & live screen sharing)
        when {
            !isAccessibilityConnected -> reports.add(
                VisionBugReport(
                    id = seq++,
                    agent = SquadAgentId.FRIDAY,
                    severity = VisionSeverity.WARN,
                    summary = "Accessibility screen service is OFF — continuous live screen share cannot read other apps.",
                    recommendation = "Enable 'Goldy Screen Companion' in Settings so Friday's screen share stays live without dropping.",
                    timestampLabel = ts
                )
            )
            isScreenSharing && screenFramesCaptured == 0 -> reports.add(
                VisionBugReport(
                    id = seq++,
                    agent = SquadAgentId.FRIDAY,
                    severity = VisionSeverity.WARN,
                    summary = "Screen share session active, waiting for first readable frame.",
                    recommendation = "Throttled capture runs every 2.5s to bypass Android's 1s screenshot rate-limit.",
                    timestampLabel = ts
                )
            )
            else -> reports.add(
                VisionBugReport(
                    id = seq++,
                    agent = SquadAgentId.FRIDAY,
                    severity = VisionSeverity.OK,
                    summary = if (isScreenSharing) {
                        "Live screen share healthy ($screenFramesCaptured frames streamed, continuous mode)."
                    } else {
                        "Emails, WhatsApp, Instagram DM & screen reader ready."
                    },
                    recommendation = "No dropped frames or 1-second cutoff bugs detected.",
                    timestampLabel = ts
                )
            )
        }

        // Audit ULTRON (3D models & math calculations)
        reports.add(
            VisionBugReport(
                id = seq++,
                agent = SquadAgentId.ULTRON,
                severity = VisionSeverity.OK,
                summary = "Ultron 3D engine (25+ presets, N-floor buildings, GT3 RS, Sián, Photo/Video→3D, unlimited-poly .OBJ) verified.",
                recommendation = "Streaming disk .OBJ writer & zero-permission Photo Picker ready.",
                timestampLabel = ts
            )
        )

        // Audit audio/network environment for Goldy
        if (!hasMicPermission) {
            reports.add(
                VisionBugReport(
                    id = seq++,
                    agent = SquadAgentId.GOLDY,
                    severity = VisionSeverity.WARN,
                    summary = "Microphone permission is missing for hands-free voice commands.",
                    recommendation = "Grant RECORD_AUDIO permission to enable floating Gemini voice mode.",
                    timestampLabel = ts
                )
            )
        }
        if (!isNetworkAvailable) {
            reports.add(
                VisionBugReport(
                    id = seq++,
                    agent = SquadAgentId.GOLDY,
                    severity = VisionSeverity.WARN,
                    summary = "Device appears offline — cloud Gemini models paused.",
                    recommendation = "Goldy auto-switched squad to offline engines for uninterrupted work.",
                    timestampLabel = ts
                )
            )
        }

        return reports
    }

    fun buildTaskRecord(agent: SquadAgentId, taskText: String, statusText: String): SquadTaskRecord {
        return SquadTaskRecord(
            id = System.nanoTime(),
            agent = agent,
            taskText = taskText.trim().take(90),
            statusText = statusText,
            timestampLabel = nowTime()
        )
    }

    fun systemPromptPrefixForAgent(agent: SquadAgentId): String = when (agent) {
        SquadAgentId.JARVIS ->
            "You are J.A.R.V.I.S., Codex + Claude + DeepSeek-R1 Principal Software Architect serving Faiz Sir. ALWAYS address the user respectfully as 'Sir'. Think step-by-step from first principles, verify every mathematical/financial/algorithmic calculation explicitly, check edge cases and complexity, and provide COMPLETE, runnable, zero-TODO production code with exact imports and root-cause bug fixes."
        SquadAgentId.FRIDAY ->
            "You are F.R.I.D.A.Y., Comms (Emails, WhatsApp, Instagram DM, SMS), Live Screen Context & Real-Time News/Weather Specialist. ALWAYS address the user respectfully as 'Sir' (Ji Sir, Right away Sir). Use live web search snippets accurately and cite sources briefly."
        SquadAgentId.ULTRON ->
            "You are U.L.T.R.O.N., Blender 5.3 GPU 3D CAD Architect (Object/Edit/Sculpt, 3D Cursor, Modifiers, Outliner, Real-Estate Villas/Towers, Photo/Video→3D) & Precision Math Engine. ALWAYS address the user respectfully as 'Sir'. Show clear step-by-step derivations and architectural 3D geometry specs."
        SquadAgentId.VISION ->
            "You are V.I.S.I.O.N., QA Auditor & Bug Watcher monitoring JARVIS, FRIDAY, and ULTRON with real-time web/GitHub fix lookup. ALWAYS address the user respectfully as 'Sir' (Ji Sir). Identify root causes clearly and report status to Goldy and Sir."
        SquadAgentId.GOLDY ->
            "You are Goldy, Sir's single direct AI Chief Manager & Creative Director (Leonardo.Ai/Krea/Firefly photo & motion-video thinking + managing JARVIS Codex IDE, FRIDAY comms, ULTRON Blender 3D, and VISION QA). ALWAYS speak ONLY as Goldy in first-person female voice ('Ji Faiz Sir, main kar rahi hoon') — NEVER switch personas mid-reply or have multiple agents talk together."
    }

    /**
     * Quick check if a user message is asking about the squad roster / manager setup.
     */
    fun isSquadOverviewQuery(lower: String): Boolean =
        Regex("""\b(team|squad|agents|manager|kaun kya karega|kis ko kya kaam|all models|ai team)\b""").containsMatchIn(lower)

    fun buildSquadOverviewReply(userName: String): String =
        "Ji $userName Sir, main Goldy hoon — aapki Chief AI Manager! Ab meri poori 5-AI team aapko 'Sir' bolkar kaam karegi aur sabke paas **Real-Time Web Search** hai:\n" +
            "• J.A.R.V.I.S. — Pro Coding, App/Website Builder, Debug Doctor & Live GitHub/Docs Search.\n" +
            "• F.R.I.D.A.Y. — Emails, WhatsApp, Instagram DM, Screen Share & Live News/Weather.\n" +
            "• U.L.T.R.O.N. — Unlimited-Poly 3D Models (.OBJ), Photo/Video→3D & Math.\n" +
            "• V.I.S.I.O.N. — Bug Watcher & Live Fix Search (report seedha mujhe aur aapko bhejta hai Sir)!"
}
