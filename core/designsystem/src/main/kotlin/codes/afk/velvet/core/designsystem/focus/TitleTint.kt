package codes.afk.velvet.core.designsystem.focus

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The colour a title lends what has focus on its page (ADR 0020, amended 2026-12-07): a focused TV button or row glows
 * with it behind its fill, which is always the viewer's exact accent; only the glow is the title's. [color] is
 * [Color.Unspecified] while it is unknown (or the picture has nothing vivid), and focus then has no glow (Hanji's paper
 * shadow on the light paper).
 *
 * Read [color] while drawing: a screen keeps one tint and its colour changes as its title does, which redraws the
 * buttons that use it and recomposes nothing.
 */
@Stable
public class TitleTint internal constructor(color: Color) {
    /** The title's colour, or [Color.Unspecified] while unknown. */
    public var color: Color by mutableStateOf(color)
        internal set

    public companion object {
        /** A tint that is already known: previews, tests, a colour taken elsewhere. */
        public fun of(color: Color): TitleTint = TitleTint(color)
    }
}

/**
 * The tint of the title whose picture is [art], known by [key] (its picture's link), remembered for the screen: taken
 * once per picture off the main thread from a small readable copy ([HaloArt]) and kept in a small cache by link, so a
 * title seen again has its colour at once. A null [key] or [art] is a title with no picture: no tint.
 */
@Composable
public fun rememberTitleTint(key: String?, art: HaloArt?): TitleTint {
    val tint = remember { TitleTint(TitleTints.known(key) ?: Color.Unspecified) }
    LaunchedEffect(key, art) {
        val known = TitleTints.known(key)
        tint.color = known ?: Color.Unspecified
        if (known == null && key != null && art != null) tint.color = TitleTints.take(key, art)
    }
    return tint
}

/** Gives the buttons and rows in [content] the colour of [tint]'s title to glow with when they have focus. */
@Composable
public fun ProvideTitleTint(tint: TitleTint?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTitleTint provides tint, content = content)
}

/** The tint of the title whose page this is; null where there is none (Settings, menus). */
internal val LocalTitleTint = staticCompositionLocalOf<TitleTint?> { null }

/** The titles' colours by their picture's link, the latest [SIZE]: [NONE] for a picture with nothing vivid. */
internal object TitleTints {
    private const val SIZE = 48
    private const val NONE = -1

    /** The copy the colour is taken from: 32 x 18, a backdrop's shape, a few hundred pixels. */
    private const val WIDTH_PX = 32
    private const val HEIGHT_PX = 18

    private val cache = LruCache<String, Int>(SIZE)

    /** The colour already taken for [key]: [Color.Unspecified] when it has none, null when not taken yet. */
    fun known(key: String?): Color? = key?.let { cache.get(it) }?.let(::toColor)

    /** Takes [key]'s colour from [art], off the main thread, and keeps it. */
    suspend fun take(key: String, art: HaloArt): Color {
        val rgb =
            art.small(WIDTH_PX, HEIGHT_PX)?.let { image ->
                withContext(Dispatchers.Default) {
                    val pixels = IntArray(image.width * image.height)
                    image.readPixels(pixels)
                    VividColor.of(pixels)
                }
            }
        cache.put(key, rgb ?: NONE)
        return toColor(rgb ?: NONE)
    }

    private fun toColor(rgb: Int): Color = if (rgb == NONE) Color.Unspecified else Color(rgb or OPAQUE)

    private const val OPAQUE = 0xFF shl 24
}
