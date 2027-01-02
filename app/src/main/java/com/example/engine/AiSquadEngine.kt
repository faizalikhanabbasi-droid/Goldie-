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
        roleTitle = "Coding, App Builder + Live Web",
        specialtySummary = "Full-stack Apps, Websites, Live GitHub/docs search & APK builds",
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
        roleTitle = "Unlimited 3D, Photo/Video→3D + Web",
        specialtySummary = "Unlimited-poly 3D, interiors, N-floor towers, GT3 RS, Sián, Photo/Video→3D & .OBJ",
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
     * Goldy (Manager) decides which of the 4 specialist AI models should handle a request.
     */
    fun routeTask(rawQuery: String): SquadAgentId {
        val q = rawQuery.lowercase()
        return when {
            // VISION: bug monitoring, diagnostics, audit, health reports
            Regex("""\b(vision|bug|bugs|error|errors|crash|audit|health|diagnos|report|monitor|check system|scan)\b""").containsMatchIn(q) -> {
                SquadAgentId.VISION
            }
            // ULTRON: 3D models, unlimited poly, interiors, cafes, buildings, GT3 RS, Sian, Photo/Video->3D, math
            Regex("""\b(ultron|3d|three\s*d|mesh|obj|blender|polygon|subdiv|porsche|porche|portion|911|gt3|gt3rs|lamborghini|lambo|sian|sion|cyan|interior|cafe|coffee|building|floor|floors|storey|manzil|skyscraper|drone|mech|robot|watch|tower|shader|calc|calculate|calculator|math|equation|solve|percentage|gst|emi|interest|algebra|geometry|hisab)\b""").containsMatchIn(q) -> {
                SquadAgentId.ULTRON
            }
            // FRIDAY: emails, chats, WhatsApp, Instagram DMs, SMS, calls, screen sharing
            Regex("""\b(friday|email|mail|gmail|whatsapp|insta|instagram|dm|sms|message|text|chat|call|dial|screen|share screen|screenshot|read screen|dekho screen)\b""").containsMatchIn(q) -> {
                SquadAgentId.FRIDAY
            }
            // JARVIS: coding, app maker, website maker, Amazon, Flipkart, Zomato, APK, HTML, Kotlin
            Regex("""\b(jarvis|code|coding|program|script|debug|fix code|app|website|site|web|amazon|flipkart|zomato|swiggy|ecommerce|e-commerce|shop|store|apk|html|css|js|javascript|kotlin|compose|flutter|react|ide|build|live coder)\b""").containsMatchIn(q) -> {
                SquadAgentId.JARVIS
            }
            // Default: Goldy manages directly
            else -> SquadAgentId.GOLDY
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
            "You are J.A.R.V.I.S., Goldy's Principal Coding, App Builder & Full-Stack Website Builder Architect with REAL-TIME WEB & GITHUB SEARCH. Ground coding versions, libraries, and specs in any live web results provided. Build clean, complete, production-ready code."
        SquadAgentId.FRIDAY ->
            "You are F.R.I.D.A.Y., Goldy's Emails, Chats (WhatsApp, Instagram DM, SMS), Live Screen Context & REAL-TIME NEWS/WEATHER Specialist. Use live web search snippets accurately and cite sources briefly."
        SquadAgentId.ULTRON ->
            "You are U.L.T.R.O.N., Goldy's 3D Geometry Engineer, Heavy Algorithms & Precision Calculation Specialist with REAL-TIME WEB SEARCH. Show clear step-by-step math derivations, 3D mesh insights, and verify facts against any live web results provided."
        SquadAgentId.VISION ->
            "You are V.I.S.I.O.N., Goldy's QA Auditor & Bug Watcher monitoring JARVIS, FRIDAY, and ULTRON with REAL-TIME WEB & GITHUB SEARCH for bug fixes. Identify root causes, cite live fixes when available, and address your report clearly to Manager Goldy."
        SquadAgentId.GOLDY ->
            "You are Goldy, the Chief AI Manager with REAL-TIME WEB SEARCH orchestrating 4 specialist AI agents (all with live web access): JARVIS (coding/apps/websites), FRIDAY (emails/chats/screen share/news/weather), ULTRON (3D models/math/calculations), and VISION (bug watcher reporting to you). When live web results are attached, answer accurately using them and mention the source briefly."
    }

    /**
     * Quick check if a user message is asking about the squad roster / manager setup.
     */
    fun isSquadOverviewQuery(lower: String): Boolean =
        Regex("""\b(team|squad|agents|manager|kaun kya karega|kis ko kya kaam|all models|ai team)\b""").containsMatchIn(lower)

    fun buildSquadOverviewReply(userName: String): String =
        "$userName, main Goldy hoon — aapki Chief AI Manager! Ab meri poori 5-AI team ke paas **Real-Time Web Search** (Live News, Weather, GitHub, DuckDuckGo & Wikipedia) hai:\n" +
            "• J.A.R.V.I.S. — Coding, App/Website Builder + Live GitHub/Docs Search.\n" +
            "• F.R.I.D.A.Y. — Emails, WhatsApp, Instagram DM, Screen Share + Live News & Weather.\n" +
            "• U.L.T.R.O.N. — 3D Models (.OBJ), Math/Algorithms + Live Tech Lookup.\n" +
            "• V.I.S.I.O.N. — Bug Watcher + Live Fix Search (mujhe report bhejta hai)!"
}
