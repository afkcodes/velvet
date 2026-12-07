package codes.afk.velvet.feature.settings

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.StorageBufferState
import codes.afk.velvet.feature.settings.cast.CastKeyUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Whether an add-on can be used right now. */
internal enum class AddonStatus {
    /** Its manifest is known and answered the last time we asked. */
    Ready,

    /** It declared that it must be configured before it works. */
    NeedsSetup,

    /** It did not answer when last asked, or every add-on failed the last refresh, so none can be vouched for. */
    NotAnswering,

    /** The user switched it off: it stays installed but is not asked. */
    Off,
}

/**
 * One installed add-on. [key] names it without its link (which is a secret and never leaves the data layer). [offers]
 * is what it can serve, in the protocol's words, for the line under its name. [isAiostreams] marks the user's
 * AIOStreams add-on, the one whose connection the screen reports.
 */
@Immutable
internal data class AddonRow(
    val key: String,
    val name: String,
    val offers: ImmutableList<ResourceKind>,
    val status: AddonStatus,
    val isAiostreams: Boolean,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
)

/** Something that did not work and that the screen should say. */
internal enum class SettingsProblem {
    /** A choice could not be saved on the device. */
    CouldNotSave,

    /** An add-on could not be removed or moved. */
    CouldNotChangeAddons,
}

@Immutable
internal data class SettingsUiState(
    val addons: ImmutableList<AddonRow> = persistentListOf(),
    /** True while the add-ons' manifests are being asked for again. */
    val isRefreshing: Boolean = false,
    val playback: PlaybackPreferences = PlaybackPreferences(),
    /** The paper and accent Velvet is drawn in. */
    val appearance: Appearance = Appearance(),
    /** How subtitles look: what the Subtitle style row says. */
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    /** What the storage buffer holds, and whether a film plays (Clear waits until it is closed). */
    val storage: StorageBufferState = StorageBufferState(),
    /** Whether there is a TMDB token (Cast and crew), and what became of the last one entered. */
    val castKey: CastKeyUi = CastKeyUi(),
    val version: String = "",
    val problem: SettingsProblem? = null,
)
