package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.ui.FileSize
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// The state of each moment of the player, as plain values the screens draw. None of them can carry a link.

/** What a release is, in words: its quality [badges] ("4K", "Dolby Vision", "Atmos") and where it [source] is from. */
@Immutable internal data class ReleaseUi(val badges: ImmutableList<String>, val source: String?)

/**
 * Starting: what is coming and from where, until the first frame. [what] is the episode ("S2, E3 · Who Is Alive?"),
 * null for a film, whose name the logo (or the title) says. The buffer's fill is [PlaybackUi.Starting.percent].
 */
@Immutable
internal data class StartingUi(
    val what: String?,
    val logo: String?,
    val backdrop: String?,
    val release: ReleaseUi?,
)

/**
 * The film waits paused on its frame while the saved place is offered. [kicker] is the series and episode ("Severance ·
 * S2, E3"), null for a film; [heading] the episode's name or the film's; [stopped] "You stopped 18 minutes in."; and
 * [position] the time on "Resume from 18:12".
 */
@Immutable
internal data class ResumePrompt(val kicker: String?, val heading: String, val stopped: String, val position: String)

/** The top row's two lines: what plays ("Who Is Alive?") and, for an episode, its series and number. */
@Immutable internal data class Headline(val title: String, val subtitle: String?)

/**
 * "About this release":the release playing, as the viewer would describe it. Its [fileName] and [size], the [service]
 * it plays from ("RealDebrid") and the [addon] that offered it. Never its link.
 */
@Immutable
internal data class ReleaseAboutUi(
    val badges: ImmutableList<String>,
    val fileName: String?,
    val size: FileSize?,
    val service: String?,
    val addon: String?,
)

/** The release chosen to follow a failed one: what it is and how big, so the viewer sees what they would get. */
@Immutable internal data class AlternativeUi(val release: ReleaseUi, val fileName: String?, val size: FileSize?)

/**
 * A release failed. [message] is one plain sentence ("RealDebrid says the link has expired. The next best release is
 * ready."); [next] is that release once it is found, [searching] while it is being looked for; [resumeAt] is where
 * playback picks up ("18:12").
 */
@Immutable
internal data class FailureUi(
    val kind: FailureKind,
    val message: String,
    val next: AlternativeUi?,
    val searching: Boolean,
    val resumeAt: String,
)

/**
 * The film plays on without sound, because none of the release's audio can play on this device. Under the heading "No
 * sound", [message] says why in one sentence ("This release's audio (DTS:X) can't play here."). "Choose another" opens
 * the title's sources ([LeaveActions.onChooseAnother]); "Keep watching" puts the notice away for this video
 * ([MomentActions.onKeepWatchingSilent]).
 */
@Immutable internal data class SoundNoticeUi(val message: String)

/**
 * The next episode, offered over the credits. It plays by itself when [secondsLeft] runs out (it counts from
 * [COUNTDOWN_SECONDS]); "Watch credits" cancels. [sameRelease] says it plays in the release this one did.
 */
@Immutable
internal data class UpNextUi(
    val code: String,
    val title: String,
    val thumbnail: String?,
    val runtime: String?,
    val sameRelease: Boolean,
    val secondsLeft: Int,
)

/** "Still watching?": the episode that would have played, after [episodesInARow] of them played with no touch. */
@Immutable internal data class StillWatchingUi(val series: String, val nextTitle: String, val episodesInARow: Int)

/** How an episode in the player's list stands. [fraction] is how far along it is, 0 to 1. */
internal enum class EpisodeState {
    Unwatched,
    InProgress,
    Watched,
    Playing,
}

@Immutable
internal data class EpisodeRowUi(
    val videoId: String,
    val number: Int?,
    val title: String,
    val thumbnail: String?,
    val state: EpisodeState,
    val fraction: Float,
    /** "49 min", or "Playing · 31 min left" for the one on. */
    val meta: String?,
)

/** The season's episodes; [season] is the one listed, out of [seasons]. */
@Immutable
internal data class EpisodesUi(
    val seasons: ImmutableList<Int>,
    val season: Int,
    val rows: ImmutableList<EpisodeRowUi>,
) {
    companion object {
        val None = EpisodesUi(persistentListOf(), season = 0, rows = persistentListOf())
    }
}

/**
 * The lock. While [locked] a tap shows only the [hintVisible] hint, and holding the lock for [UNLOCK_HOLD_MILLIS] (its
 * ring fills while [unlocking]) unlocks.
 */
@Immutable
internal data class LockUi(
    val locked: Boolean = false,
    val hintVisible: Boolean = false,
    val unlocking: Boolean = false,
)

/** What a vertical swipe changes. */
internal enum class LevelKind {
    Brightness,
    Volume,
}

/** What the last gesture is doing, for its indicator: the jump that taps add up to, or the level being changed. */
@Immutable
internal sealed interface GestureUi {
    /** [seconds] of jump so far on [side]: 10, then 20, 30 with each tap. */
    data class Seek(val side: ScreenSide, val seconds: Int) : GestureUi

    data class Level(val kind: LevelKind, val percent: Int) : GestureUi
}

/**
 * The player stepped down because the connection could not keep up, or offers to: to [quality] ("1080p", "4K"), a
 * lighter release of the same height when [sameHeight]. [offered] is the pill "Switch to 1080p to keep playing", which
 * switches ([MomentActions.onStepDown]); otherwise it is the notice "Switched to 1080p to keep playing".
 */
@Immutable internal data class StepDownUi(val quality: String, val sameHeight: Boolean, val offered: Boolean)

/**
 * A release opened a placeholder clip and the next one plays: "That source wasn't the real film. Playing the next one."
 * ("episode" for an [episode]).
 */
@Immutable internal data class PlaceholderNoteUi(val episode: Boolean)

/** "Skip intro" or "Skip recap", while the film is in that chapter: seeks to [targetMs], where it ends. */
@Immutable internal data class SkipUi(val kind: SkipKind, val targetMs: Long)
