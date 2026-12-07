package codes.afk.velvet.core.model

private const val ONE_GIGABYTE = 1
private const val TWO_GIGABYTES = 2
private const val FOUR_GIGABYTES = 4

/** The picture quality the stream list puts first when a title has several releases. */
public enum class PreferredQuality {
    /** No preference: the best release by the usual ranking. */
    Best,
    Uhd,
    FullHd,
    Hd,
}

/** When subtitles are switched on by themselves. */
public enum class SubtitleMode {
    /** Only when the audio isn't in the viewer's language (forced subtitles for the audio always show). */
    WhenNeeded,
    Off,
}

/**
 * What the player does when the connection can't keep up with the release playing (a stall is coming): it steps down to
 * a lighter release of the same video at the same second.
 */
public enum class StepDownMode {
    /** It switches by itself and says so; below 720p it asks first. */
    Automatic,

    /** It offers the lighter release, and switches when the viewer takes it. */
    Ask,

    /** It never steps down. */
    Never,
}

/**
 * How much of the films played lately the device keeps on its storage (Settings › Playback › Buffer on storage), so a
 * slow connection, a short drop or a rewind doesn't stall playback.
 */
public enum class StorageBufferSize(public val gigabytes: Int) {
    One(ONE_GIGABYTE),
    Two(TWO_GIGABYTES),
    Four(FOUR_GIGABYTES);

    public val bytes: Long
        get() = gigabytes * BYTES_PER_GIGABYTE

    private companion object {
        const val BYTES_PER_GIGABYTE = 1_000_000_000L
    }
}

/**
 * Whether the storage buffer's read-ahead may fetch the film over several connections at once (Settings › Playback ›
 * Parallel downloading), which is faster where a server caps each connection.
 */
public enum class ParallelDownloading {
    /** Up to four connections, where Velvet has measured that more are faster with that server. */
    Automatic,

    /** One connection always. */
    Off,
}

/**
 * The ground every screen is drawn on (docs/adr/0020): Hanji's two dark papers, Ink by default. The light one, Paper,
 * was removed on 2026-12-08; a choice of it stored before then reads as Ink.
 */
public enum class PaperChoice {
    /** Black. */
    Ink,

    /** A near-black grey. */
    Charcoal,
}

/**
 * The one colour that marks focus on TV, what is chosen and progress (docs/adr/0020): Hanji's twelve accents, Scarlet
 * by default. Listed in the order the picker shows them.
 */
public enum class AccentChoice {
    Scarlet,
    Rose,
    Ember,
    Amber,
    Lime,
    Moss,
    Teal,
    Azure,
    Cobalt,
    Iris,
    Violet,
    Mono,
}

/** How Velvet looks, as the viewer chose it in Settings: the [paper] it is drawn on and its [accent]. */
public data class Appearance(val paper: PaperChoice = PaperChoice.Ink, val accent: AccentChoice = AccentChoice.Scarlet)

/**
 * What the viewer chose for playback. A null language means "the device's language". Languages are BCP 47 tags such as
 * `en`, the form a locale's language is stored in.
 */
public data class PlaybackPreferences(
    val quality: PreferredQuality = PreferredQuality.Best,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val subtitles: SubtitleMode = SubtitleMode.WhenNeeded,
    val matchFrameRate: Boolean = true,
    val askBeforeResuming: Boolean = true,
    /** Ask the intro timing database for the parts of an episode to skip, when its file has no chapters for them. */
    val findIntroTimings: Boolean = true,
    /** When the connection can't keep up: step down to a lighter release by itself, ask, or never. */
    val stepDown: StepDownMode = StepDownMode.Automatic,
    /** How much the storage buffer may hold. */
    val storageBuffer: StorageBufferSize = StorageBufferSize.Two,
    /** Whether the read-ahead may use several connections at once. */
    val parallelDownloading: ParallelDownloading = ParallelDownloading.Automatic,
)

/** Everything the viewer can set in Settings and that is not a secret. */
public data class AppPreferences(
    val playback: PlaybackPreferences = PlaybackPreferences(),
    val appearance: Appearance = Appearance(),
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
)
