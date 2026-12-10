package com.farazjz.labassist.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Small TextToSpeech wrapper. If [speak] is called before the engine finishes
 * initializing, the text is buffered and spoken once the engine is ready.
 */
class TtsEngine(context: Context) {

    private var tts: TextToSpeech? = null

    @Volatile
    private var ready = false

    @Volatile
    private var pending: String? = null

    init {
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                try {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(1.05f)
                } catch (_: Exception) {
                }
                pending?.let {
                    speak(it)
                    pending = null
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
