package codes.afk.velvet.core.model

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

/** How a focused card looks on TV (docs/adr/0013): the three styles the design system offers. */
public enum class TvFocusStyle {
    Projector,
    Loupe,
    Depth,
}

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
)

/** Everything the viewer can set in Settings and that is not a secret. */
public data class AppPreferences(
    val playback: PlaybackPreferences = PlaybackPreferences(),
    val focusStyle: TvFocusStyle = TvFocusStyle.Projector,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
)
