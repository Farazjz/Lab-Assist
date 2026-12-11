package com.farazjz.labassist

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import com.farazjz.labassist.data.ProtocolRepository

sealed class Screen {
    data object Home : Screen()
    data class Editor(val protocolId: String?) : Screen()
    data class Run(val protocolId: String) : Screen()
    data object Library : Screen()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = ProtocolRepository(app)

    var screen = mutableStateOf<Screen>(Screen.Home)
        private set

    fun openHome() {
        screen.value = Screen.Home
    }

    fun openEditor(protocolId: String?) {
        screen.value = Screen.Editor(protocolId)
    }

    fun openRun(protocolId: String) {
        screen.value = Screen.Run(protocolId)
    }

    fun openLibrary() {
        screen.value = Screen.Library
    }
}
