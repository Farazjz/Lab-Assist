package com.farazjz.labassist

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farazjz.labassist.data.SettingsStore
import com.farazjz.labassist.ui.EditorScreen
import com.farazjz.labassist.ui.HomeScreen
import com.farazjz.labassist.ui.LibraryScreen
import com.farazjz.labassist.ui.RunScreen
import com.farazjz.labassist.ui.theme.DarkBackground
import com.farazjz.labassist.ui.theme.LabAssistTheme
import com.farazjz.labassist.ui.theme.LabBackground

class MainActivity : ComponentActivity() {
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
                    when (val s = appVm.screen.value) {
                        Screen.Home -> HomeScreen(appVm)
                        is Screen.Editor -> EditorScreen(appVm, s.protocolId)
                        is Screen.Run -> RunScreen(appVm, s.protocolId)
                        Screen.Library -> LibraryScreen(appVm)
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
