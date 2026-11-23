package codes.afk.velvet.core.designsystem.flight

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A card's picture flying into a hero on the frame clock: both ends hidden while it flies, the card's own drawing in
 * the hero's bed cropped as the hero crops it, a hand-over as it lands, and nothing composed for a frame of it. What is
 * not there flies nothing; an end that keeps its place is never hidden.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h873dp-440dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FlightDeckTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var flights: CoverFlights
    private val bed = FlightBed()
    private val heroReady = mutableStateOf(true)
    private val hero =
        FlightEnd(
            0.dp,
            crop = BiasAlignment(0f, -.4f),
            fade = FootFade(.6f, 1f),
            bed = bed,
            ready = { heroReady.value },
            alwaysRecording = true,
        )
    private var compositions = 0

    private fun show(card: FlightEnd) {
        rule.setContent {
            val scope = rememberCoroutineScope()
            flights = remember { CoverFlights(scope) }
            val page = remember { FlightPage("page", flights, arriving = { false }, moves = {}) }
            SideEffect { compositions++ }
            CompositionLocalProvider(LocalFlightPage provides page) {
                Box(Modifier.fillMaxSize().flightStage(flights).background(Color.Black).flightRoot(page)) {
                    Box(Modifier.fillMaxWidth().height(HERO_DP.dp)) {
                        Spacer(Modifier.fillMaxSize().flightEnd(hero, page.root).drawBehind { drawRect(Color.Blue) })
                        FlightBedLayer(bed)
                    }
                    Spacer(
                        Modifier.offset(CARD_X.dp, CARD_Y.dp)
                            .size(CARD_W.dp, CARD_H.dp)
                            .flightEnd(card, page.root)
                            .drawBehind { drawRect(Color.Red) }
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun fly(from: FlightEnd, to: FlightEnd) {
        rule.runOnIdle { flights.deck.fly(FlightPlan(from, to)) }
    }

    /**
     * [count] frames, each drawn: the card records what it draws as the screen draws it, and under Robolectric the
     * window is drawn only when it is captured, not on the composition's clock.
     */
    private fun frames(count: Int) =
        repeat(count) {
            rule.mainClock.advanceTimeByFrame()
            rule.onRoot().captureToImage()
        }

    /** The colour at [x], [y] dp of the screen. */
    private fun colourAt(x: Float, y: Float): Color {
        val map = rule.onRoot().captureToImage().toPixelMap()
        val density = rule.density.density
        return map[(x * density).toInt(), (y * density).toInt()]
    }

    @Test
    fun `a card's picture flies into the hero, hiding both while it flies, and hands the hero over as it lands`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        assertTrue("in the air", flights.flying)
        assertTrue("the card is hidden", card.hidden)
        assertTrue("the hero is hidden", hero.hidden)

        var frame = 0
        while (hero.hidden && frame < MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            frame++
        }
        assertFalse("the hero is shown again as it lands", hero.hidden)
        assertTrue("on the spring's time: $frame frames", frame * FRAME_MS in LANDS_FROM_MS..LANDS_BY_MS)
        frames(2)
        assertTrue("it hands over", flights.flying)
        assertTrue("the flyer fades over the hero", flights.deck.bedAlpha(bed) < 1f)
        assertFalse("the card is back on its own page", card.hidden)

        rule.mainClock.advanceTimeBy(HANDED_OVER_MS)
        assertFalse(flights.flying)
        assertFalse(card.hidden)
        assertFalse(hero.hidden)
        assertEquals("only the hero, once it has gone", Color.Blue, colourAt(HERO_MIDDLE_X, HERO_MIDDLE_Y))
    }

    @Test
    fun `what lands in the hero is the card's own picture, filling it`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.mainClock.advanceTimeBy(ARRIVED_MS)
        assertTrue(hero.hidden)
        assertEquals("the card's red, in the hero's place", Color.Red, colourAt(HERO_MIDDLE_X, HERO_MIDDLE_Y))
        assertEquals("and across its whole width", Color.Red, colourAt(EDGE_X, HERO_MIDDLE_Y))
    }

    @Test
    fun `it flies back to the card, which is shown again in the step it lands`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(hero, card)
        frames(TAKE_OFF_FRAMES)
        assertTrue(card.hidden)
        assertTrue(hero.hidden)
        rule.mainClock.advanceTimeBy(LANDED_MS + HANDED_OVER_MS)
        assertFalse("no hand-over onto a card: its picture is the flyer's", flights.flying)
        assertFalse(card.hidden)
        assertEquals(Color.Red, colourAt(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2))
    }

    @Test
    fun `a landing holds over a hero not yet ready, and lets go once it has come`() {
        heroReady.value = false
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.mainClock.advanceTimeBy(LANDED_MS)
        assertTrue("still over the hero", flights.flying)
        assertTrue("the hero is not shown yet", hero.hidden)
        assertEquals("and the flyer does not let go", 1f, flights.deck.bedAlpha(bed))

        rule.runOnIdle { heroReady.value = true }
        frames(HOLD_FRAMES)
        assertFalse(flights.flying)
        assertFalse(hero.hidden)
    }

    @Test
    fun `nothing composes while it flies`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        val before = compositions
        rule.mainClock.advanceTimeBy(LANDED_MS + HANDED_OVER_MS)
        assertFalse(flights.flying)
        assertEquals(before, compositions)
    }

    @Test
    fun `a picture that keeps its place is never hidden`() {
        val ground = FlightEnd(0.dp, keepsPlace = true, flies = true)
        show(ground)
        fly(ground, hero)
        frames(TAKE_OFF_FRAMES)
        assertTrue(flights.flying)
        assertFalse(ground.hidden)
        assertTrue(hero.hidden)
    }

    @Test
    fun `under reduced motion nothing flies`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        rule.runOnIdle { flights.enabled = false }
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        assertFalse(flights.flying)
        assertFalse(card.hidden)
    }

    @Test
    fun `an end that is not there flies nothing`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(FlightEnd(8.dp, flies = true), hero)
        frames(TAKE_OFF_FRAMES)
        assertFalse(flights.flying)
        assertFalse(hero.hidden)
    }

    @Test
    fun `a finger on the page lands everything where it stands`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.runOnIdle { flights.landNow() }
        assertFalse(flights.flying)
        assertFalse(card.hidden)
        assertFalse(hero.hidden)
    }

    private companion object {
        const val HERO_DP = 560
        const val CARD_X = 16f
        const val CARD_Y = 600f
        const val CARD_W = 128f
        const val CARD_H = 192f
        const val HERO_MIDDLE_X = 196f
        const val HERO_MIDDLE_Y = 200f
        const val EDGE_X = 4f
        const val TAKE_OFF_FRAMES = 4
        const val FRAME_MS = 16L
        const val MOST_FRAMES = 200

        /**
         * `Feels.Ghost` (.5, .84) comes to rest, a picture's width from where it left, in about three quarters of a
         * second.
         */
        const val LANDS_FROM_MS = 500L
        const val LANDS_BY_MS = 1_000L

        /** Past the spring's rest and the hand-over's `Arrives`. */
        const val LANDED_MS = 1_100L
        const val HANDED_OVER_MS = 400L
        /** Its own fade under the flyer, then the flyer's: two `Arrives` and some. */
        const val HOLD_FRAMES = 30

        /** Within a hundredth of its rest (`Feels.Ghost` at .45 s), and not yet landed. */
        const val ARRIVED_MS = 450L
    }
}
