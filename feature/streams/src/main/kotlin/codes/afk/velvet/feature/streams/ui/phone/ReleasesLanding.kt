package codes.afk.velvet.feature.streams.ui.phone

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.RowCascade
import codes.afk.velvet.core.designsystem.motion.cascadeRow
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.motion.rememberRowCascade
import codes.afk.velvet.feature.streams.StreamsContent

/**
 * How the releases land, as Uta's lists do: the first answer's rows come in where the placeholders stood, one after
 * another (`RowsArrive`, as an album's tracks do in Uta); a section that answers later fades in over `Arrives`, as
 * Uta's search results do. The keys of what landed with the first answer are kept plainly, so asking changes nothing.
 */
@Stable internal class ReleasesLanding(val cascade: RowCascade, val landed: Set<String>)

/** How [key], the [index]th heading or row from the top, comes in, in [item] of the list. */
internal fun Modifier.landing(landing: ReleasesLanding, item: LazyItemScope, key: String, index: Int): Modifier =
    if (key in landing.landed) {
        cascadeRow(landing.cascade, index)
    } else {
        with(item) { animateItem(fadeInSpec = Arrives.fade(), placementSpec = null, fadeOutSpec = null) }
    }

@Composable
internal fun rememberReleasesLanding(content: StreamsContent): ReleasesLanding {
    val arrived = rememberArrivedAfter(content == StreamsContent.Loading)
    val cascade = rememberRowCascade(arrived)
    val landed = remember { HashSet<String>() }
    val last = remember { BooleanArray(1) }
    if (arrived && !last[0] && content is StreamsContent.Loaded) {
        content.sections.forEach { section ->
            landed += section.key
            section.rows.forEach { landed += it.key }
        }
    }
    last[0] = arrived
    return remember(cascade) { ReleasesLanding(cascade, landed) }
}
