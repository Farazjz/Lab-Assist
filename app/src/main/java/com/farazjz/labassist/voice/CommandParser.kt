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
 * Risky single words ("hold", "again", "forward", "advance", "ok", "yes",
 * "no") are intentionally NOT commands. "wait" IS a pause command at the
 * user's explicit request, as are "hold on", "wait a second" and "freeze".
 * "stop" is accepted as a whole utterance only and stops immediately.
 *
 * Persian (Farsi) commands work the same way. Per the v1.4.0 decision, the
 * bare word "توقف" is mapped to PAUSE — an accidental run stop aborts the
 * whole protocol, so stopping requires an explicit verb form:
 * "متوقف کن", "قطع کن" or "پایان". Both languages stay active at once, so
 * English commands still land while the recognizer runs in fa-IR mode.
 *
 * Voice notes are prefix-captured: an utterance starting with a note trigger
 * ("note ...", "make a note ...", "یادداشت ...") stores everything after the
 * trigger as a free-text note — see [parseNote].
 */
object CommandParser {

    private val STOP = setOf(
        "stop", "stops", "stopped", "stopp", "stop protocol", "stop the protocol",
        "stop run", "stop the run", "stop everything", "stop timer", "stop the timer",
        "stop it", "stop step", "stop the step", "end protocol", "end run",
        "end everything", "abort", "abort protocol", "stock",
        // Persian — explicit stop forms only (bare "توقف" is a pause).
        "پایان", "متوقف کن", "قطع کن", "لغو", "لغو کن",
        "پایان پروتکل", "پایان کار"
    )
    private val PAUSE = setOf(
        "pause", "paused", "paus", "pauze", "paws", "pores", "pos", "pors",
        "pods", "pals", "poz", "pozz", "pause timer", "pause the timer",
        "pause step", "pause protocol", "hold on", "hold it", "freeze",
        "wait", "wait a second", "wait a moment",
        // Persian — bare "توقف" pauses; stopping needs "متوقف کن"/"پایان".
        "توقف", "توقف موقت", "مکث", "صبر", "صبر کن", "نگه دار", "فریز"
    )
    private val RESUME = setOf(
        "resume", "resumed", "resumes", "rezume", "resume timer", "resume the timer",
        "resume step", "unpause", "go ahead", "carry on", "continue",
        "continue timer", "continue the timer",
        "ادامه", "ادامه بده", "ادامه کار", "از سر بگیر"
    )
    private val NEXT = setOf(
        "next", "nexts", "nexus", "next step", "next one", "next up", "skip",
        "skip step", "skip this step", "skip it", "go on", "move on",
        "بعدی", "مرحله بعد", "مرحله بعدی", "قدم بعد", "قدم بعدی", "رد کن"
    )
    private val REPEAT = setOf(
        "repeat", "repeats", "repeated", "repeat step", "say that again",
        "say again", "what step", "whats my step", "what is my step",
        "تکرار", "تکرار کن", "دوباره بگو"
    )
    private val TIME = setOf(
        "time left", "time remaining", "how long", "how much time",
        "how much longer", "how much time left", "how much time is left",
        "whats the time left",
        "چقدر مانده", "چقدر مونده", "چقدر وقت مانده", "چقدر زمان مانده",
        "چقدر باقی مانده", "زمان باقی مانده", "وقت باقی مانده"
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
    // supported ("can you pause", "hey lab next", "بعدی لطفا").
    private val leadFillers = setOf(
        "please", "okay", "ok", "hey", "lab", "hey lab", "lab assist",
        "can you", "could you", "would you", "lab assist app",
        "لطفا", "لطفاً", "سلام"
    )
    private val tailFillers = setOf("please", "now", "لطفا", "لطفاً")

    // Longest triggers first so "make a note" wins over "note".
    private val noteTriggers = listOf(
        "make a note", "take a note", "add a note", "make note", "new note",
        "note", "یادداشت کن", "یادداشت بساز", "یادداشت"
    )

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
     * Prefix-captures a voice note. Returns the note text (original casing
     * and punctuation preserved) when the utterance starts with a note
     * trigger followed by content, or null when this was not a note.
     */
    fun parseNote(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        for (trigger in noteTriggers) {
            val isPersian = trigger[0] in '\u0600'..'\u06FF'
            val haystack = if (isPersian) trimmed else lower
            if (!haystack.startsWith(trigger)) continue
            val rest = trimmed.substring(trigger.length)
            // "notes" must not match "note": require a separator (whitespace,
            // ZWNJ or punctuation) directly after the trigger — otherwise the
            // utterance is just another word that starts with the trigger.
            val first = rest.firstOrNull() ?: return null
            if (!first.isWhitespace() && first != '\u200C' &&
                first !in ":,.\u060C\u061B\u061F-" && first != '\u2013' && first != '\u2014'
            ) continue
            val text = rest
                .replaceFirst(Regex("^[\\s\u200C:,.\u060C\u061B\u061F\u2013\u2014-]+"), "")
                .trim()
            if (text.isNotEmpty()) return text
        }
        return null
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

    /**
     * Keeps Latin letters and the Persian/Arabic script range, folding
     * Arabic-only characters onto their Persian equivalents (recognizers
     * mix them), dropping ZWNJ, diacritics and digits.
     */
    private fun normalize(raw: String): String = raw
        .lowercase()
        .replace('\u2019', ' ')
        .replace("'", "")
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace('ة', 'ه')
        .replace('\u200C', ' ')
        .replace(Regex("[\u064B-\u065F\u0670]"), "")
        .replace(Regex("[\u0660-\u0669\u06F0-\u06F9]"), " ")
        .replace(Regex("[^a-z\u0600-\u06FF ]"), " ")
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
