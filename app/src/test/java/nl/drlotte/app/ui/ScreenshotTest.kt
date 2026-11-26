package nl.drlotte.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import nl.drlotte.app.Nav
import nl.drlotte.app.data.MoodEntry
import nl.drlotte.app.data.PracticeEntry
import nl.drlotte.app.data.Store
import nl.drlotte.app.session.Phase
import nl.drlotte.app.session.SessionController
import nl.drlotte.app.session.SessionUiState
import nl.drlotte.app.ui.screens.ConversationScreen
import nl.drlotte.app.ui.screens.MainScreen
import nl.drlotte.app.ui.screens.OnboardingScreen
import nl.drlotte.app.ui.screens.SessionScreen
import nl.drlotte.app.ui.screens.SettingsScreen
import nl.drlotte.app.ui.theme.DrLotteTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the main screens to PNG (build/screenshots) for a visual check. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = File("build/screenshots").apply { mkdirs() }

    @Before fun data() {
        Store.init(ApplicationProvider.getApplicationContext())
        val day = 24 * 3600_000L
        val now = System.currentTimeMillis()
        Store.update {
            it.copy(
                userName = "Frens", onboarded = true,
                moods = listOf(
                    MoodEntry(now - 4 * day, 4, "onrustig"), MoodEntry(now - 3 * day, 6, "moe"),
                    MoodEntry(now - 2 * day, 5, "gespannen", "Drukke werkdag"), MoodEntry(now - day, 7, "kalm", source = "lotte"),
                    MoodEntry(now - 3600_000, 8, "content"),
                ),
                practices = listOf(
                    PracticeEntry(now - 3 * day, "box", "Box-ademhaling", 96, true),
                    PracticeEntry(now - day, "anapana_mini_10", "Mini-Anapana (Basis)", 640, true),
                ),
            )
        }
    }

    private fun shot(name: String, content: @Composable (Nav) -> Unit) {
        val nav = Nav(mutableStateListOf<Screen>(Screen.Main(Tab.TODAY), Screen.Main(Tab.TODAY)))
        rule.setContent { DrLotteTheme { content(nav) } }
        rule.waitForIdle()
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun onboarding() = shot("01_onboarding") { OnboardingScreen() }
    @Test fun today() = shot("02_vandaag") { MainScreen(Tab.TODAY, it) }
    @Test fun practice() = shot("03_ademhaling") { MainScreen(Tab.PRACTICE, it) }
    @Test fun vipassana() = shot("04_vipassana") { MainScreen(Tab.VIPASSANA, it) }
    @Test fun sessionPreview() = shot("05_sessie_voorbereiding") { SessionScreen("anapana_mini_10", it) }

    @Test fun sessionPracticing() {
        SessionController._state.value = SessionUiState(
            exerciseId = "anapana_mini_10", title = "Mini-Anapana (Basis)", phase = Phase.PRACTICING,
            elapsedMs = 252_000, totalMs = 646_000,
        )
        shot("06_sessie_stilte") { SessionScreen("anapana_mini_10", it) }
        SessionController._state.value = SessionUiState()
    }

    @Test fun sessionDone() {
        SessionController._state.value = SessionUiState(
            exerciseId = "anapana_mini_10", title = "Mini-Anapana (Basis)", phase = Phase.COMPLETED, elapsedMs = 646_000,
        )
        shot("07_sessie_klaar") { SessionScreen("anapana_mini_10", it) }
        SessionController._state.value = SessionUiState()
    }

    @Test fun journal() = shot("08_dagboek") { MainScreen(Tab.JOURNAL, it) }
    @Test fun conversation() = shot("09_gesprek_start") { ConversationScreen(Entries.anapanaGuide("Frens"), it) }
    @Test fun settings() = shot("10_instellingen") { SettingsScreen(it) }
}
