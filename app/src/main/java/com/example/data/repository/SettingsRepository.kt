package com.example.data.repository

import android.content.Context
import com.example.data.AppThemeStyle
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.EngineMode
import com.example.data.VoiceTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("goldy_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AssistantSettings> = _settings.asStateFlow()

    private fun load(): AssistantSettings {
        // One-time tune for installs created with the older robotic 0.94 / 1.06 defaults
        val voiceTuned = prefs.getBoolean(KEY_VOICE_TUNED, false)
        var rate = prefs.getFloat(KEY_SPEECH_RATE, 1.00f).coerceIn(0.6f, 1.6f)
        var pitch = prefs.getFloat(KEY_SPEECH_PITCH, 1.00f).coerceIn(0.6f, 1.5f)
        if (!voiceTuned && (kotlin.math.abs(rate - 0.94f) < 0.01f || kotlin.math.abs(pitch - 1.06f) < 0.01f)) {
            rate = 1.00f
            pitch = 1.00f
            prefs.edit().putFloat(KEY_SPEECH_RATE, rate).putFloat(KEY_SPEECH_PITCH, pitch)
                .putBoolean(KEY_VOICE_TUNED, true).apply()
        }
        val legacyDark = prefs.getBoolean(KEY_DARK_THEME, true)
        val loadedTheme = AppThemeStyle.fromCode(prefs.getString(KEY_THEME_STYLE, null), darkFallback = legacyDark)
        return AssistantSettings(
        userName = prefs.getString(KEY_USER_NAME, "Faiz")?.takeIf { it.isNotBlank() } ?: "Faiz",
        wakeWord = prefs.getString(KEY_WAKE_WORD, "Hey Goldy")?.takeIf { it.isNotBlank() } ?: "Hey Goldy",
        language = AssistantLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AssistantLanguage.HINGLISH.code)),
        engineMode = EngineMode.fromCode(prefs.getString(KEY_ENGINE_MODE, EngineMode.HYBRID.code)),
        voiceTone = VoiceTone.fromCode(prefs.getString(KEY_VOICE_TONE, VoiceTone.NORMAL.code)),
        preferredGeminiVoice = prefs.getString(KEY_PREFERRED_GEMINI_VOICE, "Auto")?.ifBlank { "Auto" } ?: "Auto",
        preferredSystemVoice = prefs.getString(KEY_PREFERRED_SYSTEM_VOICE, "Auto")?.ifBlank { "Auto" } ?: "Auto",
        useAiFemaleVoice = prefs.getBoolean(KEY_AI_FEMALE_VOICE, false),
        wakeWordEnabled = prefs.getBoolean(KEY_WAKE_ENABLED, true),
        autoSpeakEnabled = prefs.getBoolean(KEY_AUTO_SPEAK, true),
        subtitlesEnabled = prefs.getBoolean(KEY_SUBTITLES_ENABLED, true),
        speechRate = rate,
        speechPitch = pitch,
        darkTheme = loadedTheme == AppThemeStyle.OBSIDIAN_DARK,
        themeStyle = loadedTheme,
        floatingOverlayEnabled = prefs.getBoolean(KEY_FLOATING_OVERLAY, false),
        autoAnswerCalls = prefs.getBoolean(KEY_AUTO_ANSWER_CALLS, false),
        dataPackUri = prefs.getString(KEY_DATA_PACK_URI, "").orEmpty(),
        dataPackName = prefs.getString(KEY_DATA_PACK_NAME, "").orEmpty(),
        dataPackSizeBytes = prefs.getLong(KEY_DATA_PACK_SIZE, 0L).coerceAtLeast(0L),
        dataPackMimeType = prefs.getString(KEY_DATA_PACK_MIME, "").orEmpty(),
        localAiEndpoint = prefs.getString(KEY_LOCAL_AI_ENDPOINT, DEFAULT_LOCAL_AI_ENDPOINT)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_LOCAL_AI_ENDPOINT,
        geminiApiKey = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty().trim()
        )
    }

    fun update(transform: (AssistantSettings) -> AssistantSettings) {
        val next = transform(_settings.value)
        val clean = next.copy(
            userName = next.userName.trim().ifBlank { "Faiz" },
            wakeWord = next.wakeWord.trim().ifBlank { "Hey Goldy" },
            speechRate = next.speechRate.coerceIn(0.6f, 1.6f),
            speechPitch = next.speechPitch.coerceIn(0.6f, 1.5f),
            darkTheme = next.themeStyle == AppThemeStyle.OBSIDIAN_DARK,
            dataPackSizeBytes = next.dataPackSizeBytes.coerceAtLeast(0L)
        )
        prefs.edit()
            .putString(KEY_USER_NAME, clean.userName)
            .putString(KEY_WAKE_WORD, clean.wakeWord)
            .putString(KEY_LANGUAGE, clean.language.code)
            .putString(KEY_ENGINE_MODE, clean.engineMode.code)
            .putString(KEY_VOICE_TONE, clean.voiceTone.code)
            .putString(KEY_PREFERRED_GEMINI_VOICE, clean.preferredGeminiVoice)
            .putString(KEY_PREFERRED_SYSTEM_VOICE, clean.preferredSystemVoice)
            .putBoolean(KEY_AI_FEMALE_VOICE, clean.useAiFemaleVoice)
            .putBoolean(KEY_WAKE_ENABLED, clean.wakeWordEnabled)
            .putBoolean(KEY_AUTO_SPEAK, clean.autoSpeakEnabled)
            .putBoolean(KEY_SUBTITLES_ENABLED, clean.subtitlesEnabled)
            .putFloat(KEY_SPEECH_RATE, clean.speechRate)
            .putFloat(KEY_SPEECH_PITCH, clean.speechPitch)
            .putBoolean(KEY_DARK_THEME, clean.darkTheme)
            .putString(KEY_THEME_STYLE, clean.themeStyle.code)
            .putBoolean(KEY_FLOATING_OVERLAY, clean.floatingOverlayEnabled)
            .putBoolean(KEY_AUTO_ANSWER_CALLS, clean.autoAnswerCalls)
            .putString(KEY_DATA_PACK_URI, clean.dataPackUri)
            .putString(KEY_DATA_PACK_NAME, clean.dataPackName)
            .putLong(KEY_DATA_PACK_SIZE, clean.dataPackSizeBytes)
            .putString(KEY_DATA_PACK_MIME, clean.dataPackMimeType)
            .putString(KEY_LOCAL_AI_ENDPOINT, clean.localAiEndpoint.trim().ifBlank { DEFAULT_LOCAL_AI_ENDPOINT })
            .putString(KEY_GEMINI_API_KEY, clean.geminiApiKey.trim())
            .apply()
        _settings.value = clean
    }

    private companion object {
        const val DEFAULT_LOCAL_AI_ENDPOINT = "http://127.0.0.1:8080"
        const val KEY_USER_NAME = "user_name"
        const val KEY_WAKE_WORD = "wake_word"
        const val KEY_LANGUAGE = "language"
        const val KEY_ENGINE_MODE = "engine_mode"
        const val KEY_VOICE_TONE = "voice_tone"
        const val KEY_PREFERRED_GEMINI_VOICE = "preferred_gemini_voice"
        const val KEY_PREFERRED_SYSTEM_VOICE = "preferred_system_voice"
        const val KEY_AI_FEMALE_VOICE = "ai_female_voice"
        const val KEY_VOICE_TUNED = "voice_tuned_v153"
        const val KEY_WAKE_ENABLED = "wake_enabled"
        const val KEY_AUTO_SPEAK = "auto_speak"
        const val KEY_SUBTITLES_ENABLED = "subtitles_enabled"
        const val KEY_SPEECH_RATE = "speech_rate"
        const val KEY_SPEECH_PITCH = "speech_pitch"
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_THEME_STYLE = "theme_style"
        const val KEY_FLOATING_OVERLAY = "floating_overlay_enabled"
        const val KEY_AUTO_ANSWER_CALLS = "auto_answer_calls"
        const val KEY_DATA_PACK_URI = "data_pack_uri"
        const val KEY_DATA_PACK_NAME = "data_pack_name"
        const val KEY_DATA_PACK_SIZE = "data_pack_size"
        const val KEY_DATA_PACK_MIME = "data_pack_mime"
        const val KEY_LOCAL_AI_ENDPOINT = "local_ai_endpoint"
        const val KEY_GEMINI_API_KEY = "gemini_api_key"
    }
}
