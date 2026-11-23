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

/** What the viewer set for one title while watching it. */
public data class TitleChoices(val fit: PictureFit = PictureFit.Fit, val subtitleDelayMs: Int = 0)

/**
 * What the viewer set in the player and wants kept: the audio delay belongs to the device (the speakers or the receiver
 * it is connected to), the rest to a title, by its title id (every episode of a series shares its choices).
 */
public data class PlayerChoices(val audioDelayMs: Int = 0, val titles: Map<String, TitleChoices> = emptyMap())
