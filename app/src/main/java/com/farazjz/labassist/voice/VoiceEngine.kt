package com.farazjz.labassist.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Wraps SpeechRecognizer for always-listening, continuous recognition.
 * Recognition sessions end on their own (quiet microphone, error, result), so
 * the listener is restarted until [stop] is called. All callbacks run on the
 * main thread (SpeechRecognizer requirement), so the scope passed in should be
 * a Main-dispatcher scope such as viewModelScope.
 *
 * Session churn is deliberately slow and de-duplicated: a quiet room ends a
 * session every few seconds, and the old 120-250 ms restart cadence produced
 * `ERROR_RECOGNIZER_BUSY` loops, a constantly restarting microphone and
 * re-delivered stale final results. Restart gaps are now spaced out, only one
 * restart is ever scheduled, and a final result identical to the previous one
 * within a short window is treated as a replay and ignored.
 */
class VoiceEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onUtterance: (String) -> Unit,
    private val onHeard: (String) -> Unit,
    private val onListeningChange: (Boolean) -> Unit,
    private val onErrorMsg: (String) -> Unit
) {
    var active: Boolean = false
        private set

    private var recognizer: SpeechRecognizer? = null
    private var hardFailures = 0
    private var restartJob: Job? = null
    private var listeningNotified = false
    private var lastText: String? = null
    private var lastTextAt = 0L
    private val isAvailable = SpeechRecognizer.isRecognitionAvailable(context)

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            hardFailures = 0
            // Only notify on the first session so the banner does not flicker
            // each time a recognition session restarts.
            if (!listeningNotified) {
                listeningNotified = true
                onListeningChange(true)
            }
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
                }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    // Quiet microphone: the session simply ended, listen again.
                    scheduleRestart(900)
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    if (registerHardFailure()) scheduleRestart(2_000)
                else ->
                    if (registerHardFailure()) scheduleRestart(1_200)
            }
        }

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
                .trim()
            if (text.isNotEmpty() && active && consumeIfFresh(text)) {
                onHeard(text)
                onUtterance(text)
            }
            if (active) scheduleRestart(600)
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
        hardFailures = 0
        listeningNotified = false
        lastText = null
        lastTextAt = 0L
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
            if (registerHardFailure()) scheduleRestart(1_000)
        }
    }

    /** True if the result is a fast repeat of the previous one (a replay). */
    private fun consumeIfFresh(text: String): Boolean {
        val now = System.currentTimeMillis()
        val replay = text == lastText && now - lastTextAt < 800
        lastText = text
        lastTextAt = now
        return !replay
    }

    /** Counts a hard failure; returns false once the engine gives up. */
    private fun registerHardFailure(): Boolean {
        hardFailures++
        if (hardFailures >= 6) {
            onErrorMsg("Microphone keeps stopping — tap the banner to retry")
            stop()
            return false
        }
        return true
    }

    /** One scheduled restart at a time; a newer call supersedes older ones. */
    private fun scheduleRestart(delayMs: Long) {
        if (!active) return
        restartJob?.cancel()
        restartJob = scope.launch {
            delay(delayMs)
            if (active) startInternal()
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
        restartJob?.cancel()
        restartJob = null
        if (listeningNotified) {
            listeningNotified = false
            onListeningChange(false)
        }
        try {
            recognizer?.stopListening()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }
}
