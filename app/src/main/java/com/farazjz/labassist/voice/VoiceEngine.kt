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
 * Recognition sessions end on their own after a few seconds of quiet — that
 * is how Android's recognizer is designed and there is no supported way to
 * keep one session alive without also delaying every command result by
 * seconds. The engine therefore restarts immediately: the microphone is
 * effectively always on, with a sub-second re-arm between sessions. The
 * re-arm delay is user-selectable (see [restartDelayMs]).
 *
 * While the app itself speaks (TTS), the microphone is SUSPENDED via
 * [suspendForSpeech] / [resumeAfterSpeech]: the recognizer would otherwise
 * burn session after session transcribing the app's own voice, and a command
 * spoken over the announcement could never be separated from the echo.
 *
 * Two guards keep phantom results from firing commands:
 *  - A result only counts as a command if the CURRENT session actually heard
 *    speech ([RecognitionListener.onBeginningOfSpeech] or a loud RMS peak).
 *    Some recognizer implementations replay stale results when sessions are
 *    restarted; those arrive without any speech activity and are now ignored.
 *  - A final result identical to the previous one within a short window is
 *    treated as a replay and dropped.
 */
class VoiceEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val restartDelayMs: () -> Long,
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
    private var speechSeen = false
    private var lastText: String? = null
    private var lastTextAt = 0L
    @Volatile
    private var suspended = false
    private val isAvailable = SpeechRecognizer.isRecognitionAvailable(context)

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            hardFailures = 0
            speechSeen = false
            // Only notify on the first session so the banner does not flicker
            // each time a recognition session restarts.
            if (!listeningNotified) {
                listeningNotified = true
                onListeningChange(true)
            }
        }

        override fun onBeginningOfSpeech() {
            speechSeen = true
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Fallback speech evidence for devices that skip the callback
            // above; silence sits far below this level on any device.
            if (rmsdB > 2.0f) speechSeen = true
        }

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
                    // Quiet microphone: the session simply ended, listen again
                    // after the user-selected delay.
                    scheduleRestart(restartDelayMs())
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
                // Always show what was heard (useful when a phantom result is
                // correctly ignored), but only act when speech was detected.
                onHeard(text)
                if (speechSeen) onUtterance(text)
            }
            if (active) scheduleRestart(restartDelayMs())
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
        speechSeen = false
        lastText = null
        lastTextAt = 0L
        suspended = false
        try {
            ensureRecognizer()
        } catch (e: Exception) {
            onErrorMsg("Could not start the microphone: ${e.message}")
            active = false
            return
        }
        startInternal()
    }

    private fun ensureRecognizer() {
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(listener)
        }
    }

    private fun startInternal() {
        if (!active || suspended) return
        try {
            ensureRecognizer()
        } catch (e: Exception) {
            if (registerHardFailure()) scheduleRestart(1_000)
            return
        }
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

    /**
     * Releases the microphone while the app's TTS voice is speaking. Without
     * this the recognizer transcribes the app's own announcements session
     * after session, and a command spoken near an announcement is drowned in
     * the echo. Calling this before speaking keeps the mic free the instant
     * the announcement ends.
     */
    fun suspendForSpeech() {
        if (!active || suspended) return
        suspended = true
        restartJob?.cancel()
        restartJob = null
        try {
            recognizer?.stopListening()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    /** Hands the microphone back after the app finished talking. */
    fun resumeAfterSpeech() {
        if (!active || !suspended) return
        suspended = false
        startInternal()
    }

    /** True if the result is a fast repeat of the previous one (a replay). */
    private fun consumeIfFresh(text: String): Boolean {
        val now = System.currentTimeMillis()
        val replay = text == lastText && now - lastTextAt < 1_200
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
        suspended = false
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
