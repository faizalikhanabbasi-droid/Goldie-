package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.AssistantLanguage
import java.util.Locale

private const val TAG = "GoldyVoiceController"

interface VoiceCallbacks {
    fun onRmsChanged(rmsDb: Float)
    fun onPartialText(text: String)
    fun onFinalText(text: String)
    fun onListeningStarted()
    fun onListeningError(message: String, shouldRestartWake: Boolean)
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
    private var currentLanguage: AssistantLanguage = AssistantLanguage.HINGLISH
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f
    private var isListening = false
    private var currentWakeMode = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext, this)
        }.onFailure { Log.e(TAG, "TTS init failed", it) }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsConfig()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post { callbacks.onSpeakingStateChanged(true) }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post { callbacks.onSpeakingStateChanged(false) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post { callbacks.onSpeakingStateChanged(false) }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post { callbacks.onSpeakingStateChanged(false) }
                }
            })
        } else {
            Log.w(TAG, "TTS failed with status=$status")
        }
    }

    fun updateVoiceSettings(language: AssistantLanguage, rate: Float, pitch: Float) {
        currentLanguage = language
        speechRate = rate.coerceIn(0.6f, 1.6f)
        speechPitch = pitch.coerceIn(0.6f, 1.5f)
        applyTtsConfig()
    }

    private fun applyTtsConfig() {
        val engine = tts ?: return
        if (!ttsReady) return
        val locale = Locale.forLanguageTag(currentLanguage.ttsLocaleTag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.forLanguageTag("en-US"))
        }
        engine.setSpeechRate(speechRate)
        engine.setPitch(speechPitch)
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(language: AssistantLanguage, wakeMode: Boolean) {
        currentLanguage = language
        currentWakeMode = wakeMode
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                callbacks.onListeningError("Speech recognition service not available on this device.", false)
                return@post
            }
            stopListeningInternal()
            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        callbacks.onListeningStarted()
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
                        val message = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_NO_MATCH -> "No speech heard."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Offline speech pack unavailable. Try typing or install offline voice pack."
                            else -> "Voice error ($error)."
                        }
                        val restart = currentWakeMode &&
                            error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS &&
                            error != SpeechRecognizer.ERROR_AUDIO
                        callbacks.onListeningError(message, restart)
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        if (text.isNotEmpty()) {
                            callbacks.onFinalText(text)
                        } else {
                            callbacks.onListeningError("No speech heard.", currentWakeMode)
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

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                callbacks.onListeningError("Could not start microphone: ${e.localizedMessage}", false)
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

    fun speak(text: String) {
        if (!ttsReady) return
        val clean = text
            .replace(Regex("[#*_`>]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(500)
        if (clean.isEmpty()) return
        applyTtsConfig()
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "goldy_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        callbacks.onSpeakingStateChanged(false)
    }

    fun release() {
        stopListening()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
    }
}
