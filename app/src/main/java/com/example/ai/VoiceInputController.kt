package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.edit

data class VoiceLanguageOption(
    val tag: String,
    val label: String,
)

/**
 * Clean lifecycle-aware Android [SpeechRecognizer] wrapper supporting multi-language
 * recipe dictation, live partial transcripts, editable transcript review, and graceful text fallback.
 */
class VoiceInputController(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
) {
    companion object {
        val SUPPORTED_LANGUAGES: List<VoiceLanguageOption> = listOf(
            VoiceLanguageOption("en-US", "English (US)"),
            VoiceLanguageOption("en-IN", "English (India)"),
            VoiceLanguageOption("en-GB", "English (UK)"),
            VoiceLanguageOption("hi-IN", "Hindi"),
            VoiceLanguageOption("es-ES", "Spanish"),
            VoiceLanguageOption("fr-FR", "French"),
            VoiceLanguageOption("it-IT", "Italian"),
            VoiceLanguageOption("de-DE", "German"),
        )

        fun preferredLanguage(context: Context): String {
            val saved = context.getSharedPreferences("voice_preferences", Context.MODE_PRIVATE)
                .getString("input_language", null)
            SUPPORTED_LANGUAGES.firstOrNull { it.tag == saved }?.let { return it.tag }

            val locale = context.resources.configuration.locales[0]
            return SUPPORTED_LANGUAGES.firstOrNull { it.tag == locale.toLanguageTag() }?.tag
                ?: SUPPORTED_LANGUAGES.firstOrNull { it.tag.substringBefore('-') == locale.language }?.tag
                ?: "en-US"
        }

        fun savePreferredLanguage(context: Context, tag: String) {
            if (SUPPORTED_LANGUAGES.none { it.tag == tag }) return
            context.getSharedPreferences("voice_preferences", Context.MODE_PRIVATE)
                .edit { putString("input_language", tag) }
        }
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun startListening(languageTag: String = "en-US") {
        if (!isAvailable()) {
            onError("Speech recognition service is unavailable on this device. You can type or paste your recipe below.")
            return
        }
        try {
            stopListening()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    onListeningChanged(false)
                }

                override fun onError(error: Int) {
                    isListening = false
                    onListeningChanged(false)
                    onError(mapSpeechError(error))
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    onListeningChanged(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotBlank()) {
                        onFinalResult(text)
                    } else {
                        onError("Didn't catch that clearly—try speaking again or edit the text directly.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotBlank()) {
                        onPartialResult(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            onListeningChanged(false)
            onError("Could not start voice dictation (${e.message ?: "unsupported"}). Please type your message instead.")
        }
    }

    fun stopListening() {
        try {
            if (isListening) {
                speechRecognizer?.stopListening()
            }
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            speechRecognizer = null
            isListening = false
            onListeningChanged(false)
        }
    }

    fun destroy() {
        stopListening()
    }

    private fun mapSpeechError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio recording error. Try again or type below."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice dictation."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Voice recognition needs a network connection or offline speech pack. You can type your recipe below."
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Speak clearly or type your recipe directly."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected—tap the mic again whenever you're ready."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Wait a second and try again."
        else -> "Voice dictation interrupted. You can continue typing your recipe."
    }
}
