package com.farazjz.labassist.voice

enum class VoiceCommand { NEXT, PAUSE, RESUME, STOP, CONFIRM, CANCEL, REPEAT, TIME, UNKNOWN }

/**
 * Maps raw speech-to-text results onto app commands using whole-word or
 * phrase matching. Deliberately tolerant ("skip this step" -> NEXT).
 */
object CommandParser {

    private val STOP = listOf("stop", "abort", "terminate", "quit", "end protocol", "end run")
    private val PAUSE = listOf("pause", "wait", "hold on", "hold")
    private val RESUME = listOf("resume", "continue", "unpause", "carry on")
    private val NEXT = listOf("next", "skip", "go on", "move on", "forward", "advance")
    private val REPEAT = listOf("repeat", "again", "say that again", "say again", "what step")
    private val TIME = listOf("time left", "how long", "how much time", "how much longer", "minutes left", "seconds left", "countdown")
    private val CONFIRM = listOf("confirm", "yes", "sure", "do it", "ok", "okay")
    private val CANCEL = listOf("cancel", "no", "don't", "dont", "never mind", "nevermind")

    fun parse(raw: String, confirmingStop: Boolean = false): VoiceCommand {
        val t = raw.lowercase().trim()
        if (t.length < 2) return VoiceCommand.UNKNOWN
        val words = t.split(Regex("[^a-z']+")).filter { it.isNotBlank() }
        fun hasAny(list: List<String>): Boolean = list.any { kw ->
            if (kw.contains(' ')) t.contains(kw) else kw in words
        }
        return if (confirmingStop) {
            when {
                hasAny(CONFIRM) -> VoiceCommand.CONFIRM
                hasAny(CANCEL) -> VoiceCommand.CANCEL
                else -> VoiceCommand.UNKNOWN
            }
        } else {
            when {
                hasAny(STOP) -> VoiceCommand.STOP
                hasAny(PAUSE) -> VoiceCommand.PAUSE
                hasAny(RESUME) -> VoiceCommand.RESUME
                hasAny(NEXT) -> VoiceCommand.NEXT
                hasAny(REPEAT) -> VoiceCommand.REPEAT
                hasAny(TIME) -> VoiceCommand.TIME
                else -> VoiceCommand.UNKNOWN
            }
        }
    }
}
