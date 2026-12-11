package com.farazjz.labassist.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * App-wide user preferences persisted in a private SharedPreferences file and
 * exposed as StateFlows so the UI reacts immediately.
 */
object SettingsStore {

    private const val PREFS_NAME = "labassist_settings"
    private const val KEY_TTS = "tts_enabled"
    private const val KEY_DARK = "dark_theme"
    private const val KEY_MIC_RESTART = "mic_restart_ms"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _ttsEnabled = MutableStateFlow(true)
    val ttsEnabled: StateFlow<Boolean> get() = _ttsEnabled

    private val _darkTheme = MutableStateFlow(false)
    val darkTheme: StateFlow<Boolean> get() = _darkTheme

    /**
     * How long the app waits before re-arming the microphone after a
     * recognition session ends. Faster catches more speech between sessions;
     * relaxed makes the periodic mic on/off blink less frequent.
     */
    private val _micRestartMs = MutableStateFlow(400L)
    val micRestartMs: StateFlow<Long> get() = _micRestartMs

    /** Idempotent; safe to call from any ViewModel before use. */
    fun init(context: Context) {
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    prefs = context.applicationContext
                        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                }
            }
        }
        val p = prefs ?: return
        _ttsEnabled.value = p.getBoolean(KEY_TTS, true)
        _darkTheme.value = p.getBoolean(KEY_DARK, false)
        _micRestartMs.value = p.getLong(KEY_MIC_RESTART, 400L)
    }

    fun setTtsEnabled(enabled: Boolean) {
        _ttsEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_TTS, enabled)?.apply()
    }

    fun setDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
        prefs?.edit()?.putBoolean(KEY_DARK, dark)?.apply()
    }

    fun setMicRestartMs(ms: Long) {
        _micRestartMs.value = ms
        prefs?.edit()?.putLong(KEY_MIC_RESTART, ms)?.apply()
    }
}
