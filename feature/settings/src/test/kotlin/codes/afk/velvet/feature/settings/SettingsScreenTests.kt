package codes.afk.velvet.feature.settings

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.playback.StorageBufferState
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.ui.TopDestination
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

    val default =
        SettingsUiState(
            addons = persistentListOf(cinemeta, aiostreams, samples),
            storage = StorageBufferState(usedBytes = 1_240_000_000),
            version = "0.1.0",
        )

    /** A film plays (in picture-in-picture): the storage buffer can't be cleared. */
    val playing = default.copy(storage = StorageBufferState(usedBytes = 1_240_000_000, inUse = true))

    val chosen =
        default.copy(
            playback =
                default.playback.copy(
                    quality = PreferredQuality.Uhd,
                    audioLanguage = "en",
                    subtitleLanguage = "en",
                    matchFrameRate = true,
                    askBeforeResuming = false,
                    findIntroTimings = false,
                    stepDown = StepDownMode.Ask,
                )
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

/**
 * [addonPages]: the app has add-on pages (the phone), so an add-on's row opens one. [backupPage]: it has the Backup
 * page (the phone), so About offers it.
 */
internal class RecordingActions(addonPages: Boolean = false, backupPage: Boolean = false) : SettingsActions {
    val calls = mutableListOf<String>()

    override val onOpenAddon: ((String) -> Unit)? = if (addonPages) { key: String -> calls += "addon:$key" } else null

    override val onOpenBackup: (() -> Unit)? = if (backupPage) ({ calls += "backup" }) else null

    override val onOpenSubtitleStyle: (() -> Unit)? =
        if (addonPages) {
            { calls += "subtitle-style" }
        } else null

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

    override fun onPlaybackSwitch(switch: PlaybackSwitch, on: Boolean) {
        calls +=
            when (switch) {
                PlaybackSwitch.MatchFrameRate -> "frameRate:$on"
                PlaybackSwitch.AskBeforeResuming -> "askBeforeResuming:$on"
                PlaybackSwitch.FindIntroTimings -> "introTimings:$on"
            }
    }

    override fun onStepDown(mode: StepDownMode) {
        calls += "stepDown:$mode"
    }

    override fun onStorageBuffer(size: StorageBufferSize) {
        calls += "storage:$size"
    }

    override fun onClearStorage() {
        calls += "clearStorage"
    }

    override fun onParallelDownloading(choice: ParallelDownloading) {
        calls += "parallel:$choice"
    }

    override fun onSaveCastKey(entered: String) {
        calls += "castKey:$entered"
    }

    override fun onForgetCastKey() {
        calls += "forgetCastKey"
    }

    override fun onCastKeyProblemShown() {
        calls += "castKeyProblemShown"
    }

    override fun onProblemShown() {
        calls += "problemShown"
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
    fun `Appearance has no rows since the focus style was retired, and Right keeps focus on its category`() {
        show(SettingsSamples.default)
        repeat(3) { key(Key.DirectionDown) }
        compose.onNodeWithTag("settings:category:Appearance").assertIsFocused()
        compose.onNodeWithTag("settings:pane").onChildren().assertCountEquals(0)

        key(Key.DirectionRight, Key.DirectionCenter)

        compose.onNodeWithTag("settings:category:Appearance").assertIsFocused()
        assertEquals(emptyList<String>(), actions.calls)
        assertEquals(emptyList<TopDestination>(), selected)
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
