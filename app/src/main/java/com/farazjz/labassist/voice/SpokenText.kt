package com.farazjz.labassist.voice

import com.farazjz.labassist.data.AppLang

/**
 * All spoken announcement texts, in English and Persian.
 *
 * Announcements are deliberately NOT Android string resources: the SPOKEN
 * language follows the TTS engine's capability, not the UI locale. A device
 * without Persian TTS data keeps hearing English announcements while the UI
 * is fully Persian (the fallback hint is shown in Settings).
 *
 * Texts must never contain an English command phrase unless the echo gate
 * should arm — "Paused. The timer is frozen." intentionally contains
 * "paused", which is why [CommandParser.echoGateNeeded] gates it.
 */
class SpokenText private constructor(private val fa: Boolean) {

    val callouts: List<Pair<Long, String>> = if (fa) listOf(
        120_000L to "2 دقیقه مانده",
        60_000L to "1 دقیقه مانده",
        30_000L to "30 ثانیه مانده",
        10_000L to "10 ثانیه"
    ) else listOf(
        // Spoken with the word "remaining" (not "left") so the announcement
        // can never re-trigger the TIME command through mic echo.
        120_000L to "2 minutes remaining",
        60_000L to "1 minute remaining",
        30_000L to "30 seconds remaining",
        10_000L to "10 seconds"
    )

    fun spoken(ms: Long): String {
        val total = ((ms + 999) / 1000).coerceAtLeast(1)
        val m = total / 60
        val s = total % 60
        return when {
            fa -> when {
                m > 0 && s > 0 -> "$m دقیقه و $s ثانیه"
                m > 0 -> "$m دقیقه"
                else -> "$s ثانیه"
            }
            m > 0 && s > 0 -> "$m minutes $s seconds"
            m > 0 -> if (m == 1L) "1 minute" else "$m minutes"
            else -> if (s == 1L) "1 second" else "$s seconds"
        }
    }

    fun starting(name: String): String =
        if (fa) "شروع پروتکل $name." else "Starting $name."

    fun stepOf(index: Int, total: Int, title: String): String =
        if (fa) "مرحله ${index + 1} از $total: $title." else "Step ${index + 1} of $total: $title."

    fun duration(spokenText: String): String =
        if (fa) "مدت زمان: $spokenText." else "Duration: $spokenText."

    fun timeUp(title: String): String =
        if (fa) "زمان تمام شد. $title کامل شد." else "Time. $title complete."

    fun paused(): String =
        if (fa) "توقف موقت. تایمر ایستاد." else "Paused. The timer is frozen."

    fun resuming(spokenText: String): String =
        if (fa) "ادامه. $spokenText مانده." else "Resuming. $spokenText remaining."

    fun remaining(spokenText: String): String =
        if (fa) "$spokenText مانده." else "$spokenText remaining."

    fun stoppedAt(index: Int, title: String): String =
        if (fa) "پروتکل متوقف شد در مرحله ${index + 1}: $title."
        else "Protocol stopped at step ${index + 1}: $title."

    fun finished(totalSteps: Int): String =
        if (fa) "پروتکل کامل شد. هر $totalSteps مرحله انجام شد. آفرین."
        else "Protocol complete. All $totalSteps steps done. Great work."

    fun youHave(spokenText: String): String =
        if (fa) "$spokenText مانده." else "You have $spokenText remaining."

    fun noteSaved(): String =
        if (fa) "یادداشت ذخیره شد." else "Note saved."

    fun timerStarted(label: String, spokenText: String): String =
        if (fa) "تایمر شروع شد: $label، $spokenText."
        else "Timer started: $label, $spokenText."

    fun timerDone(): String =
        if (fa) "تایمر تمام شد." else "Timer done."

    companion object {
        fun forLanguage(effectiveLang: String): SpokenText =
            SpokenText(fa = effectiveLang == AppLang.FA)
    }
}
