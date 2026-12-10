package com.farazjz.labassist.run

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.farazjz.labassist.data.Protocol
import com.farazjz.labassist.data.ProtocolRepository
import com.farazjz.labassist.data.SettingsStore
import com.farazjz.labassist.speech.TtsEngine
import com.farazjz.labassist.voice.CommandParser
import com.farazjz.labassist.voice.VoiceCommand
import com.farazjz.labassist.voice.VoiceEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RunPhase { IDLE, RUNNING, PAUSED, FINISHED, STOPPED }

/** Grace period covering the recognizer's final result for an announcement. */
private const val TTS_ECHO_GUARD_MS = 1_200L

/** Extra guard armed when the speech engine actually finishes an utterance. */
private const val TTS_TAIL_GUARD_MS = 1_800L

/**
 * State machine for a guided protocol run: per-step countdown, alarm ring,
 * spoken announcements, time callouts and voice command handling.
 */
class RunViewModel(app: Application) : AndroidViewModel(app) {

    lateinit var repo: ProtocolRepository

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
    var micError by mutableStateOf<String?>(null)
        private set
    var confirmingStop by mutableStateOf(false)
        private set
    var alarmRinging by mutableStateOf(false)
        private set

    private var ticker: Job? = null
    private var voice: VoiceEngine? = null
    private var tts: TtsEngine? = null
    private var alarmPlayer: MediaPlayer? = null
    private var pendingAdvance = false
    private var advanceOnResume = false
    private var endAt = 0L
    private val callouts = mutableSetOf<Long>()
    private var confirmJob: Job? = null
    private var lastCommandAt = 0L

    /**
     * Echo guard: the recognizer keeps listening while the app speaks, and its
     * final result for the announcement arrives a moment AFTER the TTS engine
     * reports it is finished. Without a guard, an announcement containing a
     * command word (e.g. "Paused. Say resume ...") would trigger itself and
     * the run would resume/pause on its own. Every announcement arms this gate;
     * voice commands are ignored until it expires.
     */
    private var ttsGateUntil = 0L

    // Spoken with the word "remaining" (not "left") so the announcement can
    // never re-trigger the TIME command through mic echo.
    private val calloutList = listOf(
        120_000L to "2 minutes remaining",
        60_000L to "1 minute remaining",
        30_000L to "30 seconds remaining",
        10_000L to "10 seconds"
    )

    fun attach(r: ProtocolRepository) {
        repo = r
    }

    /** Central speaker: honours the TTS setting and arms the echo gate. */
    private fun announce(text: String, flush: Boolean = true) {
        if (!SettingsStore.ttsEnabled.value) return
        tts?.speak(text, flush)
        ttsGateUntil = System.currentTimeMillis() + TTS_ECHO_GUARD_MS
    }

    fun start(protocolId: String) {
        if (phase != RunPhase.IDLE) return
        val p = repo.byId(protocolId) ?: return
        if (p.steps.isEmpty()) return
        protocol = p
        SettingsStore.init(getApplication())
        if (SettingsStore.ttsEnabled.value) {
            tts = TtsEngine(getApplication()) {
                // The recognizer delivers its final result for an announcement a
                // moment after the engine reports completion; re-arm the gate
                // until the app is really silent.
                ttsGateUntil = System.currentTimeMillis() + TTS_TAIL_GUARD_MS
            }
        }
        voice = VoiceEngine(
            getApplication(),
            viewModelScope,
            onUtterance = { text -> handleUtterance(text) },
            onHeard = { heardText = it },
            onListeningChange = { listening = it },
            onErrorMsg = { micError = it }
        )
        voice?.start()
        announce("Starting ${p.name}.", flush = true)
        beginStep(0)
    }

