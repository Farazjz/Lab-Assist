package com.farazjz.labassist.voice

enum class VoiceCommand { NEXT, PAUSE, RESUME, STOP, REPEAT, TIME, UNKNOWN }

/**
 * Maps raw speech-to-text results onto app commands.
 *
 * Matching is deliberately strict: the WHOLE utterance must equal a known
 * phrase, optionally wrapped in polite fillers ("okay pause", "pause please",
 * "hey lab next"). Keyword-contains matching let ordinary lab conversation
 * ("... then continue with the next step ...") fire commands on its own: a
 * paused run resumed, steps skipped and the run stopped without the user ever
 * addressing the app.
 *
 * Risky single words ("wait", "hold", "again", "forward", "advance", "ok",
 * "yes", "no") are intentionally NOT commands. A phrase like "wait a second"
 * or "hold on" is still accepted because it is unmistakably addressed to the
 * app. "stop" is accepted as a whole utterance only and stops immediately.
 */
object CommandParser {

    private val STOP = setOf(
        "stop", "stop protocol", "stop the protocol", "stop run", "stop the run",
        "stop everything", "stop timer", "stop the timer", "stop it",
        "end protocol", "end run", "abort", "abort protocol"
    )
    private val PAUSE = setOf(
        "pause", "pause timer", "pause the timer", "pause step", "pause protocol",
        "hold on", "wait a second", "wait a moment"
    )
    private val RESUME = setOf(
        "resume", "resume timer", "resume the timer", "resume step", "unpause",
        "carry on", "continue", "continue timer", "continue the timer"
    )
    private val NEXT = setOf(
        "next", "next step", "skip", "skip step", "skip this step", "skip it",
        "go on", "move on"
    )
    private val REPEAT = setOf(
        "repeat", "repeat step", "say that again", "say again",
        "what step", "whats my step", "what is my step"
    )
    private val TIME = setOf(
        "time left", "time remaining", "how long", "how much time",
        "how much longer", "how much time left", "how much time is left",
        "minutes left", "seconds left", "whats the time left"
    )

    private val phrases: Map<VoiceCommand, Set<String>> = mapOf(
        VoiceCommand.STOP to STOP,
        VoiceCommand.PAUSE to PAUSE,
        VoiceCommand.RESUME to RESUME,
        VoiceCommand.NEXT to NEXT,
        VoiceCommand.REPEAT to REPEAT,
        VoiceCommand.TIME to TIME
    )

    /** Deterministic precedence when a phrase could belong to two sets. */
    private val actionOrder = listOf(
        VoiceCommand.STOP, VoiceCommand.PAUSE, VoiceCommand.RESUME,
        VoiceCommand.NEXT, VoiceCommand.REPEAT, VoiceCommand.TIME
    )

    // Polite fillers allowed around a command, e.g. "okay pause" or
    // "pause please". Stripped before matching.
    private val leadFillers = setOf("please", "okay", "ok", "hey", "lab")
    private val tailFillers = setOf("please", "now")

    fun parse(raw: String): VoiceCommand {
        val base = normalize(raw)
        if (base.length < 2) return VoiceCommand.UNKNOWN
        val candidates = linkedSetOf(base, stripFillers(base))
        for (cmd in actionOrder) {
            val set = phrases.getValue(cmd)
            if (candidates.any { it in set }) return cmd
        }
        return VoiceCommand.UNKNOWN
    }

    private fun normalize(raw: String): String = raw
        .lowercase()
        .replace('\u2019', ' ')
        .replace("'", "")
        .replace(Regex("[^a-z ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun stripFillers(text: String): String {
        val words = text.split(' ').filter { it.isNotBlank() }.toMutableList()
        while (words.size > 1 && words.first() in leadFillers) words.removeAt(0)
        while (words.size > 1 && words.last() in tailFillers) words.removeAt(words.lastIndex)
        return words.joinToString(" ")
    }
}
