package codes.afk.velvet.core.designsystem.flight

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A card and a hero on one page of a stage, on the frame clock, for flights between them: the card a red picture (and,
 * asked for, a green band at its foot, as a tile's shade and logo stand on its picture), the hero drawing its look.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h873dp-440dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class FlightDeckTestBase {
    @get:Rule val rule = createComposeRule()

    internal lateinit var flights: CoverFlights
    internal val bed = FlightBed()

    /** The hero's look as its page has it: null until it is baked. */
    internal val look = mutableStateOf<ImageBitmap?>(null)
    internal var baked: ImageBitmap? = null
    internal val hero = FlightEnd(0.dp, crop = BiasAlignment(0f, -.4f), bed = bed, look = { look.value })
    internal var compositions = 0

    /** How far the card's list has scrolled up, in dp: read as the card is placed, as a lazy list's items are. */
    internal val scrolled = mutableFloatStateOf(0f)

    /** What has been inserted above the card, in dp: a row above that changed height, a layout shift. */
    internal val inserted = mutableFloatStateOf(0f)

    /** The card is composed; false, its list has disposed it. */
    internal val cardThere = mutableStateOf(true)

    /**
     * Shows [card] and the hero, whose look is baked as it is first measured unless [lookLater]; with [overlay], a band
     * of green at the card's foot stands on its picture, as a tile's shade and logo do.
     */
    internal fun show(card: FlightEnd, lookLater: Boolean = false, overlay: Boolean = false) {
        rule.setContent {
            val scope = rememberCoroutineScope()
            flights = remember { CoverFlights(scope) }
            // As the stage sets it: the corners a flyer goes between are the ends' own, in pixels.
            flights.density = LocalDensity.current
            val page = remember { FlightPage("page", flights, arriving = { false }, moves = {}) }
            SideEffect { compositions++ }
            CompositionLocalProvider(LocalFlightPage provides page) {
                Box(Modifier.fillMaxSize().flightStage(flights).background(Color.Black).flightRoot(page)) {
                    Box(Modifier.fillMaxWidth().height(HERO_DP.dp).onSizeChanged(::bake)) {
                        // As the title page's hero: it draws its look, the very picture the flyer turns into.
                        Spacer(
                            Modifier.fillMaxSize().flightEnd(hero, page.root).drawBehind {
                                look.value?.let { drawImage(it) }
                            }
                        )
                        FlightBedLayer(bed)
                    }
                    if (cardThere.value) {
                        Column(Modifier.fillMaxSize()) {
                            Spacer(Modifier.height((CARD_Y + inserted.floatValue).dp))
                            Card(card, page, overlay)
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        if (!lookLater) rule.runOnIdle { look.value = baked }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    /**
     * As a card is: its picture inside the clip that rounds it, all red; with [overlay], a band of green at its foot
     * over it, as a tile's shade and logo stand on its picture.
     */
    @Composable
    private fun Card(card: FlightEnd, page: FlightPage, overlay: Boolean) {
        val density = LocalDensity.current.density
        Box(
            Modifier.offset {
                    IntOffset((CARD_X * density).roundToInt(), -(scrolled.floatValue * density).roundToInt())
                }
                .size(CARD_W.dp, CARD_H.dp)
                .clip(RoundedCornerShape(card.radius))
        ) {
            Spacer(Modifier.fillMaxSize().flightEnd(card, page.root).drawBehind { drawRect(Color.Red) })
            if (overlay) {
                Spacer(
                    Modifier.fillMaxSize().flightOverlay(card).drawBehind {
                        drawRect(
                            Color.Green,
                            Offset(0f, size.height * FOOT),
                            size.copy(height = size.height * (1f - FOOT)),
                        )
                    }
                )
            }
        }
    }

    internal fun bake(size: IntSize) {
        if (baked == null && size.width > 0) baked = madeUpLook(size.width, size.height)
    }

    internal fun fly(from: FlightEnd, to: FlightEnd, carriers: () -> Boolean = { false }) {
        rule.runOnIdle { flights.deck.fly(FlightPlan(from, to, carriers)) }
    }

    /**
     * [count] frames, each drawn: the card records what it draws as the screen draws it, and under Robolectric the
     * window is drawn only when it is captured, not on the composition's clock.
     */
    internal fun frames(count: Int) =
        repeat(count) {
            rule.mainClock.advanceTimeByFrame()
            rule.onRoot().captureToImage()
        }

    internal fun screen(): PixelMap = rule.onRoot().captureToImage().toPixelMap()

    /** Frames until nothing is in the air: the last one with the flyer drawn, and the first without. */
    internal fun landing(): Pair<PixelMap, PixelMap> {
        var last = screen()
        repeat(MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val now = screen()
            if (!flights.flying) return last to now
            last = now
        }
        error("still in the air after $MOST_FRAMES frames")
    }

    /** The colour at [x], [y] dp of [map]. */
    internal fun PixelMap.at(x: Float, y: Float): Color {
        val density = rule.density.density
        return this[(x * density).toInt(), (y * density).toInt()]
    }

    /** Every pixel of [map] and this inside [top] to [bottom] dp, whole width, that differ. */
    internal fun PixelMap.differences(map: PixelMap, top: Float, bottom: Float): Int {
        val density = rule.density.density
        var differ = 0
        for (y in (top * density).toInt() until (bottom * density).toInt()) {
            for (x in 0 until width) if (this[x, y] != map[x, y]) differ++
        }
        return differ
    }
}

internal const val HERO_DP = 560
internal const val CARD_X = 16f
internal const val CARD_Y = 600f
internal const val CARD_W = 128f
internal const val CARD_H = 192f
internal const val HERO_MIDDLE_X = 196f
internal const val HERO_MIDDLE_Y = 200f
internal const val TAKE_OFF_FRAMES = 4
internal const val LATE_LOOK_FRAMES = 8
internal const val FRAME_MS = 16L
internal const val MOST_FRAMES = 200

/** `Feels.Ghost` (.5, .84) comes to rest, a picture's width from where it left, in about three quarters of a second. */
internal const val LANDS_FROM_MS = 500L
internal const val LANDS_BY_MS = 1_000L

/** Past the spring's rest. */
internal const val LANDED_MS = 1_100L
internal const val HANDED_OVER_MS = 400L

/** Most of the way: the flyer is mostly the hero's look. */
internal const val NEARLY_THERE_MS = 450L

/** Where the green band at the card's foot begins, in shares of its height. */
internal const val FOOT = .7f