    private fun beginStep(i: Int) {
        val p = protocol ?: return
        stopAlarm()
        clearConfirm()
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
        callouts.clear()
        phase = RunPhase.RUNNING
        startTicker()
        val parts = mutableListOf("Step ${i + 1} of ${p.steps.size}: ${s.title}.")
        if (s.detail.isNotBlank()) parts.add(s.detail.trim())
        parts.add("Duration: ${spokenRemaining(s.seconds * 1000L)}.")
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
        for ((threshold, msg) in calloutList) {
            if (rem <= threshold && threshold !in callouts && stepTotalMs >= threshold * 2) {
                callouts.add(threshold)
                announce(msg, flush = false)
            }
        }
    }

    private fun onStepTimeUp() {
        val p = protocol ?: return
        val cur = p.steps.getOrNull(stepIndex) ?: return
        alarmRinging = true
        playAlarm()
        announce("Time. ${cur.title} complete.", flush = true)
        if (stepIndex + 1 < p.steps.size) {
            pendingAdvance = true
            viewModelScope.launch {
                delay(3500)
                // Auto-advance only if the user has not paused meanwhile.
                if (pendingAdvance && phase == RunPhase.RUNNING && alarmRinging) {
                    beginStep(stepIndex + 1)
                }
            }
        } else {
            viewModelScope.launch {
                delay(3500)
                if (alarmRinging) {
                    finishAll()
                }
            }
        }
    }

    fun pause() {
        if (phase != RunPhase.RUNNING) return
        clearConfirm()
        if (alarmRinging || pendingAdvance) advanceOnResume = true
        pendingAdvance = false
        stopAlarm()
        remainingMs = (endAt - System.currentTimeMillis()).coerceAtLeast(0)
        phase = RunPhase.PAUSED
        ticker?.cancel()
        // No command words in this sentence: even without the echo guard the
        // app's own voice must never be able to resume the timer.
        announce("Paused. The timer is frozen.", flush = true)
    }

    fun resume() {
        if (phase != RunPhase.PAUSED) return
        clearConfirm()
        if (advanceOnResume) {
            advanceOnResume = false
            beginStep(stepIndex + 1)
            return
        }
        endAt = System.currentTimeMillis() + remainingMs
        phase = RunPhase.RUNNING
        startTicker()
        announce("Resuming. ${spokenRemaining(remainingMs)} remaining.", flush = true)
    }

    fun next() {
        when (phase) {
            RunPhase.RUNNING -> beginStep(stepIndex + 1)
            RunPhase.PAUSED -> beginStep(stepIndex + 1)
            else -> {}
        }
    }

    fun requestStop() {
        if (phase == RunPhase.IDLE || phase == RunPhase.FINISHED || phase == RunPhase.STOPPED) return
        confirmingStop = true
        announce("Stopping the protocol. Say confirm or cancel.", flush = true)
        // The confirmation must not linger forever (especially with TTS off,
        // where the request is silent): fall back to the run after a while.
        confirmJob?.cancel()
        confirmJob = viewModelScope.launch {
            delay(12_000)
            if (confirmingStop) {
                clearConfirm()
                announce("Stop cancelled.", flush = true)
            }
        }
    }

    private fun clearConfirm() {
        confirmingStop = false
        confirmJob?.cancel()
        confirmJob = null
    }

    private fun doStop() {
        clearConfirm()
        stopAlarm()
        ticker?.cancel()
        phase = RunPhase.STOPPED
        voice?.stop()
        listening = false
        val title = protocol?.steps?.getOrNull(stepIndex)?.title ?: ""
        announce("Protocol stopped at step ${stepIndex + 1}: $title.", flush = true)
    }

    private fun finishAll() {
        clearConfirm()
        stopAlarm()
        ticker?.cancel()
        phase = RunPhase.FINISHED
        voice?.stop()
        listening = false
        announce("Protocol complete. All ${protocol?.steps?.size ?: 0} steps done. Great work.", flush = true)
    }

    fun restartMic() {
        micError = null
        if (voice == null && protocol != null) {
            voice = VoiceEngine(
                getApplication(),
                viewModelScope,
                onUtterance = { text -> handleUtterance(text) },
                onHeard = { heardText = it },
                onListeningChange = { listening = it },
                onErrorMsg = { micError = it }
            )
        }
        voice?.restart()
    }

