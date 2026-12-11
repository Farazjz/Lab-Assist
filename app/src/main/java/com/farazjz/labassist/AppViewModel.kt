package com.farazjz.labassist

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import com.farazjz.labassist.data.ProtocolRepository
import com.farazjz.labassist.data.RunsRepository

sealed class Screen {
    data object Home : Screen()
    data class Editor(val protocolId: String?) : Screen()
    /** Pre-run materials checklist; shown before Run when materials exist. */
    data class Checklist(val protocolId: String) : Screen()
    data class Run(val protocolId: String) : Screen()
    data object Library : Screen()
    data object History : Screen()
    data object Timers : Screen()
}

/**
 * Holds the app's single active screen plus a one-level back stack. The
 * system back gesture is routed through [back] (MainActivity's BackHandler),
 * so it always moves INSIDE the app — Home is the root, and leaving it is
 * the only way the app exits.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = ProtocolRepository(app)
    val runsRepo = RunsRepository(app)

    var screen = mutableStateOf<Screen>(Screen.Home)
        private set

    private val backStack = ArrayDeque<Screen>()

    /** True when the system back gesture should stay inside the app. */
    val canGoBack: Boolean get() = backStack.isNotEmpty()

    fun navigate(s: Screen) {
        val cur = screen.value
        if (cur != s) {
            backStack.addLast(cur)
            screen.value = s
        }
    }

    /** Pops the back stack; from the root screen this stays on Home. */
    fun back() {
        val prev = backStack.removeLastOrNull()
        screen.value = prev ?: Screen.Home
    }

    /** Returns to the root screen (used by flows that replace navigation). */
    fun openHome() {
        backStack.clear()
        screen.value = Screen.Home
    }

    fun openEditor(protocolId: String?) = navigate(Screen.Editor(protocolId))

    fun openChecklist(protocolId: String) = navigate(Screen.Checklist(protocolId))

    /** Starts a run — the run screen is a navigation root: back leaves to Home. */
    fun openRun(protocolId: String) {
        backStack.clear()
        screen.value = Screen.Run(protocolId)
    }

    fun openLibrary() = navigate(Screen.Library)

    fun openHistory() = navigate(Screen.History)

    fun openTimers() = navigate(Screen.Timers)
}
