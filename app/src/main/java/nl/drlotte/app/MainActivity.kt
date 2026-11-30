package nl.drlotte.app

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.drlotte.app.data.Store
import nl.drlotte.app.session.SessionController
import nl.drlotte.app.ui.Entries
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.Tab
import nl.drlotte.app.ui.screens.BreathingScreen
import nl.drlotte.app.ui.screens.ConversationScreen
import nl.drlotte.app.ui.screens.MainScreen
import nl.drlotte.app.ui.screens.OnboardingScreen
import nl.drlotte.app.ui.screens.SessionScreen
import nl.drlotte.app.ui.screens.SettingsScreen
import nl.drlotte.app.ui.theme.DrLotteTheme
import nl.drlotte.app.update.Updater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        setContent { DrLotteTheme { App() } }
        // A newer release on GitHub? Checked quietly in the background, once per app start.
        Updater.checkOnStart(this)
    }

    override fun onResume() {
        super.onResume()
        // Back from Android's "install unknown apps" screen: continue the update if allowed.
        Updater.onResume(this)
    }

    companion object {
        /** Auto-talk only once per app start, not after every rotation or return to the home screen. */
        var autoTalkDone = false
    }
}

@Composable
private fun App() {
    val ctx = LocalContext.current
    val data by Store.data.collectAsStateWithLifecycle()
    val session by SessionController.state.collectAsStateWithLifecycle()
    val stack = remember { mutableStateListOf<Screen>(Screen.Main(Tab.TODAY)) }
    val nav = remember { Nav(stack) }

    // A running session always comes back to the front (e.g. reopened from the notification).
    LaunchedEffect(session.active) {
        val top = stack.lastOrNull()
        if (session.active && !(top is Screen.Session && top.exerciseId == session.exerciseId)) {
            nav.push(Screen.Session(session.exerciseId!!, autoStart = session.handsFree))
        }
    }

    // Eyes-closed start: open straight into a spoken conversation with Dr. Lotte.
    LaunchedEffect(data.onboarded) {
        val micOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (data.onboarded && data.autoTalk && micOk && !MainActivity.autoTalkDone && !session.active) {
            MainActivity.autoTalkDone = true
            nav.push(Screen.Conversation(Entries.home))
        }
    }

    if (!data.onboarded) { OnboardingScreen(); return }

    BackHandler(enabled = stack.size > 1) { nav.pop() }
    when (val s = stack.last()) {
        is Screen.Main -> MainScreen(s.tab, nav)
        is Screen.Session -> SessionScreen(s.exerciseId, s.autoStart, nav)
        is Screen.Breathing -> BreathingScreen(s.patternId, nav)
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
