package com.farazjz.labassist.voice

enum class VoiceCommand { NEXT, PAUSE, RESUME, STOP, REPEAT, TIME, UNKNOWN }

/**
 * Maps raw speech-to-text results onto app commands.
 *
 * Matching is deliberately strict: the WHOLE utterance must equal a known
 * phrase, optionally wrapped in polite fillers ("okay pause", "pause please",
 * "hey lab next", "can you pause"). Keyword-contains matching let ordinary lab
 * conversation ("... then continue with the next step ...") fire commands on
 * its own: a paused run resumed, steps skipped and the run stopped without the
 * user ever addressing the app.
 *
 * On-device recognizers mishear short commands often — "pause" very commonly
 * comes back as "paws", "paused", "pores" or "pos" — so each command also
 * carries a curated list of homophones/mishearings. Only exact whole-utterance
 * matches against that list are accepted, which keeps conversation immune
 * while making the command itself land.
 *
 * Risky single words ("wait", "hold", "again", "forward", "advance", "ok",
 * "yes", "no") are intentionally NOT commands. A phrase like "wait a second"
 * or "hold on" is still accepted because it is unmistakably addressed to the
 * app. "stop" is accepted as a whole utterance only and stops immediately.
 */
object CommandParser {

    private val STOP = setOf(
        "stop", "stops", "stopped", "stopp", "stop protocol", "stop the protocol",
        "stop run", "stop the run", "stop everything", "stop timer", "stop the timer",
        "stop it", "stop step", "stop the step", "end protocol", "end run",
        "end everything", "abort", "abort protocol", "stock"
    )
    private val PAUSE = setOf(
        "pause", "paused", "paus", "pauze", "paws", "pores", "pos", "pors",
        "pods", "pals", "poz", "pozz", "pause timer", "pause the timer",
        "pause step", "pause protocol", "hold on", "hold it", "freeze",
        "wait a second", "wait a moment"
    )
    private val RESUME = setOf(
        "resume", "resumed", "resumes", "rezume", "resume timer", "resume the timer",
        "resume step", "unpause", "go ahead", "carry on", "continue",
        "continue timer", "continue the timer"
    )
    private val NEXT = setOf(
        "next", "nexts", "nexus", "next step", "next one", "next up", "skip",
        "skip step", "skip this step", "skip it", "go on", "move on"
    )
    private val REPEAT = setOf(
        "repeat", "repeats", "repeated", "repeat step", "say that again",
        "say again", "what step", "whats my step", "what is my step"
    )
    private val TIME = setOf(
        "time left", "time remaining", "how long", "how much time",
        "how much longer", "how much time left", "how much time is left",
        "whats the time left"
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
    // "pause please". Stripped before matching. Multi-word fillers are
    // supported ("can you pause", "hey lab next").
    private val leadFillers = setOf(
        "please", "okay", "ok", "hey", "lab", "hey lab", "lab assist",
        "can you", "could you", "would you", "lab assist app"
    )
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

    /**
     * True when [text] contains a whole command phrase as a contiguous run of
     * words. That is the only way an echo of the announcement could re-trigger
     * a command: the recognizer finalizes contiguous fragments, so if no run
     * of the announcement equals a phrase, no fragment of its echo can parse
     * into a command either. Words that merely APPEAR inside longer phrases
     * ("step" in "next step", "the" in "stop the timer") are harmless on
     * their own and do not arm the guard.
     */
    fun echoGateNeeded(text: String): Boolean {
        val words = normalize(text).split(' ').filter { it.isNotBlank() }
        for (cmd in actionOrder) {
            for (phrase in phrases.getValue(cmd)) {
                if (containsSequence(words, phrase.split(' '))) return true
            }
        }
        return false
    }

    private fun containsSequence(haystack: List<String>, needle: List<String>): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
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
        // Lead fillers, longest match first, always keeping at least one word.
        while (words.size > 1) {
            var stripped = false
            for (k in minOf(3, words.size - 1) downTo 1) {
                val candidate = words.subList(0, k).joinToString(" ")
                if (candidate in leadFillers) {
                    repeat(k) { words.removeAt(0) }
                    stripped = true
                    break
                }
            }
            if (!stripped) break
        }
        while (words.size > 1 && words.last() in tailFillers) words.removeAt(words.lastIndex)
        return words.joinToString(" ")
    }
}
