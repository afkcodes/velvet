package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStorageBuffer
import codes.afk.velvet.core.testing.FakeTmdbKeyRepository
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.accent
import codes.afk.velvet.feature.settings.appearance.ui.phone.AppearancePhoneScreen
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Settings › Appearance on TV (the mock's `tv-appearance`), and the remote in it. */
@OptIn(ExperimentalTestApi::class)
class AppearanceTvTest : TvScreenshotTest() {
    private val actions = RecordingActions()
    private var backs = 0

    private fun show(state: SettingsUiState, paper: Paper = Paper.Ink, accent: Accent = Accent.Scarlet) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, paper, accent) {
                // What Back reaches once nothing on the screen takes it: the app's navigation, which leaves Settings.
                Box(
                    Modifier.onKeyEvent {
                        if (it.key == Key.Back && it.type == KeyEventType.KeyUp) backs++
                        it.key == Key.Back
                    }
                ) {
                    SettingsTvScreen(state, Bar, actions, {})
                }
            }
        }
        compose.waitForIdle()
        // Down the sections to Appearance.
        repeat(APPEARANCE) { key(Key.DirectionDown) }
    }

    private fun key(key: Key) {
        compose.onNodeWithTag("screen:settings").performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun charcoalInFocus() {
        show(SettingsSamples.default)
        key(Key.DirectionRight)
        key(Key.DirectionRight)
        compose.onNodeWithTag("paper:Charcoal").assertIsFocused()
        capture("tv-settings-appearance-charcoal-focused")
    }

    @Test
    fun onPaperWithTeal() {
        show(SettingsSamples.default.copy(appearance = Appearance(PaperChoice.Paper, AccentChoice.Teal)), Paper.Paper)
        key(Key.DirectionRight)
        key(Key.DirectionDown)
        capture("tv-settings-appearance-paper-teal")
    }

    @Test
    fun onCharcoalWithAmber() {
        show(SettingsSamples.chosen.copy(appearance = Appearance(PaperChoice.Charcoal, AccentChoice.Amber)))
        capture("tv-settings-appearance-charcoal-amber")
    }

    @Test
    fun `the pane shows the papers and the accents, the chosen ones chosen`() {
        show(SettingsSamples.chosen)

        compose.onNodeWithTag("settings:appearance").assertIsDisplayed()
        compose.onNodeWithTag("paper:Charcoal").assertIsSelected()
        compose.onNodeWithTag("paper:Ink").assertIsNotSelected()
        compose.onNodeWithTag("accent:Azure").assertIsSelected()
        compose.onNodeWithTag("accent:Scarlet").assertIsNotSelected()
    }

    @Test
    fun `Right from Appearance lands on the chosen paper`() {
        show(SettingsSamples.chosen)
        compose.onNodeWithTag("settings:category:Appearance").assertIsFocused()

        key(Key.DirectionRight)

        compose.onNodeWithTag("paper:Charcoal").assertIsFocused()
    }

    @Test
    fun `OK on a paper chooses it`() {
        show(SettingsSamples.default)
        key(Key.DirectionRight)
        key(Key.DirectionRight)

        key(Key.DirectionCenter)

        assertEquals(listOf("paper:Charcoal"), actions.calls)
    }

    @Test
    fun `the D-pad moves through the accents as a grid, and OK chooses one`() {
        show(SettingsSamples.default)
        key(Key.DirectionRight)

        key(Key.DirectionDown)
        compose.onNodeWithTag("accent:Scarlet").assertIsFocused()
        key(Key.DirectionRight)
        compose.onNodeWithTag("accent:Rose").assertIsFocused()
        key(Key.DirectionDown)
        compose.onNodeWithTag("accent:Azure").assertIsFocused()
        key(Key.DirectionLeft)
        compose.onNodeWithTag("accent:Teal").assertIsFocused()
        key(Key.DirectionCenter)

        assertEquals(listOf("accent:Teal"), actions.calls)
    }

    @Test
    fun `Left from the papers comes back to Appearance`() {
        show(SettingsSamples.default)
        key(Key.DirectionRight)

        key(Key.DirectionLeft)

        compose.onNodeWithTag("settings:category:Appearance").assertIsFocused()
        compose.onNodeWithTag("settings:appearance").assertIsDisplayed()
    }

    @Test
    fun `Back from the pane goes on to the app, focus where it was`() {
        show(SettingsSamples.default)
        key(Key.DirectionRight)

        key(Key.Back)

        assertEquals(1, backs)
        compose.onNodeWithTag("paper:Ink").assertIsFocused()
    }

    private companion object {
        /** Appearance is the fourth section: three presses down from the first. */
        const val APPEARANCE = 3
        val Bar = persistentListOf(TopDestination.Home, TopDestination.Library, TopDestination.Settings)
    }
}

