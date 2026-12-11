package com.farazjz.labassist.timer

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.farazjz.labassist.data.AppLang
import com.farazjz.labassist.data.SettingsStore
import com.farazjz.labassist.data.TimerPreset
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

enum class TimerPhase { IDLE, RUNNING, PAUSED, RINGING, DONE }

/**
 * One running quick timer — presets are NOT runs: per the v1.4.0 decision D6
 * quick timers never write into the Run History.
 */
data class ActiveTimer(
    val presetId: String,
    val label: String,
    val totalMs: Long
)

/** Beep length for the completion alarm. */
private const val ALARM_BEEP_MS = 1_200L

/** The alarm re-beeps while ringing but never longer than this (battery). */
private const val MAX_ALARM_BEEPS = 10

private const val TOGGLE_LOCKOUT_MS = 2_500L
private const val TTS_ECHO_GUARD_MS = 1_200L
private const val TTS_TAIL_GUARD_MS = 1_200L
private const val TTS_SHORT_GUARD_MS = 500L

/**
 * State machine behind the Quick Timers screen: a single countdown timer with
 * pause/resume/restart, a completion alarm and the same voice commands as a
 * protocol run (pause, resume, repeat, time left, stop — English and Persian).
 */
class TimerViewModel(app: Application) : AndroidViewModel(app) {

    var active by mutableStateOf<ActiveTimer?>(null)
        private set
    var phase by mutableStateOf(TimerPhase.IDLE)
        private set
    var remainingMs by mutableStateOf(0L)
        private set
    var heardText by mutableStateOf("")
        private set
    var listening by mutableStateOf(false)
        private set
    var micPaused by mutableStateOf(false)
        private set
    var micError by mutableStateOf<String?>(null)
        private set

    private var ticker: Job? = null
    private var alarmJob: Job? = null
    private var voice: VoiceEngine? = null
    private var tts: TtsEngine? = null
    private var beeper: ToneGenerator? = null
    private var endAt = 0L
    private var lastCommandAt = 0L
    private var voicePauseAt = 0L
    private var voiceResumeAt = 0L
    private var spoken = SpokenText.forLanguage(AppLang.EN)

    private var ttsGateUntil = 0L
    private var lastAnnounceRisky = false

    private fun effectiveLang(): String = AppLang.resolve(
        SettingsStore.language.value,
        Locale.getDefault().toLanguageTag()
    )

    private fun announce(text: String, flush: Boolean = true) {
        if (!SettingsStore.ttsEnabled.value) return
        lastAnnounceRisky = CommandParser.echoGateNeeded(text)
        tts?.speak(text, flush)
        ttsGateUntil = System.currentTimeMillis() +
            if (lastAnnounceRisky) TTS_ECHO_GUARD_MS else TTS_SHORT_GUARD_MS
    }

    /** Arms TTS + microphone for the upcoming timer (idempotent). */
    private fun ensureEngines() {
        SettingsStore.init(getApplication())
        val eff = effectiveLang()
        spoken = SpokenText.forLanguage(eff)
        val tag = if (eff == AppLang.FA) "fa-IR" else "en-US"
        if (SettingsStore.ttsEnabled.value && tts == null) {
            tts = TtsEngine(
                getApplication(),
                languageTag = tag,
                onSpeakingStart = { voice?.suspendForSpeech() },
                onIdle = {
                    voice?.resumeAfterSpeech()
                    ttsGateUntil = System.currentTimeMillis() +
                        if (lastAnnounceRisky) TTS_TAIL_GUARD_MS else TTS_SHORT_GUARD_MS
                }
            )
        }
        if (voice == null) {
            voice = VoiceEngine(
                getApplication(),
                viewModelScope,
                languageCode = tag,
                restartDelayMs = { SettingsStore.micRestartMs.value },
                appAudioActive = { tts?.isSpeaking == true || beeper != null },
                onUtterance = { handleUtterance(it) },
                onHeard = { heardText = it },
                onListeningChange = { listening = it },
                onSuspendChange = { micPaused = it },
                onErrorMsg = { micError = it }
            )
            voice?.start()
        }
    }

    fun startPreset(preset: TimerPreset) {
        ensureEngines()
        stopAlarm()
        active = ActiveTimer(preset.id, preset.label, preset.seconds * 1000L)
        endAt = System.currentTimeMillis() + preset.seconds * 1000L
        remainingMs = preset.seconds * 1000L
        phase = TimerPhase.RUNNING
        startTicker()
        announce(spoken.timerStarted(preset.label, spoken.spoken(preset.seconds * 1000L)))
    }

