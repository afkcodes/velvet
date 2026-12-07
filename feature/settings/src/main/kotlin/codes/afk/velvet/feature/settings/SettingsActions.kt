package codes.afk.velvet.feature.settings

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.feature.settings.cast.CastKeyActions

/** The playback choices that are a switch. */
internal enum class PlaybackSwitch {
    MatchFrameRate,
    AskBeforeResuming,
    FindIntroTimings,
}

/**
 * What the viewer can do with the storage buffer (Settings › Playback): choose its size, empty it, and choose whether
 * it downloads over several connections at once.
 */
internal interface StorageActions {
    fun onStorageBuffer(size: StorageBufferSize)

    /** Empties the storage buffer (the screen offers it only while no film plays). */
    fun onClearStorage()

    fun onParallelDownloading(choice: ParallelDownloading)
}

/**
 * What the viewer chooses in Settings › Appearance (ADR 0020): the paper Velvet is drawn on and the accent that marks
 * focus, what is chosen and progress. Either restyles the whole app at once.
 */
@Stable
internal interface AppearanceActions {
    fun onPaper(paper: PaperChoice)

    fun onAccent(accent: AccentChoice)
}

/**
 * What the viewer does with the installed add-ons, each named by its key (a hash, never its link): add one (through
 * Setup), move one a place up (asked sooner) or down, or remove one. The TV does it in Settings' Add-ons pane, the
 * phone on its Add-ons page.
 */
@Stable
internal interface AddonListActions {
    fun onAddAddon()

    fun onRemoveAddon(key: String)

    fun onMoveAddon(key: String, up: Boolean)
}

/**
 * Everything the user can do in Settings, as the screens call it. The route implements it with the ViewModel and the
 * app's navigation; a test implements it by recording.
 */
@Stable
internal interface SettingsActions : StorageActions, CastKeyActions, AppearanceActions, AddonListActions {
    fun onQuality(quality: PreferredQuality)

    /** [tag] is a BCP 47 language such as `en`; null follows the device's language. */
    fun onAudioLanguage(tag: String?)

    fun onSubtitleLanguage(tag: String?)

    fun onSubtitles(mode: SubtitleMode)

    fun onPlaybackSwitch(switch: PlaybackSwitch, on: Boolean)

    /** What the player does when the connection can't keep up with the release playing. */
    fun onStepDown(mode: StepDownMode)

    /** The screen has told the viewer about a problem. */
    fun onProblemShown()

    /** Opens the Add-ons page, or null where the add-ons are a pane of Settings (the TV). */
    val onOpenAddons: (() -> Unit)?

    /** Opens the Backup page, or null where there is none. */
    val onOpenBackup: (() -> Unit)?

    /** Opens the subtitle style page, or null while there is no such page. */
    val onOpenSubtitleStyle: (() -> Unit)?

    /** Opens the Appearance page, or null where Appearance is a pane of Settings (the TV). */
    val onOpenAppearance: (() -> Unit)?
}
