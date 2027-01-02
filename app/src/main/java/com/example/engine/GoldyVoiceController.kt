package com.example.engine

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.DeviceTtsVoiceInfo
import com.example.data.VoiceTone
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "GoldyVoiceController"

/**
 * Shared speaker-to-mic echo shield used by both the main Goldy app and the floating overlay.
 * Prevents the SpeechRecognizer from transcribing Goldy's own TTS speaker output and
 * submitting it back as a fake user message ("ye jo bol raha hai woh khud likh raha hai").
 */
object VoiceEchoGuard {
    private const val ECHO_WINDOW_MS = 22_000L
    private const val MAX_RECENT_REPLIES = 4
    private val recentLock = Any()
    private val recentSpoken = ArrayDeque<String>()

    @Volatile
    var isSpeakingNow: Boolean = false
        private set

    @Volatile
    var lastSpokenEndedAtMs: Long = 0L
        private set

    private fun normalize(text: String): String = text
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun markSpeakingStarted(text: String) {
        isSpeakingNow = true
        val norm = normalize(text)
        if (norm.length >= 6) {
            synchronized(recentLock) {
                recentSpoken.removeAll { it == norm }
                recentSpoken.addLast(norm)
                while (recentSpoken.size > MAX_RECENT_REPLIES) {
                    recentSpoken.removeFirst()
                }
            }
        }
    }

    fun markSpeakingEnded() {
        isSpeakingNow = false
        lastSpokenEndedAtMs = System.currentTimeMillis()
    }

    fun isSelfEcho(heardRaw: String): Boolean {
        val heardNorm = normalize(heardRaw)
        if (heardNorm.isBlank()) return false
        val elapsed = System.currentTimeMillis() - lastSpokenEndedAtMs
        // Never allow mic text while speaker is actively playing
        if (isSpeakingNow) return true
        if (elapsed > ECHO_WINDOW_MS) return false

        val snapshot = synchronized(recentLock) { recentSpoken.toList() }
        if (snapshot.isEmpty()) return false

        val heardWords = heardNorm.split(" ").filter { it.length >= 2 }
        for (spoken in snapshot) {
            if (heardNorm.length >= 12 && (spoken.contains(heardNorm) || heardNorm.contains(spoken))) {
                return true
            }
            if (heardWords.size >= 4) {
                val spokenWords = spoken.split(" ").filter { it.length >= 2 }.toSet()
                val matched = heardWords.count { it in spokenWords }
                if (matched.toDouble() / heardWords.size.toDouble() >= 0.42) {
                    return true
                }
                // Detect any 4-consecutive-word echo snippet
                for (i in 0..heardWords.size - 4) {
                    val ngram = "${heardWords[i]} ${heardWords[i + 1]} ${heardWords[i + 2]} ${heardWords[i + 3]}"
                    if (spoken.contains(ngram)) return true
                }
            }
        }
        return false
    }
}

interface VoiceCallbacks {
    fun onRmsChanged(rmsDb: Float)
    fun onPartialText(text: String)
    fun onFinalText(text: String, wasWakeMode: Boolean)
    fun onListeningStarted(isWakeMode: Boolean)
    fun onListeningError(message: String, shouldRestartWake: Boolean)
    fun onListeningErrorCode(errorCode: Int, message: String, shouldRestartWake: Boolean) {
        onListeningError(message, shouldRestartWake)
    }
    fun onSpeakingStateChanged(speaking: Boolean)
}

