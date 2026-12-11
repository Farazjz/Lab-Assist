package com.farazjz.labassist.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A user-editable preset shown on the Quick Timers screen. */
data class TimerPreset(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val seconds: Int
)

/** App display/voice language. "system" follows the device language. */
object AppLang {
    const val SYSTEM = "system"
    const val EN = "en"
    const val FA = "fa"

    /** Resolves the effective language: Persian only when actually chosen. */
    fun resolve(preference: String, deviceTag: String): String {
        if (preference != SYSTEM) return preference
        return if (deviceTag.lowercase().startsWith("fa")) FA else EN
    }
}

/**
 * App-wide user preferences persisted in a private SharedPreferences file and
 * exposed as StateFlows so the UI reacts immediately.
 */
object SettingsStore {

    private const val PREFS_NAME = "labassist_settings"
    private const val KEY_TTS = "tts_enabled"
    private const val KEY_DARK = "dark_theme"
    private const val KEY_MIC_RESTART = "mic_restart_ms"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_PRESETS = "timer_presets"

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

    private val _language = MutableStateFlow(AppLang.SYSTEM)
    val language: StateFlow<String> get() = _language

    private val _timerPresets = MutableStateFlow(defaultPresets())
    val timerPresets: StateFlow<List<TimerPreset>> get() = _timerPresets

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
        _language.value = p.getString(KEY_LANGUAGE, AppLang.SYSTEM) ?: AppLang.SYSTEM
        _timerPresets.value = parsePresets(p.getString(KEY_PRESETS, null)) ?: defaultPresets()
    }

    /** Reads the language preference before SettingsStore.init has run. */
    fun rawLanguage(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, AppLang.SYSTEM) ?: AppLang.SYSTEM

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

    fun setLanguage(lang: String) {
        _language.value = lang
        prefs?.edit()?.putString(KEY_LANGUAGE, lang)?.apply()
    }

    fun savePresets(presets: List<TimerPreset>) {
        _timerPresets.value = presets
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("label", p.label)
                    .put("seconds", p.seconds)
            )
        }
        prefs?.edit()?.putString(KEY_PRESETS, arr.toString())?.apply()
    }

    private fun parsePresets(text: String?): List<TimerPreset>? {
        if (text.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(text)
            val list = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val label = o.optString("label", "").trim()
                val seconds = o.optInt("seconds", 0)
                if (label.isEmpty() || seconds <= 0) null
                else TimerPreset(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    label = label,
                    seconds = seconds
                )
            }
            if (list.isEmpty()) null else list
        } catch (_: Exception) {
            null
        }
    }

    private fun defaultPresets(): List<TimerPreset> = listOf(
        TimerPreset(id = "preset_centrifuge", label = "Centrifuge", seconds = 300),
        TimerPreset(id = "preset_quick_spin", label = "Quick spin", seconds = 30),
        TimerPreset(id = "preset_water_bath", label = "Water bath", seconds = 900),
        TimerPreset(id = "preset_incubation", label = "Incubation", seconds = 600)
    )
}
