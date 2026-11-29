package codes.afk.velvet.core.model

/** What the picture does with the screen. Remembered per title. */
public enum class PictureFit {
    /** The whole picture, bars where its shape differs from the screen's. */
    Fit,

    /** No bars: the picture fills the screen and its edges are cut. */
    Fill,

    /** Crops a 2.39:1 ("scope") picture's bars away, for films mastered inside a 16:9 frame. */
    Crop239,

    /** Stretches the picture to 16:9. */
    Stretch169,

    /** The picture at its own size, one video pixel to one screen pixel. */
    Original,
}

/** The subtitles the viewer last picked by hand for a title: none, or a language. */
public sealed interface PickedSubtitles {
    /** Subtitles off; forced subtitles still follow the usual rule (shown when they translate the language heard). */
    public data object Off : PickedSubtitles

    /** Subtitles in [code], an ISO 639-2 code such as `eng`. */
    public data class InLanguage(val code: String) : PickedSubtitles
}

/**
 * What the viewer set for one title while watching it.
 *
 * @property audioLanguage the language (ISO 639-2, such as `hin`) of the audio track last picked by hand; null when
 *   none was, and Settings' languages decide.
 * @property subtitles the subtitles last picked by hand; null when none were, and the usual rules decide.
 */
public data class TitleChoices(
    val fit: PictureFit = PictureFit.Fit,
    val subtitleDelayMs: Int = 0,
    val audioLanguage: String? = null,
    val subtitles: PickedSubtitles? = null,
)

/**
 * What the viewer set in the player and wants kept. The audio delay, night mode and dialogue boost belong to the device
 * (the speakers or the receiver it is connected to, and the room), the rest to a title, by its title id (every episode
 * of a series shares its choices).
 *
 * @property releases the release each video last played on, by video id, the latest last: Resume plays it again.
 */
public data class PlayerChoices(
    val audioDelayMs: Int = 0,
    val titles: Map<String, TitleChoices> = emptyMap(),
    val nightMode: Boolean = false,
    val dialogueBoost: Boolean = false,
    val releases: Map<String, PlayedRelease> = emptyMap(),
)
