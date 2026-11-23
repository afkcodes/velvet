package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.rememberReducedMotion
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/**
 * The hero's words changing as Uta's crate changes the words beside its sleeves: when the pager is let go toward
 * another page, that page's words come in part by part (the eyebrow, the title, the facts, the badges, the buttons),
 * each [PART_STEP_MS] after the one before, on `Feels.Soft`, rising [PART_RISE_DP] from the side the pager turned to.
 * While a finger holds the pager the words of the page coming in wait; the page going keeps its words as it leaves.
 *
 * **One clock**: a turn writes one number a frame, and each part works out its own place from it in its own layer, so
 * nothing recomposes and nothing allocates while the words come in. Between turns nothing runs.
 */
@Stable
internal class HeroWords(first: Int) {
    /** The page whose words are shown, or coming in. */
    var front by mutableIntStateOf(first)
        private set

    /** The page the words left, which keeps them as it slides away. */
    private var leaving by mutableIntStateOf(NONE)
    private var way = 0
    private var elapsedMs by mutableLongStateOf(AT_REST)

    /** Animations are off: every page's words are simply there. */
    var reduced = false

    /** How much of part [part] of page [page] shows, 0 to 1. Read in a layer's block. */
    fun shown(page: Int, part: Int): Float =
        when {
            reduced || page == leaving -> 1f
            page != front -> 0f
            else -> partShown(part, elapsedMs)
        }

    /** How far part [part] of page [page] still has to rise, in dp, up or down. Read in a layer's block. */
    fun rise(page: Int, part: Int): Float =
        if (page == front && !reduced) way * PART_RISE_DP * (1f - shown(page, part)) else 0f

    /** The pager is going to [page]: its words come in, from the side it turned to. */
    suspend fun turnTo(page: Int) {
        if (page == front) return
        way = sign((page - front).toFloat()).toInt()
        leaving = front
        front = page
        elapsedMs = 0L
        try {
            val start = withFrameNanos { it }
            while (elapsedMs < WORDS_MS) elapsedMs = withFrameNanos { (it - start) / NANOS_PER_MS }
        } finally {
            elapsedMs = AT_REST
            leaving = NONE
        }
    }

    private companion object {
        const val NONE = -1
        const val AT_REST = -1L
        const val NANOS_PER_MS = 1_000_000L
        const val MS = 1_000f

        /** The last part's delay and `Feels.Soft`'s settling. */
        val WORDS_MS: Long = (PARTS - 1) * PART_STEP_MS + (Feels.Soft.settleSeconds * MS).toLong()

        fun partShown(part: Int, elapsedMs: Long): Float {
            if (elapsedMs == AT_REST) return 1f
            val since = elapsedMs - part * PART_STEP_MS
            return if (since <= 0L) 0f else Feels.Soft.at(since / MS).coerceIn(0f, 1f)
        }
    }
}

/** Uta's crate words: five parts, 22 ms apart, rising 9 dp. */
private const val PARTS = 5
private const val PART_STEP_MS = 22L
private const val PART_RISE_DP = 9f

/** The hero's words, turned as the pager is let go toward another page. */
@Composable
internal fun rememberHeroWords(pager: PagerState): HeroWords {
    val words = remember(pager) { HeroWords(pager.currentPage) }
    words.reduced = rememberReducedMotion()
    val dragged = pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager, words) {
        snapshotFlow { if (dragged.value) null else pager.targetPage }
            .filterNotNull()
            .distinctUntilChanged()
            .collectLatest { words.turnTo(it) }
    }
    return words
}

/**
 * Part [part] of page [page]'s words, in its own layer: its opacity and its rise cost a property a frame. Words fade
 * draw by draw, which has no edge to cut a glyph's tail; a part with layers of its own ([layered]: the logo and its
 * shadow, the glass buttons) is faded as one picture while it fades, and drawn plainly at rest.
 */
internal fun Modifier.heroPart(words: HeroWords, page: Int, part: Int, layered: Boolean = false): Modifier =
    this.graphicsLayer {
        val shown = words.shown(page, part)
        compositingStrategy =
            when {
                !layered -> CompositingStrategy.ModulateAlpha
                shown < 1f -> CompositingStrategy.Offscreen
                else -> CompositingStrategy.Auto
            }
        alpha = shown
        translationY = words.rise(page, part) * density
    }

/**
 * [layer] made [room] larger on every side than what it holds, with nothing moved: a layer that fades as one picture is
 * cut at its own edge, and the logo's shadow stands outside the logo.
 */
internal fun Modifier.withRoom(room: Dp, layer: Modifier): Modifier =
    this.layout { measurable, constraints ->
            val r = room.roundToPx()
            val inner = measurable.measure(constraints.offset(r * 2, r * 2))
            layout(inner.width - r * 2, inner.height - r * 2) { inner.place(-r, -r) }
        }
        .then(layer)
        .padding(room)