class GoldyVoiceController(
    private val context: Context,
    private val callbacks: VoiceCallbacks
) : TextToSpeech.OnInitListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var usingGoogleEngine = true
    private var currentLanguage: AssistantLanguage = AssistantLanguage.HINGLISH
    private var speechRate: Float = 1.00f
    private var speechPitch: Float = 1.00f
    private var currentTone: VoiceTone = VoiceTone.NORMAL
    private var currentSystemVoiceName: String = "Auto"
    private var isListening = false
    private var currentWakeMode = false
    private var currentSelectedVoiceName: String = "Auto"
    private var configDirty = true
    private var preferOfflineNextWake = false
    private var consecutiveWakeNetworkErrors = 0
    private var mediaPlayer: MediaPlayer? = null
    private var activeSessionId: Long = 0L
    private var playbackCancelled = AtomicBoolean(false)
    var onVoicesLoaded: ((List<DeviceTtsVoiceInfo>) -> Unit)? = null
    private var currentTempFile: File? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null

    companion object {
        const val GOOGLE_TTS_ENGINE = "com.google.android.tts"
        @Volatile var activeInstance: GoldyVoiceController? = null
        @Volatile var onBeforeAppVoice: (() -> Unit)? = null

        fun releaseActiveVoiceHardware() {
            activeInstance?.stopSpeaking()
            activeInstance?.stopListening()
        }

        fun openAndroidTtsSettings(ctx: Context) {
            runCatching {
                val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                ctx.startActivity(intent)
            }.onFailure {
                runCatching {
                    val intent = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    ctx.startActivity(intent)
                }
            }
        }
    }

    init {
        activeInstance = this
        cleanupOldTtsCache()
        initTtsEngine()
    }

    private fun cleanupOldTtsCache() {
        runCatching {
            context.cacheDir.listFiles { _, name -> name.startsWith("goldy_tts_") }
                ?.forEach { it.delete() }
        }
    }

    private fun initTtsEngine() {
        runCatching {
            usingGoogleEngine = true
            // Explicitly bind to Google Speech Services / Google Voice engine
            tts = TextToSpeech(context.applicationContext, this, GOOGLE_TTS_ENGINE)
            Log.d(TAG, "Initializing TTS with Google Voice engine ($GOOGLE_TTS_ENGINE)")
        }.onFailure { err ->
            Log.w(TAG, "Google TTS engine unavailable, falling back to default TTS", err)
            usingGoogleEngine = false
            runCatching {
                tts = TextToSpeech(context.applicationContext, this)
            }.onFailure { Log.e(TAG, "Default TTS init failed", it) }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            configureAudioRouting()
            applyTtsConfig()
            setupProgressListener()
            val voicesList = getAvailableSystemVoices()
            mainHandler.post { onVoicesLoaded?.invoke(voicesList) }
            Log.d(TAG, "TTS initialized successfully (Google Engine: $usingGoogleEngine, Voices: ${voicesList.size}, Selected: $currentSelectedVoiceName)")
        } else {
            Log.w(TAG, "TTS init failed with status=$status (wasGoogle=$usingGoogleEngine)")
            if (usingGoogleEngine) {
                // If Google engine failed, gracefully retry with system default
                usingGoogleEngine = false
                runCatching {
                    tts?.shutdown()
                    tts = TextToSpeech(context.applicationContext, this)
                }
            }
        }
    }

    private fun mediaAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .build()

    private fun configureAudioRouting() {
        runCatching {
            tts?.setAudioAttributes(mediaAudioAttributes())
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(mediaAudioAttributes())
                    .setOnAudioFocusChangeListener { }
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }

    private fun setupProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                VoiceEchoGuard.markSpeakingStarted("")
                mainHandler.post { callbacks.onSpeakingStateChanged(true) }
            }

            override fun onDone(utteranceId: String?) {
                val isFinal = utteranceId == null ||
                    utteranceId.endsWith("_final") ||
                    utteranceId.contains("_final_") ||
                    utteranceId.startsWith("goldy_single")
                if (isFinal) {
                    VoiceEchoGuard.markSpeakingEnded()
                    abandonAudioFocus()
                    mainHandler.post { callbacks.onSpeakingStateChanged(false) }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                VoiceEchoGuard.markSpeakingEnded()
                abandonAudioFocus()
                mainHandler.post { callbacks.onSpeakingStateChanged(false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                VoiceEchoGuard.markSpeakingEnded()
                abandonAudioFocus()
                mainHandler.post { callbacks.onSpeakingStateChanged(false) }
            }
        })
    }

    fun getAvailableSystemVoices(): List<DeviceTtsVoiceInfo> {
        val engine = tts ?: return emptyList()
        val rawVoices = runCatching { engine.voices }.getOrNull()?.toList().orEmpty()
        if (rawVoices.isEmpty()) return emptyList()

        return rawVoices
            .asSequence()
            .distinctBy { it.name }
            .map { v ->
                val n = v.name.lowercase()
                val langCode = v.locale.language.lowercase()
                val countryCode = v.locale.country.uppercase()
                val langDisplay = buildString {
                    val base = when (langCode) {
                        "hi" -> "Hindi"
                        "en" -> "English"
                        "ur" -> "Urdu"
                        "pa" -> "Punjabi"
                        "bn" -> "Bengali"
                        "ta" -> "Tamil"
                        "te" -> "Telugu"
                        "mr" -> "Marathi"
                        else -> v.locale.getDisplayLanguage(Locale.ENGLISH).ifBlank { langCode.uppercase() }
                    }
                    append(base)
                    if (countryCode.isNotBlank()) append(" ($countryCode)")
                }
                val genderOrTag = when {
                    n.contains("#female") || n.contains("_female") || n.contains("-female") ||
                        n.contains("-x-enc") || n.contains("-x-ena") || n.contains("-x-ene") ||
                        n.contains("-x-hia") || n.contains("-x-hic") || n.contains("-x-sfb") ||
                        n.contains("-x-iob") || n.contains("-x-iom") || n.contains("wavenet-a") ||
                        n.contains("wavenet-c") || n.contains("wavenet-e") -> "Female"
                    n.contains("#male") || n.contains("_male") || n.contains("-male") ||
                        n.contains("-x-end") || n.contains("-x-hid") || n.contains("-x-sfg") ||
                        n.contains("-x-hie") || n.contains("wavenet-b") || n.contains("wavenet-d") -> "Male"
                    n.contains("network") -> "Cloud"
                    else -> "Voice"
                }
                val shortCode = v.name
                    .substringAfter("-x-", "")
                    .substringBefore("-local")
                    .substringBefore("-network")
                    .uppercase()
                    .take(6)
                val offlineReady = !v.isNetworkConnectionRequired
                val title = buildString {
                    append(genderOrTag)
                    if (shortCode.isNotBlank()) append(" • $shortCode")
                    if (offlineReady) append(" • Offline") else append(" • Online")
                }
                DeviceTtsVoiceInfo(
                    voiceName = v.name,
                    displayTitle = title,
                    languageLabel = langDisplay,
                    isOfflineReady = offlineReady,
                    qualityScore = v.quality
                )
            }
            .sortedWith(
                compareByDescending<DeviceTtsVoiceInfo> { it.isOfflineReady }
                    .thenBy {
                        val l = it.languageLabel.lowercase()
                        when {
                            l.startsWith("hindi") -> 0
                            l.startsWith("english (in)") -> 1
                            l.startsWith("english") -> 2
                            l.startsWith("urdu") || l.startsWith("punjabi") -> 3
                            else -> 4
                        }
                    }
                    .thenByDescending { it.qualityScore }
                    .thenBy { it.languageLabel }
                    .thenBy { it.displayTitle }
            )
            .take(40)
            .toList()
    }

    fun updateVoiceSettings(
        language: AssistantLanguage,
        rate: Float,
        pitch: Float,
        tone: VoiceTone = currentTone,
        systemVoiceName: String = currentSystemVoiceName
    ) {
        val nextRate = rate.coerceIn(0.6f, 1.6f)
        val nextPitch = pitch.coerceIn(0.6f, 1.5f)
        val cleanVoice = systemVoiceName.ifBlank { "Auto" }
        if (currentLanguage != language ||
            speechRate != nextRate ||
            speechPitch != nextPitch ||
            currentTone != tone ||
            currentSystemVoiceName != cleanVoice
        ) {
            currentLanguage = language
            speechRate = nextRate
            speechPitch = nextPitch
            currentTone = tone
            currentSystemVoiceName = cleanVoice
            configDirty = true
            applyTtsConfig()
        }
    }

    private fun applyTtsConfig() {
        val engine = tts ?: return
        if (!ttsReady) return
        configDirty = false
        val targetLocale = Locale.forLanguageTag(currentLanguage.ttsLocaleTag)

        val chosenExact = if (!currentSystemVoiceName.equals("Auto", ignoreCase = true)) {
            runCatching { engine.voices?.firstOrNull { it.name == currentSystemVoiceName } }.getOrNull()
        } else null

        if (chosenExact != null) {
            runCatching {
                engine.setLanguage(chosenExact.locale)
                engine.voice = chosenExact
                currentSelectedVoiceName = chosenExact.name
                Log.d(TAG, "Applied User Phone Voice: ${chosenExact.name} (${chosenExact.locale.toLanguageTag()})")
            }
        } else {
            val result = engine.setLanguage(targetLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallbackResult = engine.setLanguage(Locale.forLanguageTag("en-IN"))
                if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
            }
            // Pick highest fidelity offline-friendly female voice available on device
            runCatching {
                val bestVoice = pickBestNaturalFemaleVoice(engine, targetLocale)
                if (bestVoice != null) {
                    engine.voice = bestVoice
                    currentSelectedVoiceName = bestVoice.name
                    Log.d(TAG, "Selected Female Voice: ${bestVoice.name} (quality=${bestVoice.quality}) for ${targetLocale.toLanguageTag()}")
                }
            }
        }

        val (rateMul, pitchOffset) = when (currentTone) {
            VoiceTone.NORMAL -> 1.00f to 0.00f
            VoiceTone.POLITE -> 0.96f to 0.02f
            VoiceTone.FLIRTY -> 0.97f to 0.04f
            VoiceTone.ANGRY -> 1.08f to -0.04f
        }
        engine.setSpeechRate((speechRate * rateMul).coerceIn(0.65f, 1.50f))
        engine.setPitch((speechPitch + pitchOffset).coerceIn(0.65f, 1.45f))
    }

    private fun pickBestNaturalFemaleVoice(engine: TextToSpeech, targetLocale: Locale): Voice? {
        val voices = engine.voices ?: return null
        if (voices.isEmpty()) return null

        val langVoices = voices.filter { it.locale.language.equals(targetLocale.language, ignoreCase = true) }
        val pool = langVoices.ifEmpty { voices.filter { it.locale.language.equals("en", ignoreCase = true) } }
        if (pool.isEmpty()) return null

        return pool.maxByOrNull { voice ->
            var score = 0
            val name = voice.name.lowercase()

            // Strongly prefer offline downloaded packs so replies work without internet or API keys
            if (!voice.isNetworkConnectionRequired) {
                score += 180
            }

            // Country alignment (e.g., IN for Indian English or Hindi)
            if (voice.locale.country.equals(targetLocale.country, ignoreCase = true)) {
                score += 100
            }

            // Official Quality metric from engine
            when (voice.quality) {
                Voice.QUALITY_VERY_HIGH -> score += 160
                Voice.QUALITY_HIGH -> score += 110
                Voice.QUALITY_NORMAL -> score += 40
                Voice.QUALITY_LOW -> score -= 60
            }

            // Prefer Google's neural / wavenet / natural voices
            if (name.contains("network") || name.contains("neural") || name.contains("wavenet")) {
                score += 140
            }

            // Strongly prefer known female voice identifiers in Google / Android TTS
            val looksFemale = name.contains("female") ||
                name.contains("-x-enc") || name.contains("-x-ena") || name.contains("-x-ene") ||
                name.contains("-x-hia") || name.contains("-x-hic") ||
                name.contains("-x-sfb") || name.contains("-x-tpc") ||
                name.contains("-x-iob") || name.contains("-x-iom") ||
                name.contains("wavenet-a") || name.contains("wavenet-c") || name.contains("wavenet-e")
            if (looksFemale) {
                score += 240
            }

            // Strongly penalize known male / robotic synthetic voice tags
            val looksMale = name.contains("#male") || name.contains("_male") || name.contains("-male") ||
                name.contains("-x-end") || name.contains("-x-hid") || name.contains("-x-sfg")
            if (looksMale) {
                score -= 220
            }

            if (name.contains("espeak") || name.contains("pico") || name.contains("compact") || name.contains("legacy")) {
                score -= 350
            }

            score
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun isCurrentlyListening(): Boolean = isListening

    fun playWakeChime() {
        runCatching {
            val tg = android.media.ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45)
            tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 120)
            mainHandler.postDelayed({ runCatching { tg.release() } }, 220L)
        }
    }

    fun startListening(language: AssistantLanguage, wakeMode: Boolean) {
        currentLanguage = language
        currentWakeMode = wakeMode
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                callbacks.onListeningError("Speech recognition service not available on this device.", false)
                return@post
            }
            // Hard anti-echo lock: never open the microphone while Goldy's speaker is still active
            if (VoiceEchoGuard.isSpeakingNow) {
                Log.d(TAG, "Ignoring startListening while speaker is actively playing to prevent self-echo")
                return@post
            }
            // Release floating overlay mic/TTS so Android never returns ERROR_RECOGNIZER_BUSY
            runCatching { onBeforeAppVoice?.invoke() }
            stopListeningInternal()
            try {
                val sessionWakeMode = wakeMode
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        callbacks.onListeningStarted(sessionWakeMode)
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        callbacks.onRmsChanged(rmsdB)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        isListening = false
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                            consecutiveWakeNetworkErrors += 1
                            if (sessionWakeMode && consecutiveWakeNetworkErrors >= 2) {
                                preferOfflineNextWake = true
                            }
                        } else if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            consecutiveWakeNetworkErrors = 0
                        }
                        val message = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_NO_MATCH -> "No speech heard."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mic busy — retrying…"
                            SpeechRecognizer.ERROR_CLIENT -> "Voice client reset — retrying…"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Offline speech pack unavailable. Try typing or install offline voice pack."
                            else -> "Voice error ($error)."
                        }
                        val restart = currentWakeMode &&
                            error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS &&
                            error != SpeechRecognizer.ERROR_AUDIO
                        callbacks.onListeningErrorCode(error, message, restart)
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        consecutiveWakeNetworkErrors = 0
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        val text = if (sessionWakeMode && matches.size > 1) {
                            matches.firstOrNull { candidate ->
                                val lc = candidate.lowercase()
                                lc.contains("gold") || lc.contains("गोल्ड") ||
                                    lc.contains("jarvis") || lc.contains("friday") ||
                                    lc.contains("ultron") || lc.contains("vision")
                            } ?: matches.firstOrNull().orEmpty()
                        } else {
                            matches.firstOrNull().orEmpty()
                        }
                        if (text.isNotEmpty()) {
                            callbacks.onFinalText(text, sessionWakeMode)
                        } else {
                            callbacks.onListeningError("No speech heard.", sessionWakeMode)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) callbacks.onPartialText(partial)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                val hasInternet = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, sessionWakeMode && (preferOfflineNextWake || !hasInternet))
                    // Give generous pause/thinking time so mic doesn't shut off mid-sentence
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                        if (sessionWakeMode) 1300L else 2800L
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                        if (sessionWakeMode) 1000L else 2200L
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                        if (sessionWakeMode) 4000L else 7000L
                    )
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                callbacks.onListeningError("Could not start microphone: ${e.localizedMessage}", currentWakeMode)
            }
        }
    }

    fun stopListening() {
        currentWakeMode = false
        mainHandler.post { stopListeningInternal() }
    }

    private fun stopListeningInternal() {
        isListening = false
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    /**
     * Sanitizes raw text into natural conversational phrasing without robotic symbols,
     * markdown tokens, or robotic stutter.
     */
    private fun sanitizeForNaturalSpeech(raw: String): String {
        return raw
            // Strip markdown headings and bold/italic asterisks
            .replace(Regex("(?m)^#{1,6}\\s*"), "")
            .replace(Regex("[*_~`#]"), "")
            // Convert web links cleanly
            .replace(Regex("https?://\\S+"), "link")
            // Strip emojis / miscellaneous pictographs that cause synth stuttering
            .replace(Regex("[\\p{So}\\p{Cn}]"), "")
            // Convert ellipses into clean natural pauses without synth stuttering
            .replace(Regex("[.…]{2,}"), ", ")
            // Transform bullets into conversational pauses
            .replace(Regex("(?m)^\\s*[-*•]\\s*"), ", ")
            .replace(Regex("\\s*[-–—]\\s*"), ", ")
            // Clarify acronyms phonetically
            .replace(Regex("\\bAPK\\b", RegexOption.IGNORE_CASE), "A P K")
            .replace(Regex("\\bHTML\\b", RegexOption.IGNORE_CASE), "H T M L")
            .replace(Regex("\\bURL\\b", RegexOption.IGNORE_CASE), "U R L")
            .replace(Regex("\\bZIP\\b", RegexOption.IGNORE_CASE), "zip")
            .replace(Regex("\\bUI\\b", RegexOption.IGNORE_CASE), "U I")
            .replace(Regex("\\bAI\\b", RegexOption.IGNORE_CASE), "A I")
            .replace(Regex("\\bSMS\\b", RegexOption.IGNORE_CASE), "S M S")
            .replace(Regex("\\bDM\\b", RegexOption.IGNORE_CASE), "D M")
            .replace(Regex("\\bMB\\b", RegexOption.IGNORE_CASE), "megabytes")
            .replace(Regex("\\bGB\\b", RegexOption.IGNORE_CASE), "gigabytes")
            // Convert linebreaks into natural sentence pauses
            .replace(Regex("\\n+"), ". ")
            // Collapse whitespaces & repetitive punctuation
            .replace(Regex("\\s+"), " ")
            .replace(Regex("[,.]{2,}"), ".")
            .trim()
            .take(2400)
    }

    /**
     * Plays expressive female AI audio bytes returned by Gemini 3.1 Flash TTS.
     * Wraps raw PCM into a standard 44-byte RIFF/WAVE file so Android's MediaPlayer
     * performs crystal-clear hardware resampling (24kHz -> device rate) with zero glitches.
     */
    fun playGeneratedAudio(bytes: ByteArray, mimeType: String, fallbackText: String? = null) {
        mainHandler.post {
            // Always release SpeechRecognizer before playback so Android exits voice-comm audio mode
            stopListeningInternal()
            stopPlaybackOnly()
            runCatching { tts?.stop() }

            if (bytes.isEmpty()) {
                if (!fallbackText.isNullOrBlank()) speak(fallbackText)
                else callbacks.onSpeakingStateChanged(false)
                return@post
            }

            val sessionId = System.nanoTime()
            activeSessionId = sessionId
            val sessionCancelled = AtomicBoolean(false)
            playbackCancelled = sessionCancelled
            requestAudioFocus()
            VoiceEchoGuard.markSpeakingStarted(fallbackText.orEmpty())
            callbacks.onSpeakingStateChanged(true)

            val lowerMime = mimeType.lowercase()
            val headerHex = bytes.take(8).joinToString("") { "%02x".format(it) }
            Log.d(TAG, "Playing TTS audio: mime=$mimeType, size=${bytes.size}, head=$headerHex")

            val hasRiffHeader = bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
            val hasOggHeader = bytes.size >= 4 &&
                bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() &&
                bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte()
            val hasFlacHeader = bytes.size >= 4 &&
                bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() &&
                bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte()
            val hasMp3Header = (bytes.size >= 3 &&
                bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) ||
                (bytes.size >= 2 && (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xE0) == 0xE0)

            val (playableBytes, ext) = when {
                hasRiffHeader || lowerMime.contains("wav") -> bytes to "wav"
                hasOggHeader || lowerMime.contains("ogg") || lowerMime.contains("opus") -> bytes to "ogg"
                hasFlacHeader || lowerMime.contains("flac") -> bytes to "flac"
                hasMp3Header || lowerMime.contains("mp3") || lowerMime.contains("mpeg") -> bytes to "mp3"
                else -> {
                    val rateMatch = Regex("rate=(\\d+)").find(lowerMime)
                    val sampleRate = rateMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24000
                    val channels = Regex("channels=(\\d+)").find(lowerMime)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 2) ?: 1
                    val isBigEndian = lowerMime.contains("endian=big") || lowerMime.contains("pcm-be")
                    val normalizedPcm = normalizePcm16(bytes, sampleRate, channels, isBigEndian)
                    wrapPcmAsWav(normalizedPcm, sampleRate, channels) to "wav"
                }
            }

            try {
                val tempFile = File.createTempFile("goldy_tts_", ".$ext", context.cacheDir)
                tempFile.writeBytes(playableBytes)
                currentTempFile = tempFile

                val player = MediaPlayer().apply {
                    setAudioAttributes(mediaAudioAttributes())
                    setDataSource(tempFile.absolutePath)
                    setOnCompletionListener {
                        if (activeSessionId == sessionId) {
                            releaseMediaPlayer()
                            abandonAudioFocus()
                            VoiceEchoGuard.markSpeakingEnded()
                            callbacks.onSpeakingStateChanged(false)
                        } else {
                            runCatching { tempFile.delete() }
                        }
                    }
                    setOnErrorListener { _, what, extra ->
                        Log.e(TAG, "MediaPlayer error what=$what extra=$extra mime=$mimeType")
                        if (activeSessionId == sessionId) {
                            releaseMediaPlayer()
                            abandonAudioFocus()
                            if (!fallbackText.isNullOrBlank()) {
                                speak(fallbackText)
                            } else {
                                VoiceEchoGuard.markSpeakingEnded()
                                callbacks.onSpeakingStateChanged(false)
                            }
                        } else {
                            runCatching { tempFile.delete() }
                        }
                        true
                    }
                    setOnPreparedListener { mp ->
                        if (!sessionCancelled.get() && activeSessionId == sessionId) {
                            mp.start()
                        } else {
                            runCatching {
                                mp.release()
                                tempFile.delete()
                            }
                        }
                    }
                    prepareAsync()
                }
                mediaPlayer = player
            } catch (e: Exception) {
                Log.e(TAG, "MediaPlayer playback failed", e)
                if (activeSessionId == sessionId) {
                    releaseMediaPlayer()
                    abandonAudioFocus()
                    if (!fallbackText.isNullOrBlank()) speak(fallbackText)
                    else callbacks.onSpeakingStateChanged(false)
                }
            }
        }
    }

    /**
     * Normalizes raw 16-bit PCM: fixes odd length, converts endianness if needed,
     * and applies a smooth 12ms fade-in/fade-out ramp to remove start/end clicks.
     */
    private fun normalizePcm16(
        raw: ByteArray,
        sampleRate: Int,
        channels: Int,
        swapBigEndian: Boolean
    ): ByteArray {
        val frameSize = 2 * channels
        val alignedLen = (raw.size / frameSize) * frameSize
        if (alignedLen < frameSize * 2) return raw.copyOf(alignedLen)
        val out = raw.copyOf(alignedLen)

        if (swapBigEndian) {
            var idx = 0
            while (idx + 1 < out.size) {
                val tmp = out[idx]
                out[idx] = out[idx + 1]
                out[idx + 1] = tmp
                idx += 2
            }
        }

        val totalFrames = alignedLen / frameSize
        val fadeFrames = minOf((sampleRate * 0.012f).toInt(), totalFrames / 4).coerceAtLeast(1)

        fun scaleFrame(frameIdx: Int, factor: Float) {
            for (ch in 0 until channels) {
                val pos = frameIdx * frameSize + ch * 2
                val lo = out[pos].toInt() and 0xFF
                val hi = out[pos + 1].toInt()
                val sample = (hi shl 8) or lo
                val scaled = (sample * factor).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[pos] = (scaled and 0xFF).toByte()
                out[pos + 1] = ((scaled shr 8) and 0xFF).toByte()
            }
        }

        for (i in 0 until fadeFrames) {
            val factor = i.toFloat() / fadeFrames.toFloat()
            scaleFrame(i, factor)
            scaleFrame(totalFrames - 1 - i, factor)
        }
        return out
    }

    private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val byteRate = sampleRate * channels * 2
        val blockAlign = (channels * 2).toShort()
        val dataLen = pcmData.size
        val riffChunkSize = 36 + dataLen
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte())
            put('I'.code.toByte())
            put('F'.code.toByte())
            put('F'.code.toByte())
            putInt(riffChunkSize)
            put('W'.code.toByte())
            put('A'.code.toByte())
            put('V'.code.toByte())
            put('E'.code.toByte())
            put('f'.code.toByte())
            put('m'.code.toByte())
            put('t'.code.toByte())
            put(' '.code.toByte())
            putInt(16) // PCM fmt chunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(16.toShort()) // BitsPerSample
            put('d'.code.toByte())
            put('a'.code.toByte())
            put('t'.code.toByte())
            put('a'.code.toByte())
            putInt(dataLen)
        }.array()
        return header + pcmData
    }

    private fun releaseMediaPlayer() {
        val player = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (player?.isPlaying == true) player.stop()
        }
        runCatching { player?.release() }
        val file = currentTempFile
        currentTempFile = null
        runCatching { file?.delete() }
    }

    private fun stopPlaybackOnly() {
        activeSessionId = 0L
        playbackCancelled.set(true)
        releaseMediaPlayer()
    }

    fun speak(text: String) {
        mainHandler.post {
            // Release mic before speaking so TTS doesn't route through voice-comm/echo-cancel path
            stopListeningInternal()
            stopPlaybackOnly()
            if (!ttsReady) {
                abandonAudioFocus()
                callbacks.onSpeakingStateChanged(false)
                return@post
            }
            val naturalSpeech = sanitizeForNaturalSpeech(text)
            if (naturalSpeech.isEmpty()) {
                abandonAudioFocus()
                callbacks.onSpeakingStateChanged(false)
                return@post
            }
            if (configDirty) {
                applyTtsConfig()
            }
            requestAudioFocus()
            VoiceEchoGuard.markSpeakingStarted(naturalSpeech)

            val chunks = splitIntoSpeechChunks(naturalSpeech)
            if (chunks.isEmpty()) {
                abandonAudioFocus()
                callbacks.onSpeakingStateChanged(false)
                return@post
            }

            val batchId = System.currentTimeMillis()
            var anyQueued = false
            for (i in chunks.indices) {
                val chunk = chunks[i]
                val isLast = (i == chunks.lastIndex)
                val queueMode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val tag = if (isLast) "goldy_${batchId}_${i}_final" else "goldy_${batchId}_${i}"
                val result = runCatching {
                    tts?.speak(chunk, queueMode, null, tag)
                }.getOrNull()
                if (result != null && result != TextToSpeech.ERROR) {
                    anyQueued = true
                }
            }
            if (!anyQueued) {
                abandonAudioFocus()
                callbacks.onSpeakingStateChanged(false)
            }
        }
    }

    private fun splitIntoSpeechChunks(text: String): List<String> {
        val rawSentences = text.split(Regex("(?<=[.!?\\n])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val result = mutableListOf<String>()
        for (sentence in rawSentences) {
            if (sentence.length <= 150) {
                result.add(sentence)
            } else {
                val parts = sentence.split(Regex("(?<=,)\\s+"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                if (parts.size > 1) {
                    result.addAll(parts)
                } else {
                    result.add(sentence.take(150))
                    val rem = sentence.drop(150).trim()
                    if (rem.isNotEmpty()) result.add(rem)
                }
            }
        }
        return if (result.isEmpty()) listOf(text) else result
    }

    fun stopSpeaking() {
        mainHandler.post {
            stopPlaybackOnly()
            runCatching { tts?.stop() }
            abandonAudioFocus()
            VoiceEchoGuard.markSpeakingEnded()
            callbacks.onSpeakingStateChanged(false)
        }
    }

    fun release() {
        stopListening()
        stopPlaybackOnly()
        abandonAudioFocus()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
        if (activeInstance === this) activeInstance = null
    }
}

