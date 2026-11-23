package codes.afk.velvet.feature.settings

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.TvFocusStyle
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Made-up add-ons and choices in every state the screens draw. */
internal object SettingsSamples {
    private val cinemeta =
        AddonRow(
            "k1",
            "Cinemeta",
            persistentListOf(ResourceKind.Catalog, ResourceKind.Meta),
            AddonStatus.Ready,
            isAiostreams = false,
            canMoveUp = false,
            canMoveDown = true,
        )
    private val aiostreams =
        AddonRow(
            "k2",
            "AIOStreams",
            persistentListOf(ResourceKind.Stream),
            AddonStatus.Ready,
            isAiostreams = true,
            canMoveUp = true,
            canMoveDown = true,
        )
    private val samples =
        AddonRow(
            "k3",
            "Velvet samples",
            persistentListOf(ResourceKind.Catalog, ResourceKind.Meta, ResourceKind.Stream),
            AddonStatus.Ready,
            isAiostreams = false,
            canMoveUp = true,
            canMoveDown = false,
        )

    val default = SettingsUiState(addons = persistentListOf(cinemeta, aiostreams, samples), version = "0.1.0")

    val chosen =
        default.copy(
            playback =
                default.playback.copy(
                    quality = PreferredQuality.Uhd,
                    audioLanguage = "en",
                    subtitleLanguage = "en",
                    matchFrameRate = true,
                    resume = false,
                ),
            focusStyle = TvFocusStyle.Loupe,
        )

    val subtitlesOff = default.copy(playback = default.playback.copy(subtitles = SubtitleMode.Off))

    val noAddons = default.copy(addons = persistentListOf())

    val trouble =
        default.copy(
            addons =
                persistentListOf(
                    cinemeta.copy(status = AddonStatus.NotAnswering),
                    aiostreams.copy(status = AddonStatus.NotAnswering),
                    samples.copy(status = AddonStatus.NeedsSetup),
                )
        )

    val problem = default.copy(problem = SettingsProblem.CouldNotSave)
}

/** [addonPages]: the app has add-on pages (the phone), so an add-on's row opens one. */
internal class RecordingActions(addonPages: Boolean = false) : SettingsActions {
    val calls = mutableListOf<String>()

    override val onOpenAddon: ((String) -> Unit)? = if (addonPages) { key: String -> calls += "addon:$key" } else null

    override fun onAddAddon() {
        calls += "add"
    }

    override fun onRemoveAddon(key: String) {
        calls += "remove:$key"
    }

    override fun onMoveAddon(key: String, up: Boolean) {
        calls += "move:$key:${if (up) "up" else "down"}"
    }

    override fun onQuality(quality: PreferredQuality) {
        calls += "quality:$quality"
    }

    override fun onAudioLanguage(tag: String?) {
        calls += "audio:$tag"
    }

    override fun onSubtitleLanguage(tag: String?) {
        calls += "subtitleLanguage:$tag"
    }

    override fun onSubtitles(mode: SubtitleMode) {
        calls += "subtitles:$mode"
    }

    override fun onMatchFrameRate(on: Boolean) {
        calls += "frameRate:$on"
    }

    override fun onResume(on: Boolean) {
        calls += "resume:$on"
    }

    override fun onFocusStyle(style: TvFocusStyle) {
        calls += "focus:$style"
    }

    override fun onProblemShown() {
        calls += "problemShown"
    }
}

/**
 * Every state of Settings on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), and touch. It opens over Home with no tab bar.
 */
class SettingsPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions(addonPages = true)

    private fun show(state: SettingsUiState, name: String? = null) {
        showOnPoco { SettingsPhoneScreen(state, actions, { actions.calls += "back" }) }
        if (name != null) captureWindow(name)
    }

    @Test fun defaults() = show(SettingsSamples.default, "phone-settings-default")

    @Test fun chosen() = show(SettingsSamples.chosen, "phone-settings-chosen")

    @Test fun subtitlesOff() = show(SettingsSamples.subtitlesOff, "phone-settings-subtitles-off")

    @Test fun noAddons() = show(SettingsSamples.noAddons, "phone-settings-no-addons")

    @Test fun addOnsInTrouble() = show(SettingsSamples.trouble, "phone-settings-trouble")

    @Test fun couldNotSave() = show(SettingsSamples.problem, "phone-settings-problem")

    @Test
    fun scrolledToTheFoot() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:licences").performScrollTo()
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-settings-scrolled")
    }

    @Test
    fun qualityChoice() {
        show(SettingsSamples.chosen)
        compose.onNodeWithTag("settings:quality").performClick()
        compose.waitForIdle()
        captureWindow("phone-settings-quality-choice")
    }

    @Test
    fun `a value row opens its choice, and picking one calls the action and closes it`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:quality").performClick()
        compose.onNodeWithTag("option:1080p").performClick()

        assertEquals(listOf("quality:FullHd"), actions.calls)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `a language and the subtitle choices are picked the same way`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:audio-language").performClick()
        compose.onNodeWithTag("option:French").performClick()
        compose.onNodeWithTag("settings:subtitles").performScrollTo().performClick()
        compose.onNodeWithTag("option:Off").performClick()

        assertEquals(listOf("audio:fr", "subtitles:Off"), actions.calls)
    }

    @Test
    fun `a switch flips with a tap`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:frame-rate").performClick()
        compose.onNodeWithTag("settings:resume").performClick()

        assertEquals(listOf("frameRate:false", "resume:false"), actions.calls)
    }

    @Test
    fun `an add-on's row opens its page`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k2").performClick()

        assertEquals(listOf("addon:k2"), actions.calls)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `an add-on can be moved or removed by holding it, and a new one is added`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k2").performTouchInput { longClick() }
        compose.onNodeWithTag("option:Move up").performClick()
        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }
        compose.onNodeWithTag("option:Remove").performClick()
        compose.onNodeWithTag("settings:add").performClick()

        assertEquals(listOf("move:k2:up", "remove:k1", "add"), actions.calls)
    }

    @Test
    fun `the ends of the list cannot move further`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }

        compose.onNodeWithTag("option:Move up").assertDoesNotExist()
        compose.onNodeWithTag("option:Move down").assertIsDisplayed()
    }

    @Test
    fun `the licences open as a list`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:licences").performScrollTo().performClick()

        compose.onNodeWithTag("option:Coil").assertIsDisplayed()
    }

    @Test
    fun `Back leaves Settings`() {
        show(SettingsSamples.default)

        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), actions.calls)
    }

    @Test
    fun `a problem is told once and then cleared`() {
        show(SettingsSamples.problem)
        compose.mainClock.advanceTimeBy(4_500)
        compose.waitForIdle()

        assertEquals(listOf("problemShown"), actions.calls)
    }

    private companion object {
        const val STRIP_SETTLED_MILLIS = 500L
    }
}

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

    private fun show(state: SettingsUiState, name: String? = null) {
        compose.setContent { SettingsTvScreen(state, bar, actions, { selected += it }) }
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
    fun `the focus style is chosen on TV`() {
        show(SettingsSamples.default)
        repeat(3) { key(Key.DirectionDown) }
        key(Key.DirectionRight, Key.DirectionCenter)

        compose.onNodeWithTag("option:Loupe").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("focus:Loupe"), actions.calls)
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
