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
import com.example.data.VoiceTone
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "GoldyVoiceController"

interface VoiceCallbacks {
    fun onRmsChanged(rmsDb: Float)
    fun onPartialText(text: String)
    fun onFinalText(text: String, wasWakeMode: Boolean)
    fun onListeningStarted(isWakeMode: Boolean)
    fun onListeningError(message: String, shouldRestartWake: Boolean)
    fun onSpeakingStateChanged(speaking: Boolean)
    /** User started speaking while Goldy was talking — interrupt TTS (barge-in). */
    fun onBargeInDetected() {}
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
    private var speechRate: Float = 0.94f
    private var speechPitch: Float = 1.06f
    private var currentTone: VoiceTone = VoiceTone.NORMAL
    @Volatile private var currentWakeWord = "goldy"
    private var isListening = false
    @Volatile private var ttsSpeaking = false
    private var currentWakeMode = false
    private var currentSelectedVoiceName: String = "Auto"
    private var configDirty = true
    private var pendingSpeechText: String? = null
    private var localeFallbackTried = false
    private var speakDelayRunnable: Runnable? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeSessionId: Long = 0L
    private var playbackCancelled = AtomicBoolean(false)
    private var currentTempFile: File? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null

    companion object {
        const val GOOGLE_TTS_ENGINE = "com.google.android.tts"

        @Volatile private var activeInstance: GoldyVoiceController? = null

        /** Registered by the floating overlay to release its mic/TTS before the app takes audio. */
        @Volatile var onBeforeAppVoice: (() -> Unit)? = null

        /** Releases all Goldy audio hardware silently (no UI callbacks / restart timers). */
        fun releaseActiveVoiceHardware() {
            runCatching { onBeforeAppVoice?.invoke() }
            runCatching { activeInstance?.releaseAudioHardware() }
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

    private fun releaseAudioHardware() {
        mainHandler.post {
            stopListeningInternal()
            stopPlaybackOnly()
            runCatching { tts?.stop() }
        }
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
            Log.d(TAG, "TTS initialized successfully (Google Engine: $usingGoogleEngine, Voice: $currentSelectedVoiceName)")
            pendingSpeechText?.let { queued ->
                pendingSpeechText = null
                speak(queued)
            }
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
        .setUsage(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioAttributes.USAGE_ASSISTANT
            } else {
                AudioAttributes.USAGE_MEDIA
            }
        )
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
                ttsSpeaking = true
                mainHandler.post { callbacks.onSpeakingStateChanged(true) }
            }

            override fun onDone(utteranceId: String?) {
                ttsSpeaking = false
                abandonAudioFocus()
                mainHandler.post { callbacks.onSpeakingStateChanged(false) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                ttsSpeaking = false
                abandonAudioFocus()
                mainHandler.post { callbacks.onSpeakingStateChanged(false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                ttsSpeaking = false
                abandonAudioFocus()
                mainHandler.post { callbacks.onSpeakingStateChanged(false) }
            }
        })
    }

    fun updateVoiceSettings(
        language: AssistantLanguage,
        rate: Float,
        pitch: Float,
        tone: VoiceTone = currentTone
    ) {
        val nextRate = rate.coerceIn(0.6f, 1.6f)
        val nextPitch = pitch.coerceIn(0.6f, 1.5f)
        if (currentLanguage != language || speechRate != nextRate || speechPitch != nextPitch || currentTone != tone) {
            currentLanguage = language
            speechRate = nextRate
            speechPitch = nextPitch
            currentTone = tone
            configDirty = true
            applyTtsConfig()
        }
    }

    private fun applyTtsConfig() {
        val engine = tts ?: return
        if (!ttsReady) return
        configDirty = false
        val targetLocale = Locale.forLanguageTag(currentLanguage.ttsLocaleTag)
        val result = engine.setLanguage(targetLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallbackResult = engine.setLanguage(Locale.forLanguageTag("en-IN"))
            if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
        }

        // Pick highest fidelity natural FEMALE voice available on device
        runCatching {
            val bestVoice = pickBestNaturalFemaleVoice(engine, targetLocale)
            if (bestVoice != null) {
                engine.voice = bestVoice
                currentSelectedVoiceName = bestVoice.name
                Log.d(TAG, "Selected Female Voice: ${bestVoice.name} (quality=${bestVoice.quality}) for ${targetLocale.toLanguageTag()}")
            }
        }

        val (rateMul, pitchOffset) = when (currentTone) {
            VoiceTone.NORMAL -> 1.00f to 0.00f
            VoiceTone.POLITE -> 0.96f to 0.01f
            VoiceTone.FLIRTY -> 0.97f to 0.02f
            VoiceTone.ANGRY -> 1.06f to -0.02f
        }
        engine.setSpeechRate((speechRate * rateMul).coerceIn(0.70f, 1.40f))
        engine.setPitch((speechPitch + pitchOffset).coerceIn(0.80f, 1.30f))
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

            // Strongly prefer OFFLINE locally installed voices so speech never stalls/mutes with no network
            if (!voice.isNetworkConnectionRequired) {
                score += 320
            } else {
                score -= 120
            }

            // Prefer Google's neural / wavenet / natural studio voices when local
            if (name.contains("network") || name.contains("neural") || name.contains("wavenet") ||
                name.contains("natural") || name.contains("studio") || name.contains("google")
            ) {
                score += if (!voice.isNetworkConnectionRequired) 260 else 40
            }
            if (name.contains("google us english") || name.contains("google हिन्दी") || name.contains("google indic")) {
                score += 120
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

    fun setWakeWord(word: String) {
        val clean = word.trim().lowercase()
        // "Hey Goldy" -> "goldy" so short barge-in partials also match
        currentWakeWord = clean.substringAfterLast(' ').ifBlank { "goldy" }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(language: AssistantLanguage, wakeMode: Boolean) {
        currentLanguage = language
        currentWakeMode = wakeMode
        localeFallbackTried = false
        mainHandler.post { startListeningInternal(language.speechLocaleTag, wakeMode) }
    }

    private fun startListeningInternal(localeTag: String, wakeMode: Boolean) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            callbacks.onListeningError("Speech recognition service not available on this device.", false)
            return
        }
        // Only one SpeechRecognizer/TTS may own the mic at a time (main app vs floating orb)
        onBeforeAppVoice?.invoke()
        // Always stop any queued/active TTS before opening the mic so audio routing never collides
        speakDelayRunnable?.let { mainHandler.removeCallbacks(it) }
        speakDelayRunnable = null
        if (ttsSpeaking) {
            ttsSpeaking = false
            runCatching { tts?.stop() }
            stopPlaybackOnly()
            abandonAudioFocus()
        }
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
                    // Auto-retry once with device default locale if en-IN/hi-IN pack is missing
                    if ((error == 12 || error == 13) && !localeFallbackTried) {
                        localeFallbackTried = true
                        val fallbackTag = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
                        mainHandler.postDelayed({ startListeningInternal(fallbackTag, sessionWakeMode) }, 220L)
                        return
                    }
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error — check mic isn't used by another app."
                        SpeechRecognizer.ERROR_CLIENT -> "Voice service busy — tap mic again."
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech heard."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mic busy — retrying…"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Internet needed or install Hindi/English offline speech pack in Google settings."
                        12, 13 -> "Voice language pack missing. Open Google Voice settings to install English (India) / Hindi."
                        else -> "Voice error ($error)."
                    }
                    val restart = currentWakeMode &&
                        error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS &&
                        error != 12 && error != 13
                    callbacks.onListeningError(message, restart)
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty().trim()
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
                    if (partial.isNotBlank()) {
                        callbacks.onPartialText(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, if (sessionWakeMode) 1100L else 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, if (sessionWakeMode) 900L else 1400L)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            callbacks.onListeningError("Could not start microphone: ${e.localizedMessage}", false)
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
            .take(600)
    }

    /**
     * Plays expressive female AI audio bytes returned by Gemini 3.1 Flash TTS.
     * Wraps raw PCM into a standard 44-byte RIFF/WAVE file so Android's MediaPlayer
     * performs crystal-clear hardware resampling (24kHz -> device rate) with zero glitches.
     */
    fun playGeneratedAudio(bytes: ByteArray, mimeType: String, fallbackText: String? = null) {
        mainHandler.post {
            onBeforeAppVoice?.invoke()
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
            onBeforeAppVoice?.invoke()
            speakDelayRunnable?.let { mainHandler.removeCallbacks(it) }
            speakDelayRunnable = null
            val wasMicActive = isListening || speechRecognizer != null
            // Release mic before speaking so ColorOS/Android exits voice-comm audio routing cleanly
            stopListeningInternal()
            stopPlaybackOnly()
            if (!ttsReady) {
                // Queue instead of silently dropping speech before TTS finishes initializing
                pendingSpeechText = text
                callbacks.onSpeakingStateChanged(false)
                return@post
            }
            val naturalSpeech = sanitizeForNaturalSpeech(text)
            if (naturalSpeech.isEmpty()) {
                abandonAudioFocus()
                callbacks.onSpeakingStateChanged(false)
                return@post
            }
            val delayMs = if (wasMicActive) 180L else 0L
            val task = Runnable {
                speakDelayRunnable = null
                if (configDirty) {
                    applyTtsConfig()
                }
                requestAudioFocus()
                ttsSpeaking = true
                val result = runCatching {
                    tts?.speak(naturalSpeech, TextToSpeech.QUEUE_FLUSH, null, "goldy_${System.currentTimeMillis()}")
                }.getOrNull()
                if (result == null || result == TextToSpeech.ERROR) {
                    ttsSpeaking = false
                    abandonAudioFocus()
                    callbacks.onSpeakingStateChanged(false)
                }
            }
            if (delayMs > 0L) {
                speakDelayRunnable = task
                mainHandler.postDelayed(task, delayMs)
            } else {
                task.run()
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            speakDelayRunnable?.let { mainHandler.removeCallbacks(it) }
            speakDelayRunnable = null
            pendingSpeechText = null
            ttsSpeaking = false
            stopPlaybackOnly()
            runCatching { tts?.stop() }
            abandonAudioFocus()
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

