package com.example.data

enum class AssistantLanguage(
    val code: String,
    val displayName: String,
    val shortLabel: String,
    val speechLocaleTag: String,
    val ttsLocaleTag: String
) {
    ENGLISH(
        code = "en",
        displayName = "English",
        shortLabel = "EN",
        speechLocaleTag = "en-IN",
        ttsLocaleTag = "en-IN"
    ),
    HINDI(
        code = "hi",
        displayName = "हिन्दी (Hindi)",
        shortLabel = "HI",
        speechLocaleTag = "hi-IN",
        ttsLocaleTag = "hi-IN"
    ),
    HINGLISH(
        code = "hinglish",
        displayName = "Hinglish",
        shortLabel = "HN",
        speechLocaleTag = "en-IN",
        ttsLocaleTag = "en-IN"
    );

    companion object {
        fun fromCode(code: String?): AssistantLanguage =
            entries.firstOrNull { it.code == code } ?: HINGLISH
    }
}

enum class EngineMode(val code: String, val label: String) {
    HYBRID("hybrid", "Hybrid AI"),
    OFFLINE_ONLY("offline", "Offline Local");

    companion object {
        fun fromCode(code: String?): EngineMode =
            entries.firstOrNull { it.code == code } ?: HYBRID
    }
}

enum class MainTab {
    VOICE,
    CONNECTORS,
    SKILLS,
    SETTINGS
}

sealed interface SubScreen {
    data object AppMaker : SubScreen
    data object WebsiteMaker : SubScreen
    data object CodingAssistant : SubScreen
    data object CalculatorStudio : SubScreen
    data object DeepResearchStudio : SubScreen
    data class ImageCreatorStudio(val initialPrompt: String = "") : SubScreen
    data class Model3DStudio(val initialModelId: String = "porsche") : SubScreen
    data object AutomationStudio : SubScreen
    data object AdaptiveAgentStudio : SubScreen
    data object PhoneUseAgent : SubScreen
    data object LiveCoder : SubScreen
    data object GitHubSkills : SubScreen
    data object AppLauncher : SubScreen
    data object ApkConverter : SubScreen
    data object StyleRemix : SubScreen
    data class ThreeDStudio(val initialPrompt: String = "") : SubScreen
    data object VideoStudio : SubScreen
    data class WebAppPlayer(val title: String, val htmlContent: String) : SubScreen
    data class ProjectViewer(val projectId: Long) : SubScreen
    data object SmartConnectHub : SubScreen
    data object TermuxTerminal : SubScreen
    data object ExpansionPack : SubScreen
}

sealed interface VoiceListenState {
    data object Idle : VoiceListenState
    data object WakeListening : VoiceListenState
    data object ActiveListening : VoiceListenState
    data object Processing : VoiceListenState
    data object Speaking : VoiceListenState
    data class Error(val message: String) : VoiceListenState
}

enum class ConnectorId(
    val key: String,
    val category: String
) {
    PHONE_DIALER("dialer", "Communication"),
    CALL_MANAGER("call_manager", "Communication"),
    SMS_MESSAGES("sms", "Communication"),
    WHATSAPP("whatsapp", "Communication"),
    INSTAGRAM("instagram", "Communication"),
    EMAIL("email", "Communication"),
    ALARMS("alarms", "Time & Planning"),
    CALENDAR("calendar", "Time & Planning"),
    FLASHLIGHT("flashlight", "Device Controls"),
    BATTERY_INFO("battery", "Device Controls"),
    WIFI_SETTINGS("wifi", "Device Controls"),
    BLUETOOTH_SETTINGS("bluetooth", "Device Controls"),
    SYSTEM_SETTINGS("settings", "Device Controls"),
    CAMERA("camera", "Media & Web"),
    MAPS("maps", "Media & Web"),
    YOUTUBE("youtube", "Media & Web"),
    WEB_SEARCH("web_search", "Media & Web"),
    APP_LAUNCHER("app_launcher", "Apps")
}

data class ConnectorDescriptor(
    val id: ConnectorId,
    val title: String,
    val description: String,
    val isEnabled: Boolean,
    val isAvailable: Boolean,
    val statusBadge: String
)

data class LaunchableApp(
    val label: String,
    val packageName: String
)

data class GitHubRepoResult(
    val fullName: String,
    val name: String,
    val description: String,
    val htmlUrl: String,
    val stars: Int,
    val language: String
)

enum class VoiceTone(
    val code: String,
    val displayName: String,
    val geminiVoiceName: String,
    val description: String
) {
    NORMAL(
        code = "normal",
        displayName = "Normal",
        geminiVoiceName = "Aoede",
        description = "Warm, natural everyday female voice"
    ),
    POLITE(
        code = "polite",
        displayName = "Polite",
        geminiVoiceName = "Leda",
        description = "Soft, gentle & respectful female voice"
    ),
    FLIRTY(
        code = "flirty",
        displayName = "Flirty",
        geminiVoiceName = "Zephyr",
        description = "Playful, teasing & charming female voice"
    ),
    ANGRY(
        code = "angry",
        displayName = "Angry",
        geminiVoiceName = "Kore",
        description = "Sassy, dramatic & annoyed female voice"
    );

    companion object {
        fun fromCode(code: String?): VoiceTone =
            entries.firstOrNull { it.code == code } ?: NORMAL
    }
}