    fun pause() {
        if (phase != TimerPhase.RUNNING) return
        remainingMs = (endAt - System.currentTimeMillis()).coerceAtLeast(0)
        phase = TimerPhase.PAUSED
        ticker?.cancel()
        announce(spoken.paused(), flush = true)
    }

    fun resume() {
        if (phase != TimerPhase.PAUSED) return
        endAt = System.currentTimeMillis() + remainingMs
        phase = TimerPhase.RUNNING
        startTicker()
        announce(spoken.resuming(spoken.spoken(remainingMs)), flush = true)
    }

    /** Manual or voice stop: silences the alarm or cancels the timer. */
    fun stop() {
        when (phase) {
            TimerPhase.RINGING -> stopAlarm() // alarm silenced, card stays
            TimerPhase.DONE -> clear()
            else -> clear()
        }
    }

    /** Restarts the same timer from full duration. */
    fun restart() {
        val a = active ?: return
        stopAlarm()
        endAt = System.currentTimeMillis() + a.totalMs
        remainingMs = a.totalMs
        phase = TimerPhase.RUNNING
        startTicker()
        announce(spoken.timerStarted(a.label, spoken.spoken(a.totalMs)))
    }

    /** Exits the timer card entirely. */
    fun clear() {
        stopAlarm()
        ticker?.cancel()
        voice?.stop()
        voice = null
        tts?.shutdown()
        tts = null
        active = null
        phase = TimerPhase.IDLE
        remainingMs = 0
        heardText = ""
        listening = false
        micPaused = false
        micError = null
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive && phase == TimerPhase.RUNNING) {
                val rem = endAt - System.currentTimeMillis()
                remainingMs = if (rem < 0) 0L else rem
                if (rem <= 0) {
                    onTimeUp()
                    return@launch
                }
                delay(200)
            }
        }
    }

    private fun onTimeUp() {
        phase = TimerPhase.RINGING
        announce(spoken.timerDone(), flush = true)
        alarmJob?.cancel()
        alarmJob = viewModelScope.launch {
            var beeps = 0
            while (isActive && phase == TimerPhase.RINGING && beeps < MAX_ALARM_BEEPS) {
                playAlarmBeep()
                beeps++
                delay(ALARM_BEEP_MS + 800)
            }
            // Give up ringing after the cap so the phone does not beep all
            // afternoon if the user never comes back.
            if (phase == TimerPhase.RINGING) phase = TimerPhase.DONE
        }
    }

    private fun playAlarmBeep() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, ALARM_BEEP_MS.toInt())
            beeper = tg
            viewModelScope.launch {
                delay(ALARM_BEEP_MS + 300)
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
        alarmJob?.cancel()
        releaseBeeper()
        if (phase == TimerPhase.RINGING) phase = TimerPhase.DONE
    }

    private fun handleUtterance(text: String) {
        if (tts?.isSpeaking == true) return
        if (System.currentTimeMillis() < ttsGateUntil) return
        val now = System.currentTimeMillis()
        if (now - lastCommandAt < 600) return
        // Notes are a run-only feature (D6: quick timers write no history).
        val cmd = CommandParser.parse(text)
        if (cmd == VoiceCommand.UNKNOWN) return
        lastCommandAt = now
        if (cmd == VoiceCommand.RESUME && now - voicePauseAt < TOGGLE_LOCKOUT_MS) return
        if (cmd == VoiceCommand.PAUSE && now - voiceResumeAt < TOGGLE_LOCKOUT_MS) return
        when (cmd) {
            VoiceCommand.STOP -> stop()
            VoiceCommand.PAUSE -> {
                voicePauseAt = now
                pause()
            }
            VoiceCommand.RESUME -> {
                voiceResumeAt = now
                resume()
            }
            VoiceCommand.REPEAT -> repeatInfo()
            VoiceCommand.TIME -> announceTime()
            else -> {}
        }
    }

    private fun repeatInfo() {
        val a = active ?: return
        val rem = if (phase == TimerPhase.PAUSED) remainingMs else endAt - System.currentTimeMillis()
        announce(spoken.timerStarted(a.label, spoken.spoken(rem.coerceAtLeast(0))), flush = true)
    }

    private fun announceTime() {
        if (phase != TimerPhase.RUNNING && phase != TimerPhase.PAUSED) return
        val rem = if (phase == TimerPhase.PAUSED) remainingMs else endAt - System.currentTimeMillis()
        announce(spoken.youHave(spoken.spoken(rem.coerceAtLeast(0))), flush = true)
    }

    fun restartMic() {
        micError = null
        voice?.restart()
    }

    override fun onCleared() {
        ticker?.cancel()
        alarmJob?.cancel()
        releaseBeeper()
        voice?.stop()
        tts?.shutdown()
    }
}
