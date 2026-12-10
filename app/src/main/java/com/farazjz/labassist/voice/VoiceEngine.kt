package com.farazjz.labassist.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Wraps SpeechRecognizer for always-listening, continuous recognition.
 * Recognition sessions time out on their own, so errors are handled by
 * restarting the listener until [stop] is called. All callbacks must run on
 * the main thread (SpeechRecognizer requirement), so the scope passed in
 * should be a Main-dispatcher scope such as viewModelScope.
 */
class VoiceEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onCommand: (VoiceCommand, String) -> Unit,
    private val onHeard: (String) -> Unit,
    private val onListeningChange: (Boolean) -> Unit,
    private val onErrorMsg: (String) -> Unit
) {
    var active: Boolean = false
        private set

    private var recognizer: SpeechRecognizer? = null
    private var restarts = 0
    private val isAvailable = SpeechRecognizer.isRecognitionAvailable(context)

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            restarts = 0
            onListeningChange(true)
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (!active) return
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    onErrorMsg("Microphone permission missing")
                    stop()
                    return
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    scope.launch { delay(1200); startInternal() }
                }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // Nobody spoke; simply listen again.
                    scope.launch { delay(250); startInternal() }
                }
                else -> {
                    scope.launch { delay(600); startInternal() }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) {
                onHeard(text)
                val cmd = CommandParser.parse(text)
                if (cmd != VoiceCommand.UNKNOWN) onCommand(cmd, text)
            }
            if (active) {
                scope.launch { delay(120); startInternal() }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {}

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun start() {
        if (!isAvailable) {
            onErrorMsg("Speech recognition is not available on this device")
            return
        }
        if (active) return
        active = true
        restarts = 0
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            onErrorMsg("Could not start the microphone: ${e.message}")
            active = false
            return
        }
        recognizer?.setRecognitionListener(listener)
        startInternal()
    }

    private fun startInternal() {
        if (!active) return
        val r = recognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        }
        try {
            r.startListening(intent)
        } catch (_: Exception) {
            restarts++
            if (restarts > 5) {
                onErrorMsg("Microphone stopped responding")
                stop()
            } else {
                scope.launch { delay(1000); startInternal() }
            }
        }
    }

    /** Full teardown and restart; used by the manual "retry" affordance. */
    fun restart() {
        stop()
        scope.launch {
            delay(200)
            start()
        }
    }

    fun stop() {
        active = false
        onListeningChange(false)
        try {
            recognizer?.stopListening()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }
}
