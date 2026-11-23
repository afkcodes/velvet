package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.preview.rememberSampleArtwork
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** Five seasons: more than segments ever are, so the seasons' picker. */
internal val FiveSeasons = (1..5).map { Segment("$it", "Season $it", detail = "${it + 5} episodes") }.toPersistentList()

/** All and four resolutions: five, so the resolutions' picker. */
internal val FiveResolutions =
    persistentListOf(
        Segment("all", "All", 9),
        Segment("4k", "4K", 3),
        Segment("1080p", "1080p", 4),
        Segment("720p", "720p", 1),
        Segment("480p", "480p", 1),
    )

/**
 * A captured capsule, read for its highlight: how far it stands from an edge, found by walking in from past the 1 dp
 * rim and its lit top edge to the first pixel lit clearly past the capsule's own fill where the walk began.
 */
internal class Capsule(image: ImageBitmap) {
    private val map = image.toPixelMap()
    val width = map.width
    val height = map.height

    private fun lit(x: Int, y: Int): Float = map[x, y].let { (it.red + it.green + it.blue) / CHANNELS }

    /**
     * Pixels from the capsule's left (or [right]) end to the highlight, along row [y]. Off the middle row the walk
     * starts where the capsule's round end is at that height, past its rim, which is wider there along a row.
     */
    fun fromSide(y: Int, right: Boolean = false): Int {
        val radius = height / 2f
        val across = sqrt(radius * radius - (radius - (y + HALF)).pow(2))
        val start = ceil(radius - across + PAST_RIM * radius / across).toInt()
        val walk = if (right) (width - 1 - start downTo 0) else (start until width)
        val fill = lit(walk.first, y)
        val edge = walk.first { lit(it, y) > fill + STEP }
        return if (right) width - 1 - edge else edge
    }

    /** Pixels from the capsule's top (or [bottom]) to the highlight, down (or up) column [x]. */
    fun fromTop(x: Int, bottom: Boolean = false): Int {
        val walk = if (bottom) (height - 1 - PAST_RIM downTo 0) else (PAST_RIM until height)
        val fill = lit(x, walk.first)
        val edge = walk.first { lit(x, it) > fill + STEP }
        return if (bottom) height - 1 - edge else edge
    }

    private companion object {
        const val CHANNELS = 3f
        const val PAST_RIM = 4
        const val HALF = .5f

        /** A highlight is the chrome at 10 or 12 % over the fill, a step of about .08 in brightness: past a third. */
        const val STEP = .03f
    }
}

/**
 * Both surfaces as they are used, and both forms: All / Movies / Series and three seasons over the page's art, the
 * sources on a sheet's glass, and where there are more than segments ever are, the pickers on each.
 */
@Composable
internal fun Surfaces() {
    val backdrop = rememberBackdrop()
    VelvetTheme(FormFactor.Phone) {
        Box(Modifier.fillMaxSize()) {
            Image(
                rememberSampleArtwork(0),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().backdropSource(backdrop),
                contentScale = ContentScale.Crop,
            )
            Column(
                Modifier.fillMaxSize().padding(top = 120.dp, start = 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                val page = SegmentsSurface.OnPage(backdrop)
                val kinds =
                    persistentListOf(Segment("All", "All"), Segment("Movies", "Movies"), Segment("Series", "Series"))
                GlassSegments(kinds, "All", {}, page, "Show")
                GlassSegments(FiveSeasons.take(3).toPersistentList(), "2", {}, page, "Seasons")
                GlassSegments(FiveSeasons, "2", {}, page, "Seasons")
                Column(
                    Modifier.fillMaxWidth()
                        .frostGlass(backdrop, radius = 28.dp, style = GlassStyle.Sheet)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    GlassSegments(
                        FiveResolutions.take(4).toPersistentList(),
                        "all",
                        {},
                        SegmentsSurface.OnGlass,
                        "Resolution",
                    )
                    GlassSegments(FiveResolutions, "1080p", {}, SegmentsSurface.OnGlass, "Resolution")
                }
            }
        }
    }
}
