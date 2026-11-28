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

    /** The chrome's glass, `.frost.nav`, as the numbers above. */
    val NavGlass: GlassRecipe =
        GlassRecipe(Blur, SATURATION, Tint, listOf(0f to SheenTop, 1f to SheenBottom), RimAll, RimTop)

    /** A sheet's glass, the mock's `.sheet`: blur 30, saturate 1.5, `#161619` .74, sheen .06 to .015 at 30 %. */
    val SheetGlass: GlassRecipe =
        GlassRecipe(
            blur = 30.dp,
            saturation = 1.5f,
            tint = Color(0xFF161619).copy(alpha = .74f),
            sheen =
                listOf(
                    0f to White.copy(alpha = .06f),
                    .3f to White.copy(alpha = .015f),
                    1f to White.copy(alpha = .015f),
                ),
            rimAll = White.copy(alpha = .05f),
            rimTop = White.copy(alpha = .10f),
        )

    /**
     * The player's sheet and panel over the film (the owner, 2026-11-28: "real frost, not a grey slab"): the sheet's
     * glass, its blur 24 so the film's shapes still move in it and its saturation 1.8 so their colours come through,
     * over the film dimmed by [codes.afk.velvet.core.designsystem.component.SheetDims.FILM_DIM], its tint at .77: the
     * least that keeps every word on it at 4.5:1 at its brightest (the sheen's top) over a frame that is all white, its
     * quiet words being secondary there. The words that set it are a season's segment not chosen, on the segments' 6 %
     * capsule (4.5:1), and the chosen one's on its 12 % pill (5.0:1). The film shows through at 17 % of its light,
     * where it showed at 9 % under the .82 of tertiary words and the full sheet's dim.
     */
    val SheetOverFilmGlass: GlassRecipe =
        SheetGlass.copy(blur = 24.dp, saturation = 1.8f, tint = Color(0xFF161619).copy(alpha = .77f))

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

    /** `.sbar.tall`: under a page's own top row of buttons too, 104 dp under the mock's 34 dp bar. */
    val TopBarStripBelowBar: Dp = 70.dp
    val TopStripBlur: Dp = 14.dp
    const val TOP_STRIP_SATURATION: Float = 1.3f
    const val TOP_STRIP_INK: Float = .62f
    const val TOP_STRIP_SOLID_TO: Float = .45f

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

/** One glass recipe: its blur and saturation, its tint, its sheen from the top, its rim and its top edge. */
internal data class GlassRecipe(
    val blur: Dp,
    val saturation: Float,
    val tint: Color,
    val sheen: List<Pair<Float, Color>>,
    val rimAll: Color,
    val rimTop: Color,
)

/**
 * How much of a backdrop's resolution glass blurs at, at [density] pixels to the dp, for a blur of [blur]: as small as
 * gives [Frost.GLASS_BLUR_SIGMA], about a twentieth on the POCO for the chrome's 26 dp, never more than a strip's. A
 * blur any wider in its own pixels has Skia shrink its input first: a sheet's 30 dp at the chrome's scale was 4.15
 * pixels, and six passes where two do. Pure.
 */
internal fun glassBlurScale(density: Float, blur: Dp = Frost.Blur): Float =
    (Frost.GLASS_BLUR_SIGMA / (blur.value * density)).coerceAtMost(Frost.STRIP_INPUT_SCALE)
