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
 * [onIdle] is invoked on the main thread every time an utterance finishes, so
 * callers can keep their echo guard armed until the app is actually silent.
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

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) {
            mainHandler.post { onIdle() }
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun onError(utteranceId: String?) {}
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
        get() = ready && (tts?.isSpeaking ?: false)

    fun speak(text: String, flush: Boolean = true) {
        if (text.isBlank()) return
        if (!ready) {
            pending = text
            return
        }
        try {
            tts?.speak(
                text,
                if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                "labassist_${System.currentTimeMillis()}"
            )
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
