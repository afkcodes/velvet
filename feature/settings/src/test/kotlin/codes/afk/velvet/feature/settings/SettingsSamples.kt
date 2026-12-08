package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.playback.StorageBufferState
import kotlinx.collections.immutable.persistentListOf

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
            appearance = Appearance(PaperChoice.Charcoal, AccentChoice.Azure),
            playback =
                default.playback.copy(
                    quality = PreferredQuality.Uhd,
                    audioLanguage = "en",
                    subtitleLanguage = "en",
                    matchFrameRate = true,
                    askBeforeResuming = false,
                    findIntroTimings = false,
                    stepDown = StepDownMode.Ask,
                ),
        )

    /** The defaults on Charcoal with Moss, as the screenshots drawn on that paper show them. */
    val charcoal = default.copy(appearance = Appearance(PaperChoice.Charcoal, AccentChoice.Moss))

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
 * [addonPages]: the app has the Add-ons and subtitle style pages (the phone), so Settings' Add-ons and Subtitle style
 * rows open them. [backupPage]: it has the Backup page (the phone), so About offers it. [appearancePage]: Appearance is
 * a page of its own (the phone), not a pane.
 */
internal class RecordingActions(
    addonPages: Boolean = false,
    backupPage: Boolean = false,
    appearancePage: Boolean = false,
) : SettingsActions {
    val calls = mutableListOf<String>()

    override val onOpenAddons: (() -> Unit)? = if (addonPages) ({ calls += "addons" }) else null

    override val onOpenBackup: (() -> Unit)? = if (backupPage) ({ calls += "backup" }) else null

    override val onOpenSubtitleStyle: (() -> Unit)? =
        if (addonPages) {
            { calls += "subtitle-style" }
        } else null

    override val onOpenAppearance: (() -> Unit)? = if (appearancePage) ({ calls += "appearance" }) else null

    override fun onPaper(paper: PaperChoice) {
        calls += "paper:$paper"
    }

    override fun onAccent(accent: AccentChoice) {
        calls += "accent:$accent"
    }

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
