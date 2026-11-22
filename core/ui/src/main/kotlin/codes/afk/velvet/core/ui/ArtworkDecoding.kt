package codes.afk.velvet.core.ui

/**
 * How a title's picture is decoded.
 *
 * [Software] is for every picture that reaches `TvCard` or `FogGlass`: the Projector halo and the Fire OS fog fallback
 * draw the painter into a small software bitmap, and drawing a hardware bitmap there crashes. A poster or wide card is
 * a few hundred kilobytes in software (212 x 318 px at 1080p), so this costs almost nothing.
 *
 * [Backdrop] is the hero picture, the one large image on screen. It stays in graphics memory where nothing needs to
 * read its pixels (Android 12 and later blur it live), and is software only where the fog is a downscaled copy (Android
 * 11 and below, which is Fire OS), so a 1080p backdrop costs system memory only on the devices that need it.
 */
public enum class ArtworkDecoding {
    Software,
    Backdrop,
}
