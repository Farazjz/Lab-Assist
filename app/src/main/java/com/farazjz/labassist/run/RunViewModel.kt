package com.farazjz.labassist.run

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.farazjz.labassist.data.AppLang
import com.farazjz.labassist.data.NoteRecord
import com.farazjz.labassist.data.Protocol
import com.farazjz.labassist.data.ProtocolRepository
import com.farazjz.labassist.data.RunRecord
import com.farazjz.labassist.data.RunStatus
import com.farazjz.labassist.data.RunsRepository
import com.farazjz.labassist.data.SettingsStore
import com.farazjz.labassist.speech.TtsEngine
import com.farazjz.labassist.voice.CommandParser
import com.farazjz.labassist.voice.SpokenText
import com.farazjz.labassist.voice.VoiceCommand
import com.farazjz.labassist.voice.VoiceEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class RunPhase { IDLE, RUNNING, PAUSED, FINISHED, STOPPED }

/** The completion beep length — the run advances right after it. */
private const val BEEP_MS = 1_500L

/** Time from step completion to the next step (beep plays within it). */
private const val AUTO_ADVANCE_MS = 1_800L

/**
 * A phantom "resume" right after a voice pause (or the reverse) must never
 * act; some recognizers replay the previous utterance once per session, and
 * that replay lands about a second after the real command.
 */
private const val TOGGLE_LOCKOUT_MS = 2_500L

/** Grace period covering the recognizer's final result for an announcement. */
private const val TTS_ECHO_GUARD_MS = 1_200L

/** Extra guard armed when the speech engine actually finishes a RISKY utterance. */
private const val TTS_TAIL_GUARD_MS = 1_200L

/**
 * Announcements whose words cannot form a command ("Step 1 of 5: Wash the
 * membrane. Duration: 4 minutes.") can never re-trigger one, so they only
 * need this short guard to swallow the recognizer's trailing audio.
 */
private const val TTS_SHORT_GUARD_MS = 500L

/** How long the "Note saved" confirmation stays on screen. */
private const val NOTE_FLASH_MS = 4_000L

/**
 * State machine for a guided protocol run: per-step countdown, completion
 * beep, spoken announcements, time callouts and voice command handling.
 *
 * Since v1.4.0 the run is also recorded into the Run History (F-1): status,
 * planned/active time, skipped steps and voice notes (F-2) are persisted when
 * the run finishes or is stopped.
 */
class RunViewModel(app: Application) : AndroidViewModel(app) {

    lateinit var repo: ProtocolRepository

    private var runsRepo: RunsRepository? = null

    var protocol by mutableStateOf<Protocol?>(null)
        private set
    var phase by mutableStateOf(RunPhase.IDLE)
        private set
    var stepIndex by mutableStateOf(0)
        private set
    var stepTitle by mutableStateOf("")
        private set
    var stepDetail by mutableStateOf("")
        private set
    var remainingMs by mutableStateOf(0L)
        private set
    var stepTotalMs by mutableStateOf(0L)
        private set
    var heardText by mutableStateOf("")
        private set
    var listening by mutableStateOf(false)
        private set
    var micPaused by mutableStateOf(false)
        private set
    var micError by mutableStateOf<String?>(null)
        private set
    var alarmRinging by mutableStateOf(false)
        private set

    /** Text of the most recent voice note, shown briefly as confirmation. */
    var lastNote by mutableStateOf<String?>(null)
        private set

    /** Number of notes captured in the current run (live counter). */
    var noteCount by mutableStateOf(0)
        private set

    private var ticker: Job? = null
    private var voice: VoiceEngine? = null
    private var tts: TtsEngine? = null
    private var beeper: ToneGenerator? = null
    private var pendingAdvance = false
    private var advanceOnResume = false
    private var endAt = 0L
    private val calloutsSeen = mutableSetOf<Long>()
    private var lastCommandAt = 0L
    private var voicePauseAt = 0L
    private var voiceResumeAt = 0L
    private var spoken = SpokenText.forLanguage(AppLang.EN)
    private var noteFlashJob: Job? = null

