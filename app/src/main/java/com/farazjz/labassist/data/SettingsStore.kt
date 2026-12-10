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

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _ttsEnabled = MutableStateFlow(true)
    val ttsEnabled: StateFlow<Boolean> get() = _ttsEnabled

    private val _darkTheme = MutableStateFlow(false)
    val darkTheme: StateFlow<Boolean> get() = _darkTheme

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
    }

    fun setTtsEnabled(enabled: Boolean) {
        _ttsEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_TTS, enabled)?.apply()
    }

    fun setDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
        prefs?.edit()?.putBoolean(KEY_DARK, dark)?.apply()
    }
}
