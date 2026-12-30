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
    data object GitHubSkills : SubScreen
    data object AppLauncher : SubScreen
    data class ProjectViewer(val projectId: Long) : SubScreen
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
    SMS_MESSAGES("sms", "Communication"),
    WHATSAPP("whatsapp", "Communication"),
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

data class AssistantSettings(
    val userName: String = "Faiz",
    val wakeWord: String = "Hey Goldy",
    val language: AssistantLanguage = AssistantLanguage.HINGLISH,
    val engineMode: EngineMode = EngineMode.HYBRID,
    val wakeWordEnabled: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val darkTheme: Boolean = true
)

sealed interface AsyncResultState<out T> {
    data object Idle : AsyncResultState<Nothing>
    data object Loading : AsyncResultState<Nothing>
    data class Success<T>(val data: T) : AsyncResultState<T>
    data class Error(val message: String) : AsyncResultState<Nothing>
}
