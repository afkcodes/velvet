package codes.afk.velvet.core.designsystem.focus

import android.graphics.Bitmap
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
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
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
 * title seen again has its colour at once. A null [key] is a title with no picture: no tint. With no [art], the colour
 * is the one a screen that reads the picture anyway gives ([keepTitleTint], as TV Home's backdrop is baked), as soon as
 * it is given.
 */
@Composable
public fun rememberTitleTint(key: String?, art: HaloArt?): TitleTint {
    val tint = remember { TitleTint(TitleTints.known(key) ?: Color.Unspecified) }
    LaunchedEffect(key, art) {
        val known = TitleTints.known(key)
        tint.color = known ?: Color.Unspecified
        when {
            known != null || key == null -> Unit
            art != null -> tint.color = TitleTints.take(key, art)
            else -> tint.color = TitleTints.kept.mapNotNull { TitleTints.known(key) }.first()
        }
    }
    return tint
}

/**
 * Takes the tint of the title whose picture is [picture] (readable, any size) and keeps it by [key], its picture's
 * link, so [rememberTitleTint] has it without reading the picture again: for a screen that reads the picture anyway,
 * off the main thread (TV Home's backdrop as it is baked). A few hundred pixels are read; call it off the main thread.
 */
public fun keepTitleTint(key: String, picture: Bitmap) {
    TitleTints.keep(key, picture)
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

    /** Counts the colours kept from pictures read elsewhere ([keep]), so a tint waiting for one hears of it. */
    val kept = MutableStateFlow(0)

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

    /** Takes [key]'s colour from [picture], read in software, on the calling thread, and keeps it. */
    fun keep(key: String, picture: Bitmap) {
        val small = picture.scale(WIDTH_PX, HEIGHT_PX)
        val pixels = IntArray(WIDTH_PX * HEIGHT_PX)
        small.getPixels(pixels, 0, WIDTH_PX, 0, 0, WIDTH_PX, HEIGHT_PX)
        if (small !== picture) small.recycle()
        cache.put(key, VividColor.of(pixels) ?: NONE)
        kept.update { it + 1 }
    }

    private fun toColor(rgb: Int): Color = if (rgb == NONE) Color.Unspecified else Color(rgb or OPAQUE)

    private const val OPAQUE = 0xFF shl 24
}
