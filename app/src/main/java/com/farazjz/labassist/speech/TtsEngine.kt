package com.farazjz.labassist.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Small TextToSpeech wrapper. If [speak] is called before the engine finishes
 * initializing, the text is buffered and spoken once the engine is ready.
 *
 * [onIdle] is invoked on the main thread once EVERY queued utterance has
 * finished (or errored) — not per utterance — so callers can keep the
 * microphone suspended for the whole announcement and re-arm it exactly when
 * the app falls silent. Errors also count as "done": a failed utterance must
 * never leave the microphone suspended forever.
 */
class TtsEngine(
    context: Context,
    private val onIdle: () -> Unit = {}
) {

    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var ready = false

    @Volatile
    private var pending: String? = null

    /** Utterances queued but not yet finished. Guarded by the main thread. */
    private var outstanding = 0

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) {
            mainHandler.post { finishOne() }
        }

        @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
        override fun onError(utteranceId: String?) {
            mainHandler.post { finishOne() }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            mainHandler.post { finishOne() }
        }
    }

    init {
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                try {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(1.05f)
                    tts?.setOnUtteranceProgressListener(progressListener)
                } catch (_: Exception) {
                }
                pending?.let {
                    pending = null
                    speak(it)
                }
            }
        }
    }

    val isSpeaking: Boolean
        get() = ready && (outstanding > 0 || (tts?.isSpeaking ?: false))

    fun speak(text: String, flush: Boolean = true) {
        if (text.isBlank()) return
        if (!ready) {
            pending = text
            return
        }
        outstanding++
        try {
            tts?.speak(
                text,
                if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                "labassist_${System.currentTimeMillis()}"
            )
        } catch (_: Exception) {
            outstanding--
        }
    }

    private fun finishOne() {
        outstanding = (outstanding - 1).coerceAtLeast(0)
        if (outstanding == 0) onIdle()
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
        outstanding = 0
    }
}
