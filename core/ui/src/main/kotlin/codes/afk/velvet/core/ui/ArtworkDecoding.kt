package codes.afk.velvet.core.ui

/**
 * How a title's picture is decoded.
 *
 * [Software] is for every picture that reaches `TvCard`: the Projector halo draws the painter into a small software
 * bitmap, and drawing a hardware bitmap there crashes. A poster or still is a few hundred kilobytes in software, so
 * this costs almost nothing.
 *
 * [Backdrop] is the hero picture, the one large image on screen. Nothing reads its pixels (there is no blur), so it
 * stays in graphics memory on every Android version.
 */
public enum class ArtworkDecoding {
    Software,
    Backdrop,
}
