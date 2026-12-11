package com.farazjz.labassist.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Small TextToSpeech wrapper.
 *
 * [onSpeakingStart] is invoked on the main thread the instant the app's
 * voice ACTUALLY starts playing — the caller suspends the microphone at
 * exactly that moment, so the mic keeps listening (and the banner keeps
 * working) during the TTS engine's slow initialization instead of being
 * torn down before it ever became ready.
 *
 * [onIdle] is invoked on the main thread once EVERY queued utterance has
 * finished (or errored) — not per utterance — so callers can hand the
 * microphone back the instant the app falls silent. Errors also count as
 * "done": a failed utterance must never leave the microphone suspended.
 *
 * A stale-callback watchdog force-fires [onIdle] if the engine goes quiet
 * while utterances are still outstanding: several OEM TTS engines never
 * report flushed utterances, which would otherwise keep the microphone
 * suspended forever (the "TTS on, mic dead" failure mode).
 */
class TtsEngine(
    context: Context,
    private val languageTag: String = "en-US",
    private val onSpeakingStart: () -> Unit = {},
    private val onIdle: () -> Unit = {}
) {

    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var ready = false

    @Volatile
    private var dead = false

    /** True when the requested language was missing and English is used. */
    @Volatile
    var languageFallback = false
        private set

    /** Utterances waiting for the engine to finish initializing. */
    private val queue = ArrayDeque<Pair<String, Boolean>>()

    /** Utterances submitted to the engine, awaiting a completion callback. */
    private val pendingIds = LinkedHashSet<String>()

    private var seq = 0
    private var silentFor = 0L
    private var pollArmed = false

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            mainHandler.post { onSpeakingStart() }
        }

        override fun onDone(utteranceId: String?) {
            mainHandler.post { finishOne(utteranceId) }
        }

        @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
        override fun onError(utteranceId: String?) {
            mainHandler.post { finishOne(utteranceId) }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            mainHandler.post { finishOne(utteranceId) }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            // Utterances cancelled by a QUEUE_FLUSH report here on modern
            // engines — counting them keeps the outstanding set honest.
            mainHandler.post { finishOne(utteranceId) }
        }
    }

    init {
        tts = TextToSpeech(context) { status ->
            mainHandler.post {
                if (dead) return@post
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    try {
                        // Try the requested language first; if the installed
                        // engine has no data for it (Persian is missing on
                        // many devices), fall back to English so the
                        // announcements stay intelligible rather than being
                        // garbled letter by letter.
                        val wanted = Locale.forLanguageTag(languageTag)
                        val res = tts?.setLanguage(wanted)
                        val usable = res == TextToSpeech.LANG_AVAILABLE ||
                            res == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                            res == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
                        if (!usable) {
                            tts?.language = Locale.US
                            languageFallback = true
                        }
                        tts?.setSpeechRate(1.05f)
                        tts?.setOnUtteranceProgressListener(progressListener)
                    } catch (_: Exception) {
                    }
                    drainQueue()
                } else {
                    // No usable TTS engine — nothing will ever be spoken.
                    // The microphone was never suspended (no audio ever
                    // started), so just drop the queue.
                    queue.clear()
                }
            }
        }
    }

    val isSpeaking: Boolean
        get() = ready && (pendingIds.isNotEmpty() || (tts?.isSpeaking ?: false))

    fun speak(text: String, flush: Boolean = true) {
        if (text.isBlank()) return
        mainHandler.post {
            if (dead) return@post
            if (!ready) {
                if (flush) queue.clear()
                queue.addLast(text to flush)
            } else {
                if (flush) queue.clear()
                submit(text, flush)
            }
        }
    }

    private fun drainQueue() {
        while (queue.isNotEmpty()) {
            val (text, flush) = queue.removeFirst()
            submit(text, flush)
        }
    }

    private fun submit(text: String, flush: Boolean) {
        val id = "labassist_${seq++}"
        pendingIds.add(id)
        try {
            tts?.speak(
                text,
                if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                id
            )
            ensureIdlePoll()
        } catch (_: Exception) {
            pendingIds.remove(id)
        }
    }

    private fun finishOne(utteranceId: String?) {
        if (utteranceId == null || !pendingIds.remove(utteranceId)) return
        if (pendingIds.isEmpty()) onIdle()
    }

    /**
     * While utterances are outstanding, watch the engine: if it reports no
     * speech for a couple of seconds although callbacks never arrived, its
     * progress callbacks are stuck. Force-fire [onIdle] so the microphone
     * is never left suspended for the rest of the run.
     */
    private fun ensureIdlePoll() {
        if (pollArmed || dead) return
        pollArmed = true
        mainHandler.postDelayed(pollRunnable, IDLE_POLL_MS)
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            pollArmed = false
            if (dead) return
            if (pendingIds.isNotEmpty()) {
                silentFor = if (tts?.isSpeaking == true) 0L else silentFor + IDLE_POLL_MS
                if (silentFor >= STALE_AUDIO_MS) {
                    pendingIds.clear()
                    silentFor = 0L
                    onIdle()
                } else {
                    ensureIdlePoll()
                }
            } else {
                silentFor = 0L
            }
        }
    }

    fun shutdown() {
        dead = true
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
        queue.clear()
        pendingIds.clear()
    }

    companion object {
        private const val IDLE_POLL_MS = 300L
        private const val STALE_AUDIO_MS = 2_000L
    }
}
