package codes.afk.velvet.feature.settings

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every state of Settings on TV (960 x 540 dp), and the remote. */
@OptIn(ExperimentalTestApi::class)
class SettingsTvTest : TvScreenshotTest() {
    private val actions = RecordingActions()
    private val selected = mutableListOf<TopDestination>()
    private val bar =
        persistentListOf(
            TopDestination.Home,
            TopDestination.Movies,
            TopDestination.Series,
            TopDestination.Library,
            TopDestination.Search,
            TopDestination.Settings,
        )

    private fun show(
        state: SettingsUiState,
        name: String? = null,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, paper, accent) { SettingsTvScreen(state, bar, actions, { selected += it }) }
        }
        compose.waitForIdle()
        if (name != null) capture(name)
    }

    private fun key(first: Key, second: Key? = null) {
        listOfNotNull(first, second).forEach {
            compose.onNodeWithTag("screen:settings").performKeyInput { pressKey(it) }
        }
        compose.waitForIdle()
    }

    @Test fun addOns() = show(SettingsSamples.default, "tv-settings-addons")

    @Test fun onPaper() = show(SettingsSamples.trouble, "tv-settings-paper-azure", Paper.Paper, Accent.Azure)

    @Test
    fun aRowInFocusOnCharcoal() {
        show(SettingsSamples.default, paper = Paper.Charcoal, accent = Accent.Amber)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        key(Key.DirectionDown)
        capture("tv-settings-charcoal-amber-row-focused")
    }

    @Test fun noAddons() = show(SettingsSamples.noAddons, "tv-settings-no-addons")

    @Test fun addOnsInTrouble() = show(SettingsSamples.trouble, "tv-settings-trouble")

    @Test
    fun playback() {
        show(SettingsSamples.chosen)
        key(Key.DirectionDown)
        capture("tv-settings-playback")
    }

    @Test
    fun subtitles() {
        show(SettingsSamples.subtitlesOff)
        key(Key.DirectionDown, Key.DirectionDown)
        capture("tv-settings-subtitles")
    }

    @Test
    fun appearanceAndAbout() {
        show(SettingsSamples.chosen)
        repeat(3) { key(Key.DirectionDown) }
        capture("tv-settings-appearance")
        key(Key.DirectionDown)
        capture("tv-settings-about")
    }

    @Test fun couldNotSave() = show(SettingsSamples.problem, "tv-settings-problem")

    @Test
    fun `focus starts on the first category, and moving down shows each category's rows`() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:category:Addons").assertIsFocused()
        compose.onNodeWithTag("settings:add").assertIsDisplayed()

        key(Key.DirectionDown)

        compose.onNodeWithTag("settings:category:Playback").assertIsFocused()
        compose.onNodeWithTag("settings:quality").assertIsDisplayed()
    }

    @Test
    fun `OK on a value opens its choice and OK on an option picks it`() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        compose.onNodeWithTag("settings:quality").assertIsFocused()

        key(Key.DirectionCenter)
        compose.onNodeWithTag("settings:dialog").assertIsDisplayed()
        compose.onNodeWithTag("option:Best available").assertIsFocused()
        // Moving between the options inside the dialog window is checked on the device: Robolectric gives that window
        // no focus search of its own.
        compose.onNodeWithTag("option:4K").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("quality:Uhd"), actions.calls)
    }

    @Test
    fun `OK on a switch flips it`() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        key(Key.DirectionDown, Key.DirectionDown)
        compose.onNodeWithTag("settings:frame-rate").assertIsFocused()

        key(Key.DirectionCenter)

        assertEquals(listOf("frameRate:false"), actions.calls)
    }

    @Test
    fun `the step down's row is reached with the remote, and OK on it opens its choice`() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(5) { key(Key.DirectionDown) }
        compose.onNodeWithTag("settings:step-down").assertIsFocused()

        key(Key.DirectionCenter)
        compose.onNodeWithTag("option:Switch automatically").assertIsFocused()
        compose.onNodeWithTag("option:Never").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("stepDown:Never"), actions.calls)
    }

    @Test
    fun `Left from a section's rows comes back to that section`() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(3) { key(Key.DirectionDown) }
        compose.onNodeWithTag("settings:ask-before-resuming").assertIsFocused()

        key(Key.DirectionLeft)

        compose.onNodeWithTag("settings:category:Playback").assertIsFocused()
        compose.onNodeWithTag("settings:quality").assertIsDisplayed()
    }

    @Test
    fun storageBuffer() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(6) { key(Key.DirectionDown) }
        compose.onNodeWithTag("settings:storage-buffer").assertIsFocused()
        capture("tv-settings-storage")
    }

    @Test
    fun storageBufferWhilePlaying() {
        show(SettingsSamples.playing)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(7) { key(Key.DirectionDown) }
        compose.onNodeWithTag("settings:clear-storage").assertIsFocused()
        capture("tv-settings-storage-playing")
    }

    @Test
    fun `OK on Buffer on storage offers its sizes, and OK on Clear empties it`() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(6) { key(Key.DirectionDown) }

        key(Key.DirectionCenter)
        compose.onNodeWithTag("option:2 GB").assertIsFocused()
        compose.onNodeWithTag("option:4 GB").performSemanticsAction(SemanticsActions.OnClick)
        key(Key.DirectionDown, Key.DirectionCenter)

        assertEquals(listOf("storage:Four", "clearStorage"), actions.calls)
    }

    @Test
    fun parallelDownloading() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(8) { key(Key.DirectionDown) }
        compose.onNodeWithTag("settings:parallel-downloading").assertIsFocused()
        capture("tv-settings-parallel")
    }

    @Test
    fun `OK on Parallel downloading offers Automatic and Off, Automatic chosen`() {
        show(SettingsSamples.default)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(8) { key(Key.DirectionDown) }

        key(Key.DirectionCenter)
        compose.onNodeWithTag("option:Automatic").assertIsFocused()
        compose.onNodeWithTag("option:Off").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("parallel:Off"), actions.calls)
    }

    @Test
    fun `Clear does nothing while a film plays`() {
        show(SettingsSamples.playing)
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        repeat(7) { key(Key.DirectionDown) }

        key(Key.DirectionCenter)

        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun `Up from the first category reaches the top bar and Down returns to it`() {
        show(SettingsSamples.default)

        key(Key.DirectionUp)
        compose.onNodeWithTag("nav:Settings").assertIsFocused()

        key(Key.DirectionDown)
        compose.onNodeWithTag("settings:category:Addons").assertIsFocused()
    }
}