    /**
     * Echo guard: the recognizer keeps listening while the app speaks, and its
     * final result for the announcement arrives a moment AFTER the TTS engine
     * reports it is finished. Without a guard, an announcement containing a
     * command word (e.g. "Paused. The timer is frozen.") could trigger itself
     * and the run would resume/pause on its own.
     *
     * Announcements whose words cannot form a command only arm the short
     * guard — this is what keeps voice commands usable right after normal
     * step announcements instead of being swallowed for many seconds.
     */
    private var ttsGateUntil = 0L

    /** Whether the most recent announcement can echo into a command. */
    private var lastAnnounceRisky = false

    // Run-history bookkeeping (F-1): active time excludes pauses.
    private var runStartAt = 0L
    private var activeSince = 0L
    private var accumulatedMs = 0L
    private var completedCount = 0
    private val skippedList = mutableListOf<String>()
    private val pendingNotes = mutableListOf<NoteRecord>()

    fun attach(r: ProtocolRepository, runs: RunsRepository?) {
        repo = r
        runsRepo = runs
    }

    /** Central speaker: honours the TTS setting and arms the echo gate. */
    private fun announce(text: String, flush: Boolean = true) {
        if (!SettingsStore.ttsEnabled.value) return
        lastAnnounceRisky = CommandParser.echoGateNeeded(text)
        // The microphone is suspended by TtsEngine's onSpeakingStart — the
        // instant the app's voice ACTUALLY starts — and resumed in its idle
        // callback. Suspending only when audio really plays keeps the mic
        // alive (banner included) while the TTS engine initializes, and the
        // VoiceEngine ready-watchdog repairs any session that still wedges.
        tts?.speak(text, flush)
        ttsGateUntil = System.currentTimeMillis() +
            if (lastAnnounceRisky) TTS_ECHO_GUARD_MS else TTS_SHORT_GUARD_MS
    }

    fun start(protocolId: String) {
        if (phase != RunPhase.IDLE) return
        val p = repo.byId(protocolId) ?: return
        if (p.steps.isEmpty()) return
        protocol = p
        SettingsStore.init(getApplication())
        val eff = effectiveLang()
        spoken = SpokenText.forLanguage(eff)
        val voiceTag = if (eff == AppLang.FA) "fa-IR" else "en-US"
        if (SettingsStore.ttsEnabled.value) {
            tts = TtsEngine(
                getApplication(),
                languageTag = voiceTag,
                // Fires the instant the app's voice actually starts playing:
                // free the mic so it cannot transcribe our own announcements.
                onSpeakingStart = { voice?.suspendForSpeech() },
                onIdle = {
                    // Fires once the WHOLE announcement queue has drained (or
                    // errored, or its callbacks went stale). Hand the
                    // microphone back immediately, then re-arm the echo gate
                    // if the announcement was risky.
                    voice?.resumeAfterSpeech()
                    ttsGateUntil = System.currentTimeMillis() +
                        if (lastAnnounceRisky) TTS_TAIL_GUARD_MS else TTS_SHORT_GUARD_MS
                }
            )
        }
        voice = buildVoiceEngine(voiceTag)
        voice?.start()
        runStartAt = System.currentTimeMillis()
        activeSince = runStartAt
        accumulatedMs = 0L
        completedCount = 0
        skippedList.clear()
        pendingNotes.clear()
        noteCount = 0
        announce(spoken.starting(p.name), flush = true)
        beginStep(0)
    }

    private fun buildVoiceEngine(languageTag: String): VoiceEngine = VoiceEngine(
        getApplication(),
        viewModelScope,
        languageCode = languageTag,
        restartDelayMs = { SettingsStore.micRestartMs.value },
        appAudioActive = { tts?.isSpeaking == true || beeper != null || alarmRinging },
        onUtterance = { text -> handleUtterance(text) },
        onHeard = { heardText = it },
        onListeningChange = { listening = it },
        onSuspendChange = { micPaused = it },
        onErrorMsg = { micError = it }
    )

