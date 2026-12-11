package com.farazjz.labassist

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farazjz.labassist.data.AppLang
import com.farazjz.labassist.data.SettingsStore
import com.farazjz.labassist.ui.ChecklistScreen
import com.farazjz.labassist.ui.EditorScreen
import com.farazjz.labassist.ui.HistoryScreen
import com.farazjz.labassist.ui.HomeScreen
import com.farazjz.labassist.ui.LibraryScreen
import com.farazjz.labassist.ui.RunScreen
import com.farazjz.labassist.ui.TimersScreen
import com.farazjz.labassist.ui.theme.DarkBackground
import com.farazjz.labassist.ui.theme.LabAssistTheme
import com.farazjz.labassist.ui.theme.LabBackground
import java.util.Locale

class MainActivity : ComponentActivity() {

    /**
     * Wraps the base context with the user-chosen language (v1.4.0 Farsi
     * support). The preference is read straight from SharedPreferences
     * because SettingsStore.init runs later, inside onCreate. With a Persian
     * context the whole view hierarchy is laid out RTL automatically.
     */
    override fun attachBaseContext(newBase: Context) {
        val pref = SettingsStore.rawLanguage(newBase)
        val effective = AppLang.resolve(pref, Locale.getDefault().toLanguageTag())
        super.attachBaseContext(Locales.wrap(newBase, effective))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Load preferences before the first composition so the saved theme
        // applies immediately without a light-theme flash.
        SettingsStore.init(this)
        setContent {
            LabAssistTheme {
                StatusBarSync()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val appVm: AppViewModel = viewModel()
                    // The system back gesture must navigate INSIDE the app,
                    // never exit it. Screens that register their own
                    // BackHandler (Run, Editor-with-changes) take precedence;
                    // this one pops the navigation stack for everything else
                    // (Library, History, Timers, Checklist, plain Editor).
                    BackHandler(enabled = appVm.canGoBack) { appVm.back() }
                    when (val s = appVm.screen.value) {
                        Screen.Home -> HomeScreen(appVm)
                        is Screen.Editor -> EditorScreen(appVm, s.protocolId)
                        is Screen.Checklist -> ChecklistScreen(appVm, s.protocolId)
                        is Screen.Run -> RunScreen(appVm, s.protocolId)
                        Screen.Library -> LibraryScreen(appVm)
                        Screen.History -> HistoryScreen(appVm)
                        Screen.Timers -> TimersScreen(appVm)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBarSync() {
    val dark by SettingsStore.darkTheme.collectAsState()
    val view = LocalView.current
    DisposableEffect(dark) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            window.statusBarColor = if (dark) DarkBackground.toArgb() else LabBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }
        onDispose { }
    }
}

/** Applies a language override; returns the context untouched for "system". */
object Locales {
    fun wrap(context: Context, effectiveLang: String): Context {
        if (effectiveLang != AppLang.FA && effectiveLang != AppLang.EN) return context
        val locale = if (effectiveLang == AppLang.FA) Locale("fa") else Locale.US
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
