package com.farazjz.labassist.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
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
 * Suspension only happens when audio actually starts (see RunViewModel /
 * TtsEngine.onSpeakingStart), never while the TTS engine is still
 * initializing.
 *
 * Three guards keep the engine from ever getting stuck or noisy:
 *  - A freshly created recognizer is given a beat to bind to the speech
 *    service before [startListening] is called — starting it in the same
 *    breath is silently ignored on several devices (the classic "stuck at
 *    Starting microphone…" failure).
 *  - A READY watchdog: if no [RecognitionListener.onReadyForSpeech] and no
 *    error arrive within a few seconds of a start attempt, the recognizer is
 *    torn down, rebuilt and retried instead of waiting forever.
 *  - The media stream is MUTED while the recognizer is active, so the
 *    recognizer's own start/stop chimes (which fire every few seconds as
 *    sessions restart) are never heard. App audio — completion beep and TTS
 *    announcements — unmutes the stream first via [appAudioActive].
 *
 * Two further guards keep phantom results from firing commands:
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
    private val languageCode: String = "en-US",
    private val restartDelayMs: () -> Long,
    private val appAudioActive: () -> Boolean,
    private val onUtterance: (String) -> Unit,
    private val onHeard: (String) -> Unit,
    private val onListeningChange: (Boolean) -> Unit,
    private val onSuspendChange: (Boolean) -> Unit,
    private val onErrorMsg: (String) -> Unit
) {
    var active: Boolean = false
        private set

    private var recognizer: SpeechRecognizer? = null
    private var hardFailures = 0
    private var restartJob: Job? = null
    private var watchdogJob: Job? = null
    private var listeningNotified = false
    private var suspendNotified = false
    private var speechSeen = false
    private var awaitingReady = false
    private var lastText: String? = null
    private var lastTextAt = 0L
    @Volatile
    private var suspended = false
    private val isAvailable = SpeechRecognizer.isRecognitionAvailable(context)
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var mediaMuted = false

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            // The session responded: the watchdog can stand down.
            awaitingReady = false
            watchdogJob?.cancel()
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
            awaitingReady = false
            watchdogJob?.cancel()
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    onErrorMsg("Microphone permission missing")
                    stop()
                }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    // Quiet microphone: the session simply ended, listen again
                    // after the user-selected delay.
                    scheduleRestart(restartDelayMs())
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    // A busy recognizer rarely un-busies on its own; rebuild it.
                    destroyRecognizer()
                    if (registerHardFailure()) scheduleRestart(1_500)
                }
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
        suspendNotified = false
        speechSeen = false
        awaitingReady = false
        lastText = null
        lastTextAt = 0L
        suspended = false
        startInternal()
    }

    /** Returns true when a NEW recognizer was created (needs a bind delay). */
    private fun ensureRecognizer(): Boolean {
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(listener)
            return true
        }
        return false
    }

    private fun startInternal() {
        if (!active || suspended) return
        if (ensureRecognizer()) {
            // A freshly created recognizer must bind to the speech service
            // before it accepts audio. Calling startListening in the same
            // breath is silently ignored on several devices — no callback,
            // no error, no session — which the watchdog below would then have
            // to repair. Give it a beat instead.
            scheduleRestart(CREATE_START_DELAY_MS)
            return
        }
        val r = recognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        }
        try {
            muteMediaForMic()
            r.startListening(intent)
            armReadyWatchdog()
        } catch (_: Exception) {
            if (registerHardFailure()) scheduleRestart(1_000)
        }
    }

    /**
     * If the recognizer never became ready and never reported an error since
     * the last [startListening], the session is wedged (typical right after
     * the recognizer was recreated while TTS was talking). Tear it down and
     * rebuild instead of waiting forever on "Starting microphone…".
     */
    private fun armReadyWatchdog() {
        watchdogJob?.cancel()
        awaitingReady = true
        watchdogJob = scope.launch {
            delay(READY_WATCHDOG_MS)
            if (!active || suspended || !awaitingReady) return@launch
            if (registerHardFailure()) {
                destroyRecognizer()
                scheduleRestart(RECREATE_START_DELAY_MS)
            }
        }
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    /**
     * Releases the microphone while the app's TTS voice is speaking. Without
     * this the recognizer transcribes the app's own announcements session
     * after session, and a command spoken near an announcement is drowned in
     * the echo. Calling this when the announcement actually starts keeps the
     * mic free the instant the announcement ends.
     */
    fun suspendForSpeech() {
        if (!active || suspended) return
        suspended = true
        restartJob?.cancel()
        watchdogJob?.cancel()
        awaitingReady = false
        destroyRecognizer()
        if (!suspendNotified) {
            suspendNotified = true
            onSuspendChange(true)
        }
        // The app is talking (or is about to): the media stream must be
        // audible again for the announcement.
        unmuteMedia()
    }

    /** Hands the microphone back after the app finished talking. */
    fun resumeAfterSpeech() {
        if (!active || !suspended) return
        suspended = false
        if (suspendNotified) {
            suspendNotified = false
            onSuspendChange(false)
        }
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
        watchdogJob?.cancel()
        watchdogJob = null
        awaitingReady = false
        if (listeningNotified) {
            listeningNotified = false
            onListeningChange(false)
        }
        if (suspendNotified) {
            suspendNotified = false
            onSuspendChange(false)
        }
        destroyRecognizer()
        unmuteMedia()
    }

    /**
     * Silences the media stream while the recognizer is active so the
     * recognizer's own start-of-session chime (and end-of-session sound) is
     * never heard — with sessions restarting every few seconds, those chimes
     * become a constant annoyance. Every sound the app itself makes (the
     * completion beep, TTS announcements) goes through [unmuteMedia] first;
     * while app audio is playing the stream is simply left alone, which also
     * masks any chime that does fire.
     */
    private fun muteMediaForMic() {
        if (mediaMuted || appAudioActive()) return
        mediaMuted = true
        runCatching {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        }
    }

    /** Restores the media stream so app audio (beep / TTS) is audible. */
    fun unmuteMedia() {
        if (!mediaMuted) return
        mediaMuted = false
        runCatching {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        }
    }

    companion object {
        /** Bind delay before a freshly created recognizer starts listening. */
        private const val CREATE_START_DELAY_MS = 250L

        /** Same delay used after tearing down a wedged recognizer. */
        private const val RECREATE_START_DELAY_MS = 250L

        /** No ready/error within this window means the session is wedged. */
        private const val READY_WATCHDOG_MS = 3_000L
    }
}
