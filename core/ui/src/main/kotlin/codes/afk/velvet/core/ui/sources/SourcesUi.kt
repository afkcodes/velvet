package codes.afk.velvet.core.ui.sources

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.ui.FileSize
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// A list of sources (a title's page, the player), as the screens draw it. Nothing here can carry a link or anything of
// an add-on's address: the releases themselves stay in the ViewModel that made this.

/** A filter of the sources: every release, or those of one resolution. */
public sealed interface SourceFilter {
    public data object All : SourceFilter

    public data class Only(val resolution: Resolution) : SourceFilter
}

/**
 * The releases of one video. [subject] names it: "Dune: Part Two", "S2 · E3 · Who Is Alive?", "Special 1". [videoId] is
 * the record of which video an open sheet is for, where that can be another than the page's own.
 */
@Immutable public data class SourcesUi(val subject: String, val content: SourcesContent, val videoId: String? = null)

/** What the list of sources shows. */
@Immutable
public sealed interface SourcesContent {
    /** Nothing has arrived yet (or there is nothing to play to ask about). */
    public data object Searching : SourcesContent

    /**
     * Releases to choose from, [found] in all. [filters] are All and each resolution present, with their counts; [rows]
     * are those of the chosen filter, best first. [notices] ("No answer from Torrentio") say which add-ons failed
     * without hiding the others; [isSearching] is true while others are still being asked.
     */
    public data class Found(
        val found: Int,
        val filters: ImmutableList<SourceFilterUi>,
        val rows: ImmutableList<SourceRowUi>,
        val notices: ImmutableList<String>,
        val isSearching: Boolean,
    ) : SourcesContent

    /** Every add-on answered and none has a release the player can open; [notices] say who did not answer. */
    public data class NoneFound(val notices: ImmutableList<String>) : SourcesContent

    /** Every add-on that was asked failed to answer. */
    public data class Failed(val notices: ImmutableList<String>) : SourcesContent
}

/** A filter of the sources: "4K" and how many there are. */
@Immutable
public data class SourceFilterUi(val filter: SourceFilter, val label: String, val count: Int, val selected: Boolean)

/** One release, in a [card] of its own when it is the one the list is about. */
@Immutable
public data class SourceRowUi(
    val key: String,
    /** What it offers: "4K", "Dolby Vision", "Atmos". */
    val badges: ImmutableList<String>,
    val size: FileSize?,
    /** The release's file name, without its extension. */
    val name: String?,
    val status: SourceStatus,
    /** The service a ready release plays through ("RealDebrid"), else the add-on that offered it ("Torrentio"). */
    val via: String,
    val card: SourceCard? = null,
    /** Set when the connection can't carry it: what it needs and what the connection gives. */
    val stall: SourceStall? = null,
    /** Set when it opened a clip in place of the video: said in place of its [status], the rest of it dimmed. */
    val clip: SourceClip? = null,
    /**
     * Said only of the release Play picks, for the title page's line: what it is in words ("2160p", "Dolby Vision",
     * "Atmos") and how it was made ("REMUX"), where its name says.
     */
    val pickLine: ImmutableList<String> = persistentListOf(),
    val made: String? = null,
) {
    val isPick: Boolean
        get() = card == SourceCard.PlayPicks

    val isPlaying: Boolean
        get() = card == SourceCard.PlayingNow
}

/** Why a release stands in a card of its own. */
public enum class SourceCard {
    /**
     * "Play picks this": what Play starts by itself, the first of them all, or, for a Resume, the release the video
     * last played on when it still can.
     */
    PlayPicks,

    /** "Playing now", ticked: the release the player is playing. */
    PlayingNow,
}

/**
 * A release that may stall on this connection: it needs about [needsMbps] megabits a second, which gives [givesMbps].
 */
@Immutable public data class SourceStall(val needsMbps: Int, val givesMbps: Int)

/**
 * A release that opened a clip in place of the real film, or of the real [episode]; [length] is how long the clip plays
 * ("0:30").
 */
@Immutable public data class SourceClip(val episode: Boolean, val length: String)

/** Whether a release can start at once. */
public enum class SourceStatus {
    /** "Ready": a service already has the file. */
    Ready,

    /** "Downloads first": a service must fetch the file first. */
    NotCached,

    /** Nothing says. */
    Unknown,
}
