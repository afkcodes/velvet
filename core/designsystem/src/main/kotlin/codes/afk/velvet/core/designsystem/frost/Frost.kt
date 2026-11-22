package codes.afk.velvet.core.designsystem.frost

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/**
 * The numbers of Velvet's frost, from Uta's "nav" glass and the Home mock's `home.css` (ADR 0015): the one glass recipe
 * (the tab bar, the top button and the hero's round buttons), the two soft strips, and the Home room.
 */
internal object Frost {
    private val White = Color.White

    // ---- Glass: `.frost.nav`.
    val Tint = Color(0xFF1C1A18).copy(alpha = .32f)
    val SheenTop = White.copy(alpha = .06f)
    val SheenBottom = White.copy(alpha = .02f)
    val RimAll = White.copy(alpha = .045f)
    val RimAllWidth: Dp = 1.dp
    val RimTop = White.copy(alpha = .07f)
    val RimTopWidth: Dp = 1.dp
    val Blur: Dp = 26.dp
    const val SATURATION: Float = 1.5f

    /** What glass stands for where there is no live blur (Android 11 and below, or blurs turned off). */
    val Solid = Color(0xFF1C1D20)

    /** Under the blurred backdrop, as a browser's backdrop filter has the page under it. */
    val Ground = VelvetColors.page

    /**
     * How small glass's blur runs, in its own pixels: under about 4 Skia blurs without shrinking its input itself, so
     * the blur is two passes and not six (measured in Uta on the POCO).
     */
    const val GLASS_BLUR_SIGMA: Float = 3.6f

    /** The strips read their backdrop at an eighth: a blur removes exactly what the smaller copy loses. */
    const val STRIP_INPUT_SCALE: Float = .125f

    /** How far past its edges glass reads, so what is about to pass under it is already in the light. */
    val BlurMargin: Dp = 40.dp

    // ---- The status bar strip: `.sbar`, under the clock once the page has moved.
    val TopStripBelowBar: Dp = 24.dp
    val TopStripBlur: Dp = 14.dp
    const val TOP_STRIP_SATURATION: Float = 1.3f
    const val TOP_STRIP_INK: Float = .62f
    const val TOP_STRIP_SOLID_TO: Float = .45f

    // ---- The bottom strip: `.fade`, what passes under the tab bar softens and darkens.
    val FadeHeight: Dp = 120.dp
    val FadeBlur: Dp = 8.dp
    val FadeInk = Color(0xFF0E0D0C)
    const val FADE_INK_BOTTOM: Float = .82f
    const val FADE_INK_MID: Float = .55f
    const val FADE_INK_MID_AT: Float = .45f

    /** The strip's mask, from the bottom: solid this far up, clear at its top. */
    const val FADE_SOLID_TO: Float = .55f

    // ---- The room: `.room`, the front title's art blurred into light behind the top of Home.
    val RoomHeight: Dp = 760.dp
    val RoomPicture: Dp = 900.dp
    val RoomPictureTop: Dp = (-60).dp
    val RoomBlur: Dp = 60.dp
    const val ROOM_SATURATION: Float = 1.25f
    const val ROOM_BRIGHTNESS: Float = .72f
    const val ROOM_VEIL_TOP: Float = .30f
    const val ROOM_VEIL_MID: Float = .62f
    const val ROOM_VEIL_MID_AT: Float = .52f
    const val ROOM_VEIL_LOW: Float = .90f
    const val ROOM_VEIL_LOW_AT: Float = .80f
    const val ROOM_CROSSFADE_MS: Int = 1100

    // ---- The grain over the room, `.grain`: fractal noise, white at 6 %.
    const val GRAIN_TILE_DP: Int = 160
    const val GRAIN_FREQUENCY: Float = 1.15f
    const val GRAIN_OCTAVES: Int = 2
    const val GRAIN_ALPHA: Float = .06f
}

/**
 * How much of a backdrop's resolution glass blurs at, at [density] pixels to the dp: as small as gives
 * [Frost.GLASS_BLUR_SIGMA], about a twentieth on the POCO, never more than a strip's. Pure.
 */
internal fun glassBlurScale(density: Float): Float =
    (Frost.GLASS_BLUR_SIGMA / (Frost.Blur.value * density)).coerceAtMost(Frost.STRIP_INPUT_SCALE)