    private fun effectiveLang(): String = AppLang.resolve(
        SettingsStore.language.value,
        Locale.getDefault().toLanguageTag()
    )

    private fun beginStep(i: Int) {
        val p = protocol ?: return
        stopAlarm()
        if (i >= p.steps.size) {
            finishAll()
            return
        }
        stepIndex = i
        pendingAdvance = false
        advanceOnResume = false
        val s = p.steps[i]
        stepTitle = s.title
        stepDetail = s.detail
        val ms = s.seconds * 1000L
        stepTotalMs = ms
        endAt = System.currentTimeMillis() + ms
        remainingMs = ms
        calloutsSeen.clear()
        phase = RunPhase.RUNNING
        startTicker()
        val parts = mutableListOf(spoken.stepOf(i, p.steps.size, s.title))
        if (s.detail.isNotBlank()) parts.add(s.detail.trim())
        parts.add(spoken.duration(spoken.spoken(s.seconds * 1000L)))
        announce(parts.joinToString(" "), flush = false)
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive && phase == RunPhase.RUNNING) {
                val rem = endAt - System.currentTimeMillis()
                remainingMs = if (rem < 0) 0L else rem
                checkCallouts(rem)
                if (rem <= 0) {
                    onStepTimeUp()
                    return@launch
                }
                delay(200)
            }
        }
    }

    private fun checkCallouts(rem: Long) {
        for ((threshold, msg) in spoken.callouts) {
            if (rem <= threshold && threshold !in calloutsSeen && stepTotalMs >= threshold * 2) {
                calloutsSeen.add(threshold)
                announce(msg, flush = false)
            }
        }
    }

    private fun onStepTimeUp() {
        val p = protocol ?: return
        val cur = p.steps.getOrNull(stepIndex) ?: return
        completedCount++
        alarmRinging = true
        playBeep()
        announce(spoken.timeUp(cur.title), flush = true)
        if (stepIndex + 1 < p.steps.size) {
            pendingAdvance = true
            viewModelScope.launch {
                delay(AUTO_ADVANCE_MS)
                // Auto-advance only if the user has not paused meanwhile.
                if (pendingAdvance && phase == RunPhase.RUNNING && alarmRinging) {
                    beginStep(stepIndex + 1)
                }
            }
        } else {
            viewModelScope.launch {
                delay(AUTO_ADVANCE_MS)
                if (alarmRinging) {
                    finishAll()
                }
            }
        }
    }

    fun pause() {
        if (phase != RunPhase.RUNNING) return
        if (alarmRinging || pendingAdvance) advanceOnResume = true
        pendingAdvance = false
        stopAlarm()
        val now = System.currentTimeMillis()
        accumulatedMs += now - activeSince
        activeSince = 0
        remainingMs = (endAt - now).coerceAtLeast(0)
        phase = RunPhase.PAUSED
        ticker?.cancel()
        announce(spoken.paused(), flush = true)
    }

    fun resume() {
        if (phase != RunPhase.PAUSED) return
        if (advanceOnResume) {
            advanceOnResume = false
            beginStep(stepIndex + 1)
            return
        }
        activeSince = System.currentTimeMillis()
        endAt = activeSince + remainingMs
        phase = RunPhase.RUNNING
        startTicker()
        announce(spoken.resuming(spoken.spoken(remainingMs)), flush = true)
    }

    fun next() {
        when (phase) {
            RunPhase.RUNNING -> skipCurrent()
            RunPhase.PAUSED -> skipCurrent()
            else -> {}
        }
    }

    /** Manual or voice skip — the abandoned step lands in the run history. */
    private fun skipCurrent() {
        val p = protocol ?: return
        if (stepIndex + 1 < p.steps.size) {
            // Skipping the LAST step simply finishes the run — the step is
            // not "skipped", the run just ends there (recorded as partial).
            skippedList.add(p.steps[stepIndex].title)
        }
        beginStep(stepIndex + 1)
    }

    /** Stops the run immediately — voice "stop" and the ⋮ menu both use it. */
    fun stopRun() {
        if (phase == RunPhase.IDLE || phase == RunPhase.FINISHED || phase == RunPhase.STOPPED) return
        doStop()
    }

    private fun doStop() {
        stopAlarm()
        ticker?.cancel()
        phase = RunPhase.STOPPED
        recordRun(RunStatus.STOPPED)
        voice?.stop()
        listening = false
        val title = protocol?.steps?.getOrNull(stepIndex)?.title ?: ""
        announce(spoken.stoppedAt(stepIndex, title), flush = true)
    }

    private fun finishAll() {
        stopAlarm()
        ticker?.cancel()
        phase = RunPhase.FINISHED
        recordRun(RunStatus.COMPLETED)
        voice?.stop()
        listening = false
        announce(spoken.finished(protocol?.steps?.size ?: 0), flush = true)
    }

    /** Writes the finished run into the Run History (planned/actual, skips, notes). */
    private fun recordRun(status: String) {
        val p = protocol ?: return
        val store = runsRepo ?: return
        val now = System.currentTimeMillis()
        if (activeSince > 0) {
            accumulatedMs += now - activeSince
            activeSince = 0
        }
        store.add(
            RunRecord(
                protocolId = p.id,
                protocolName = p.name,
                startedAt = runStartAt,
                endedAt = now,
                status = status,
                plannedSeconds = p.totalSeconds,
                actualSeconds = (accumulatedMs / 1000).toInt(),
                stepsTotal = p.steps.size,
                stepsCompleted = completedCount,
                skippedSteps = skippedList.toList(),
                notes = pendingNotes.toList()
            )
        )
    }

    fun restartMic() {
        micError = null
        if (voice == null && protocol != null) {
            voice = buildVoiceEngine(
                if (effectiveLang() == AppLang.FA) "fa-IR" else "en-US"
            )
        }
        voice?.restart()
    }

    /**
     * Every final recognition result arrives here. Parsing is strict (whole
     * phrase) and VoiceEngine only forwards results from sessions where real
     * speech was detected, so replayed recognizer output cannot act.
     */
    private fun handleUtterance(text: String) {
        // Ignore anything heard while the app itself is talking (mic echo) and
        // for the echo-guard window after each announcement.
        if (tts?.isSpeaking == true) return
        if (System.currentTimeMillis() < ttsGateUntil) return
        // Burst guard: a replayed or immediately repeated result must not fire
        // a second command (or a second note).
        val now = System.currentTimeMillis()
        if (now - lastCommandAt < 600) return
        // Voice notes (F-2): prefix capture, checked BEFORE the strict command
        // parse — "note" never matches a command phrase, but this order keeps
        // the two paths unambiguous.
        val note = CommandParser.parseNote(text)
        if (note != null) {
            lastCommandAt = now
            saveNote(note)
            return
        }
        val cmd = CommandParser.parse(text)
        if (cmd == VoiceCommand.UNKNOWN) return
        lastCommandAt = now
        // Toggle lockout: a "resume" landing seconds after a voice pause is a
        // replay, not the user — and vice versa.
        if (cmd == VoiceCommand.RESUME && now - voicePauseAt < TOGGLE_LOCKOUT_MS) return
        if (cmd == VoiceCommand.PAUSE && now - voiceResumeAt < TOGGLE_LOCKOUT_MS) return
        when (cmd) {
            VoiceCommand.STOP -> stopRun()
            VoiceCommand.PAUSE -> {
                voicePauseAt = now
                pause()
            }
            VoiceCommand.RESUME -> {
                voiceResumeAt = now
                resume()
            }
            VoiceCommand.NEXT -> next()
            VoiceCommand.REPEAT -> repeatStep()
            VoiceCommand.TIME -> announceTime()
            else -> {}
        }
    }

    /** Buffers the note and confirms it (voice when TTS is on, beep otherwise). */
    private fun saveNote(text: String) {
        pendingNotes.add(
            NoteRecord(
                text = text,
                stepIndex = stepIndex,
                stepTitle = stepTitle,
                at = System.currentTimeMillis()
            )
        )
        noteCount = pendingNotes.size
        lastNote = text
        noteFlashJob?.cancel()
        noteFlashJob = viewModelScope.launch {
            delay(NOTE_FLASH_MS)
            lastNote = null
        }
        if (SettingsStore.ttsEnabled.value) {
            // "Note saved." contains no command words — short echo guard only.
            announce(spoken.noteSaved(), flush = true)
        } else {
            playNoteBeep()
        }
    }

    fun repeatStep() {
        val p = protocol ?: return
        val s = p.steps.getOrNull(stepIndex) ?: return
        val rem = if (phase == RunPhase.PAUSED) remainingMs else endAt - System.currentTimeMillis()
        val parts = mutableListOf(spoken.stepOf(stepIndex, p.steps.size, s.title))
        if (s.detail.isNotBlank()) parts.add(s.detail.trim())
        if (phase == RunPhase.RUNNING || phase == RunPhase.PAUSED) {
            parts.add(spoken.remaining(spoken.spoken(rem.coerceAtLeast(0))))
        }
        announce(parts.joinToString(" "), flush = true)
    }

    private fun announceTime() {
        if (phase != RunPhase.RUNNING && phase != RunPhase.PAUSED) return
        val rem = if (phase == RunPhase.PAUSED) remainingMs else endAt - System.currentTimeMillis()
        announce(spoken.youHave(spoken.spoken(rem.coerceAtLeast(0))), flush = true)
    }

    /**
     * Short completion signal: a plain beep for ~1.5 s on the media stream.
     * Deliberately NOT a looping alarm — the run moves on by itself right
     * after it (see AUTO_ADVANCE_MS).
     */
    private fun playBeep() {
        // The media stream is muted while the recognizer listens (mic chime
        // suppression) — unmute it first so the beep is actually heard.
        voice?.unmuteMedia()
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, BEEP_MS.toInt())
            beeper = tg
            viewModelScope.launch {
                delay(BEEP_MS + 400)
                releaseBeeper()
            }
        } catch (_: Exception) {
            try {
                ToneGenerator(AudioManager.STREAM_MUSIC, 100)
                    .startTone(ToneGenerator.TONE_PROP_BEEP2, 1_000)
            } catch (_: Exception) {
            }
        }
    }

    /** One short beep confirming a saved note when TTS is off. */
    private fun playNoteBeep() {
        voice?.unmuteMedia()
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            beeper = tg
            viewModelScope.launch {
                delay(700)
                releaseBeeper()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseBeeper() {
        try {
            beeper?.release()
        } catch (_: Exception) {
        }
        beeper = null
    }

    private fun stopAlarm() {
        alarmRinging = false
        releaseBeeper()
    }

    override fun onCleared() {
        ticker?.cancel()
        noteFlashJob?.cancel()
        stopAlarm()
        voice?.stop()
        tts?.shutdown()
    }

    fun reset() {
        ticker?.cancel()
        noteFlashJob?.cancel()
        stopAlarm()
        voice?.stop()
        voice = null
        tts?.shutdown()
        tts = null
        protocol = null
        phase = RunPhase.IDLE
        stepIndex = 0
        stepTitle = ""
        stepDetail = ""
        remainingMs = 0
        stepTotalMs = 0
        heardText = ""
        listening = false
        micPaused = false
        micError = null
        lastNote = null
        noteCount = 0
        pendingAdvance = false
        advanceOnResume = false
        endAt = 0
        ttsGateUntil = 0
        lastAnnounceRisky = false
        lastCommandAt = 0
        voicePauseAt = 0
        voiceResumeAt = 0
        runStartAt = 0
        activeSince = 0
        accumulatedMs = 0
        completedCount = 0
        skippedList.clear()
        pendingNotes.clear()
        calloutsSeen.clear()
    }
}
