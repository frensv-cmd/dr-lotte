package nl.drlotte.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.drlotte.app.data.Store
import nl.drlotte.app.session.SessionController
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.Tab
import nl.drlotte.app.ui.screens.BreathingScreen
import nl.drlotte.app.ui.screens.ConversationScreen
import nl.drlotte.app.ui.screens.GuidedScreen
import nl.drlotte.app.ui.screens.MainScreen
import nl.drlotte.app.ui.screens.OnboardingScreen
import nl.drlotte.app.ui.screens.SessionScreen
import nl.drlotte.app.ui.screens.SettingsScreen
import nl.drlotte.app.ui.screens.SilentTimerScreen
import nl.drlotte.app.ui.theme.DrLotteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        setContent { DrLotteTheme { App() } }
    }
}

@Composable
private fun App() {
    val data by Store.data.collectAsStateWithLifecycle()
    val session by SessionController.state.collectAsStateWithLifecycle()
    val stack = remember { mutableStateListOf<Screen>(Screen.Main(Tab.TODAY)) }
    val nav = remember { Nav(stack) }

    // A running session always comes back to the front (e.g. reopened from the notification).
    LaunchedEffect(session.active) {
        if (session.active && stack.lastOrNull() !is Screen.Session) nav.push(Screen.Session(session.exerciseId!!))
    }

    if (!data.onboarded) { OnboardingScreen(); return }

    BackHandler(enabled = stack.size > 1) { nav.pop() }
    when (val s = stack.last()) {
        is Screen.Main -> MainScreen(s.tab, nav)
        is Screen.Breathing -> BreathingScreen(s.patternId, nav)
        is Screen.Guided -> GuidedScreen(s.exerciseId, nav)
        is Screen.Silent -> SilentTimerScreen(nav)
        is Screen.Session -> SessionScreen(s.exerciseId, nav)
        is Screen.Conversation -> ConversationScreen(s.entry, nav)
        is Screen.Settings -> SettingsScreen(nav)
    }
}

class Nav(private val stack: MutableList<Screen>) {
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replace(s: Screen) { stack.removeAt(stack.lastIndex); stack.add(s) }
    fun tab(t: Tab) { stack.clear(); stack.add(Screen.Main(t)) }
}