enum class GeminiStudioVoice(
    val voiceId: String,
    val displayName: String,
    val subtitle: String
) {
    AUTO("Auto", "Auto (Tone Match)", "Matches Normal / Polite / Flirty / Angry mood"),
    AOEDE("Aoede", "Aoede • Female", "Breezy, natural studio female"),
    KORE("Kore", "Kore • Female", "Warm, expressive & confident"),
    ZEPHYR("Zephyr", "Zephyr • Female", "Bright, upbeat & lively"),
    LEDA("Leda", "Leda • Female", "Soft, youthful & gentle"),
    PUCK("Puck", "Puck • Male", "Friendly, energetic & crisp"),
    CHARON("Charon", "Charon • Male", "Deep, calm & cinematic"),
    FENRIR("Fenrir", "Fenrir • Male", "Bold, Jarvis-like authority");

    companion object {
        fun fromId(id: String?): GeminiStudioVoice =
            entries.firstOrNull { it.voiceId.equals(id?.trim(), ignoreCase = true) } ?: AUTO
    }
}

data class DeviceTtsVoiceInfo(
    val voiceName: String,
    val displayTitle: String,
    val languageLabel: String,
    val isOfflineReady: Boolean,
    val qualityScore: Int
)

enum class AppThemeStyle(
    val code: String,
    val displayName: String,
    val subtitle: String
) {
    OBSIDIAN_DARK("obsidian", "Obsidian Glass", "Deep black frosted glass"),
    MOCHA_CREAM("mocha_cream", "Mocha Cream", "Ice-cream brown & warm cream"),
    SKY_FROST("sky_frost", "Sky & Navy", "Sky blue, crisp white & dark blue"),
    CLEAN_LIGHT("clean_light", "Ivory Frost", "Soft pure white glass");

    companion object {
        fun fromCode(code: String?, darkFallback: Boolean = true): AppThemeStyle =
            entries.firstOrNull { it.code == code }
                ?: if (darkFallback) OBSIDIAN_DARK else CLEAN_LIGHT
    }
}

data class AssistantSettings(
    val userName: String = "Faiz",
    val wakeWord: String = "Hey Goldy",
    val language: AssistantLanguage = AssistantLanguage.HINGLISH,
    val engineMode: EngineMode = EngineMode.HYBRID,
    val voiceTone: VoiceTone = VoiceTone.NORMAL,
    val preferredGeminiVoice: String = "Auto",
    val preferredSystemVoice: String = "Auto",
    val useAiFemaleVoice: Boolean = false,
    val wakeWordEnabled: Boolean = true,
    val autoSpeakEnabled: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val speechRate: Float = 1.00f,
    val speechPitch: Float = 1.00f,
    val darkTheme: Boolean = true,
    val themeStyle: AppThemeStyle = AppThemeStyle.OBSIDIAN_DARK,
    val floatingOverlayEnabled: Boolean = false,
    val autoAnswerCalls: Boolean = false,
    val dataPackUri: String = "",
    val dataPackName: String = "",
    val dataPackSizeBytes: Long = 0L,
    val dataPackMimeType: String = "",
    val localAiEndpoint: String = "http://127.0.0.1:8080",
    val geminiApiKey: String = ""
)

sealed interface AsyncResultState<out T> {
    data object Idle : AsyncResultState<Nothing>
    data object Loading : AsyncResultState<Nothing>
    data class Success<T>(val data: T) : AsyncResultState<T>
    data class Error(val message: String) : AsyncResultState<Nothing>
}

data class CalculationResult(
    val expression: String,
    val answer: String,
    val steps: List<String>,
    val category: String,
    val formulaOrExplanation: String = ""
)

data class DeepResearchResult(
    val query: String,
    val executiveSummary: String,
    val keyFindings: List<String>,
    val detailedAnalysis: String,
    val sources: List<String>
)

data class ImageCreationResult(
    val prompt: String,
    val bitmap: android.graphics.Bitmap,
    val timestamp: Long = System.currentTimeMillis()
)

enum class LiveCoderViewMode {
    CODE,
    PREVIEW,
    SPLIT
}

data class LiveCoderUiState(
    val prompt: String = "",
    val stylePreset: String = "Obsidian Gold",
    val htmlCode: String = "",
    val isStreaming: Boolean = false,
    val engineBadge: String = "CODEX • R1",
    val charsPerSec: Int = 0,
    val elapsedMs: Long = 0L,
    val lineCount: Int = 0,
    val viewMode: LiveCoderViewMode = LiveCoderViewMode.CODE,
    val statusMessage: String = "Ready — Sir, mujhse seedha baat karke koi bhi app/website banwayein.",
    val errorMessage: String? = null,
    val savedProjectId: Long? = null,
    val reasoningSteps: List<String> = emptyList(),
    val toolLogs: List<com.example.engine.JarvisAgenticEngine.JarvisToolLog> = emptyList(),
    val verifiedCalculations: List<String> = emptyList(),
    val workspaceFiles: List<com.example.engine.FullStackProjectGenerator.ProjectFile> = emptyList(),
    val selectedFilePath: String = "index.html",
    val auditDiagnostics: List<String> = emptyList(),
    val auditIssueCount: Int = 0
)