/** Settings › Appearance on the phone (the mock's `phone-appearance`), on each paper, and touch. */
class AppearancePhoneTest : PocoScreenshotTest() {
    private val calls = mutableListOf<String>()
    private val actions =
        object : AppearanceActions {
            override fun onPaper(paper: PaperChoice) {
                calls += "paper:$paper"
            }

            override fun onAccent(accent: AccentChoice) {
                calls += "accent:$accent"
            }
        }

    private fun show(appearance: Appearance, name: String? = null, paper: Paper = Paper.Ink) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, appearance.accent.accent) {
                AppearancePhoneScreen(appearance, actions, { calls += "back" })
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun inkScarlet() = show(Appearance(), "phone-appearance-ink-scarlet")

    @Test
    fun paperAzure() =
        show(Appearance(PaperChoice.Paper, AccentChoice.Azure), "phone-appearance-paper-azure", Paper.Paper)

    @Test
    fun charcoalAmber() =
        show(Appearance(PaperChoice.Charcoal, AccentChoice.Amber), "phone-appearance-charcoal-amber", Paper.Charcoal)

    @Test
    fun `the chosen paper and accent are chosen, and the note is the chosen paper's`() {
        show(Appearance(PaperChoice.Charcoal, AccentChoice.Moss), paper = Paper.Charcoal)

        compose.onNodeWithTag("paper:Charcoal").assertIsSelected()
        compose.onNodeWithTag("paper:Ink").assertIsNotSelected()
        compose.onNodeWithTag("accent:Moss").assertIsSelected()
        compose
            .onNodeWithText("Soft black, for a lit room. Art and the player stay dark on every paper.")
            .assertIsDisplayed()
    }

    @Test
    fun `a tap on a paper or an accent chooses it`() {
        show(Appearance())

        compose.onNodeWithTag("paper:Paper").performClick()
        compose.onNodeWithTag("accent:Teal").performClick()

        assertEquals(listOf("paper:Paper", "accent:Teal"), calls)
    }

    @Test
    fun `Back leaves the page`() {
        show(Appearance())

        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), calls)
    }
}

/** The phone's Appearance page with Settings' own ViewModel: a choice is the ViewModel's, saved and shown at once. */
class AppearanceRouteTest : PocoScreenshotTest() {
    private val preferences = FakePreferencesRepository(AppPreferences())
    private val viewModel =
        SettingsViewModel(
            FakeAddonRepository(emptyList()),
            preferences,
            FakeStorageBuffer(heldBytes = 0),
            FakeTmdbKeyRepository(),
            "0.1.0",
        )

    @Test
    fun `choosing a paper and an accent goes through the ViewModel to the preferences`() {
        showOnPoco { AppearanceHost(AppearanceNavigation(onBack = {}), viewModel = viewModel) }

        compose.onNodeWithTag("paper:Paper").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("accent:Iris").performClick()
        compose.waitForIdle()

        val saved = runBlocking { preferences.preferences.first().appearance }
        assertEquals(Appearance(PaperChoice.Paper, AccentChoice.Iris), saved)
        compose.onNodeWithTag("paper:Paper").assertIsSelected()
        compose.onNodeWithTag("accent:Iris").assertIsSelected()
    }
}