    /**
     * Every final recognition result arrives here. Parsing is strict (whole
     * phrase), and the current confirmation state decides which vocabulary is
     * accepted — previously the recognizer was never told that a stop was being
     * confirmed, so "confirm"/"cancel" could never work by voice.
     */
    private fun handleUtterance(text: String) {
        // Ignore anything heard while the app itself is talking (mic echo) and
        // for the echo-guard window after each announcement.
        if (tts?.isSpeaking == true) return
        if (System.currentTimeMillis() < ttsGateUntil) return
        val cmd = CommandParser.parse(text, confirmingStop)
        if (cmd == VoiceCommand.UNKNOWN) return
        // Burst guard: a replayed or immediately repeated result must not fire
        // a second command.
        val now = System.currentTimeMillis()
        if (now - lastCommandAt < 600) return
        lastCommandAt = now
        if (confirmingStop) {
            when (cmd) {
                VoiceCommand.CONFIRM -> doStop()
                VoiceCommand.CANCEL -> {
                    clearConfirm()
                    announce("Cancelled.", flush = true)
                }
                else -> {}
            }
            return
        }
        when (cmd) {
            VoiceCommand.STOP -> requestStop()
            VoiceCommand.PAUSE -> pause()
            VoiceCommand.RESUME -> resume()
            VoiceCommand.NEXT -> next()
            VoiceCommand.REPEAT -> repeatStep()
            VoiceCommand.TIME -> announceTime()
            else -> {}
        }
    }

    private fun repeatStep() {
        val p = protocol ?: return
        val s = p.steps.getOrNull(stepIndex) ?: return
        val rem = if (phase == RunPhase.PAUSED) remainingMs else endAt - System.currentTimeMillis()
        val parts = mutableListOf("Step ${stepIndex + 1} of ${p.steps.size}: ${s.title}.")
        if (s.detail.isNotBlank()) parts.add(s.detail.trim())
        if (phase == RunPhase.RUNNING || phase == RunPhase.PAUSED) {
            parts.add("${spokenRemaining(rem.coerceAtLeast(0))} remaining.")
        }
        announce(parts.joinToString(" "), flush = true)
    }

    private fun announceTime() {
        if (phase != RunPhase.RUNNING && phase != RunPhase.PAUSED) return
        val rem = if (phase == RunPhase.PAUSED) remainingMs else endAt - System.currentTimeMillis()
        announce("You have ${spokenRemaining(rem.coerceAtLeast(0))} remaining.", flush = true)
    }

    private fun playAlarm() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(getApplication(), uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            alarmPlayer = mp
        } catch (_: Exception) {
            try {
                ToneGenerator(AudioManager.STREAM_ALARM, 100)
                    .startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 3000)
            } catch (_: Exception) {
            }
        }
    }

    private fun stopAlarm() {
        alarmRinging = false
        try {
            alarmPlayer?.stop()
            alarmPlayer?.release()
        } catch (_: Exception) {
        }
        alarmPlayer = null
    }

    private fun spokenRemaining(ms: Long): String {
        val total = ((ms + 999) / 1000).coerceAtLeast(1)
        val m = total / 60
        val s = total % 60
        return when {
            m > 0 && s > 0 -> "$m minutes $s seconds"
            m > 0 -> if (m == 1L) "1 minute" else "$m minutes"
            else -> if (s == 1L) "1 second" else "$s seconds"
        }
    }

    override fun onCleared() {
        ticker?.cancel()
        confirmJob?.cancel()
        stopAlarm()
        voice?.stop()
        tts?.shutdown()
    }

    fun reset() {
        ticker?.cancel()
        clearConfirm()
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
        micError = null
        pendingAdvance = false
        advanceOnResume = false
        endAt = 0
        ttsGateUntil = 0
        lastCommandAt = 0
        callouts.clear()
    }
}
