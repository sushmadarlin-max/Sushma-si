package com.example.service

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
import android.speech.tts.Voice
import android.util.Log
import com.example.data.model.AppLanguage
import com.example.data.model.SweetVoicePersona
import com.example.data.remote.GeminiTtsService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceAssistant"

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val languageTag: String
)

class VoiceAssistantManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val geminiTts = GeminiTtsService()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeSpeechJob: Job? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _activeVoiceStatus = MutableStateFlow("Sweet Girl • Leda (AI Voice)")
    val activeVoiceStatus: StateFlow<String> = _activeVoiceStatus.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private var ttsReady = false
    private var released = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeLanguage: AppLanguage = AppLanguage.HINDI
    private var speechSpeed: Float = 1.0f
    private var speechVolume: Float = 1.0f
    private var selectedVoiceName: String = ""
    private var activePersona: SweetVoicePersona = SweetVoicePersona.LEDA
    private var useCloudAiVoice: Boolean = true

    init {
        // Defer TTS Binder service connection slightly so first-frame window sync completes smoothly
        mainHandler.postDelayed({
            if (!released && tts == null) {
                initTts()
            }
        }, 400L)
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    loadVoices()
                    applyVoiceSettings()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            _amplitude.value = 0f
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            _amplitude.value = 0f
                        }
                    })
                } else {
                    Log.w(TAG, "TTS init returned status=$status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TTS", e)
        }
    }

    private fun loadVoices() {
        val engine = tts ?: return
        val voices = try {
            engine.voices.orEmpty()
                .filter { v ->
                    v.locale.language == "hi" || (v.locale.language == "en" && v.locale.country in listOf("IN", "US", "GB"))
                }
                .sortedWith(
                    compareByDescending<Voice> { it.locale.language == "hi" }
                        .thenByDescending { it.name.contains("female", ignoreCase = true) || it.name.contains("hie", ignoreCase = true) || it.name.contains("hid", ignoreCase = true) }
                )
                .map { v ->
                    val tag = "${v.locale.language}-${v.locale.country}"
                    val prettyName = buildString {
                        append(if (v.locale.language == "hi") "Hindi" else "English (${v.locale.country})")
                        append(" • ")
                        append(v.name.substringAfterLast("-").take(12))
                    }
                    VoiceOption(name = v.name, displayLabel = prettyName, languageTag = tag)
                }
        } catch (e: Exception) {
            emptyList()
        }
        _availableVoices.value = voices
    }

    fun updateSettings(
        language: AppLanguage,
        speed: Float,
        volume: Float,
        voiceName: String,
        persona: SweetVoicePersona = activePersona,
        cloudAiVoice: Boolean = useCloudAiVoice
    ) {
        activeLanguage = language
        speechSpeed = speed.coerceIn(0.5f, 2.0f)
        speechVolume = volume.coerceIn(0.0f, 1.0f)
        selectedVoiceName = voiceName
        activePersona = persona
        useCloudAiVoice = cloudAiVoice
        _activeVoiceStatus.value = if (cloudAiVoice) {
            "${persona.label} • ${persona.voiceName} (AI Voice)"
        } else {
            "${persona.label} (On-Device TTS)"
        }
        applyVoiceSettings()
    }

    private fun applyVoiceSettings() {
        val engine = tts ?: return
        if (!ttsReady) return
        engine.setSpeechRate(speechSpeed)
        // Slightly higher pitch creates a softer, sweeter young female tone on fallback device TTS.
        engine.setPitch(activePersona.fallbackPitch)

        val targetLocale = Locale.forLanguageTag(activeLanguage.localeTag)
        val voices = try { engine.voices.orEmpty() } catch (_: Exception) { emptySet() }

        val chosenVoice: Voice? = when {
            selectedVoiceName.isNotBlank() -> voices.firstOrNull { it.name == selectedVoiceName }
            activeLanguage == AppLanguage.HINDI -> voices.firstOrNull {
                it.locale.language == "hi" && (
                    it.name.contains("female", ignoreCase = true) ||
                        it.name.contains("hie", ignoreCase = true) ||
                        it.name.contains("hid", ignoreCase = true) ||
                        it.name.contains("network", ignoreCase = true)
                    )
            } ?: voices.firstOrNull { it.locale.language == "hi" }
            else -> voices.firstOrNull {
                it.locale.language == "en" && it.locale.country == "IN"
            } ?: voices.firstOrNull { it.locale.language == "en" }
        }

        if (chosenVoice != null) {
            engine.voice = chosenVoice
        } else {
            engine.language = targetLocale
        }
    }

    fun speak(rawText: String, isOnline: Boolean = true) {
        val cleanText = rawText
            .replace(Regex("```[\\s\\S]*?```"), " Code block ready on screen. ")
            .replace(Regex("[*_#`~>]"), "")
            .trim()
            .take(1500)
        if (cleanText.isBlank()) return

        stopSpeaking()
        _isSpeaking.value = true

        if (useCloudAiVoice && isOnline) {
            val persona = activePersona
            _activeVoiceStatus.value = "${persona.label} • ${persona.voiceName} (Speaking...)"
            activeSpeechJob = scope.launch {
                val result = geminiTts.speakSweetVoice(
                    text = cleanText,
                    persona = persona,
                    language = activeLanguage,
                    speed = speechSpeed,
                    volume = speechVolume,
                    onAmplitude = { amp -> _amplitude.value = amp }
                )
                if (result.isSuccess) {
                    _isSpeaking.value = false
                    _amplitude.value = 0f
                    _activeVoiceStatus.value = "${persona.label} • ${persona.voiceName} (AI Voice)"
                } else {
                    val cause = result.exceptionOrNull()
                    if (cause is CancellationException) throw cause
                    Log.w(TAG, "Falling back to sweet on-device TTS: ${cause?.message}")
                    _activeVoiceStatus.value = "${persona.label} (On-Device Fallback)"
                    speakWithDeviceTts(cleanText)
                }
            }
        } else {
            _activeVoiceStatus.value = "${activePersona.label} (On-Device TTS)"
            speakWithDeviceTts(cleanText)
        }
    }

    private fun speakWithDeviceTts(cleanText: String) {
        val engine = tts
        if (engine == null || !ttsReady) {
            _isSpeaking.value = false
            _amplitude.value = 0f
            return
        }
        applyVoiceSettings()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume)
        }
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        _isSpeaking.value = true
    }

    fun stopSpeaking() {
        activeSpeechJob?.cancel()
        activeSpeechJob = null
        geminiTts.stopPlayback()
        tts?.stop()
        _isSpeaking.value = false
        _amplitude.value = 0f
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun startListening(
        language: AppLanguage = activeLanguage,
        onFinalResult: (String) -> Unit
    ) {
        stopSpeaking()
        _voiceError.value = null
        _partialText.value = ""

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "Speech recognition service is not available on this device."
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _amplitude.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _amplitude.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _amplitude.value = 0f
                        _voiceError.value = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_NO_MATCH -> "आवाज़ स्पष्ट नहीं सुनाई दी। कृपया दोबारा बोलें।"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic to try again."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network issue during speech recognition. You can also type your command."
                            else -> "Voice recognition unavailable (code $error)."
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _amplitude.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        if (text.isNotBlank()) {
                            _partialText.value = text
                            onFinalResult(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (text.isNotBlank()) {
                            _partialText.value = text
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start speech recognizer", e)
            _isListening.value = false
            _voiceError.value = e.localizedMessage ?: "Could not start microphone listening."
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _isListening.value = false
        _amplitude.value = 0f
    }

    fun release() {
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        activeSpeechJob?.cancel()
        geminiTts.stopPlayback()
        scope.cancel()
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }
}
