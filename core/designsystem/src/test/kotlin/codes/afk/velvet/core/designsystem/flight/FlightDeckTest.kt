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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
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
 * the hero's bed cropped as the hero crops it, turning on its way into the hero's look, so that it lands as exactly
 * what the hero draws and goes in one frame; going home, the reverse. Nothing composed for a frame of it. What is not
 * there flies nothing; an end that keeps its place is never hidden.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h873dp-440dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FlightDeckTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var flights: CoverFlights
    private val bed = FlightBed()

    /** The hero's look as its page has it: null until it is baked. */
    private val look = mutableStateOf<ImageBitmap?>(null)
    private var baked: ImageBitmap? = null
    private val hero = FlightEnd(0.dp, crop = BiasAlignment(0f, -.4f), bed = bed, look = { look.value })
    private var compositions = 0

    /** Shows [card] and the hero, whose look is baked as it is first measured unless [lookLater]. */
    private fun show(card: FlightEnd, lookLater: Boolean = false) {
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
                    // As a card is: its picture inside the clip that rounds it.
                    Spacer(
                        Modifier.offset(CARD_X.dp, CARD_Y.dp)
                            .size(CARD_W.dp, CARD_H.dp)
                            .clip(RoundedCornerShape(card.radius))
                            .flightEnd(card, page.root)
                            .drawBehind { drawRect(Color.Red) }
                    )
                }
            }
        }
        rule.waitForIdle()
        if (!lookLater) rule.runOnIdle { look.value = baked }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun bake(size: IntSize) {
        if (baked == null && size.width > 0) baked = madeUpLook(size.width, size.height)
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

    private fun screen(): PixelMap = rule.onRoot().captureToImage().toPixelMap()

    /** Frames until nothing is in the air: the last one with the flyer drawn, and the first without. */
    private fun landing(): Pair<PixelMap, PixelMap> {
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
    private fun PixelMap.at(x: Float, y: Float): Color {
        val density = rule.density.density
        return this[(x * density).toInt(), (y * density).toInt()]
    }

    /** Every pixel of [map] and this inside [top] to [bottom] dp, whole width, that differ. */
    private fun PixelMap.differences(map: PixelMap, top: Float, bottom: Float): Int {
        val density = rule.density.density
        var differ = 0
        for (y in (top * density).toInt() until (bottom * density).toInt()) {
            for (x in 0 until width) if (this[x, y] != map[x, y]) differ++
        }
        return differ
    }

    @Test
    fun `a card's picture flies into the hero, hiding both while it flies, and goes in one frame as it lands`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        assertTrue("in the air", flights.flying)
        assertTrue("the card is hidden", card.hidden)
        assertTrue("the hero is hidden", hero.hidden)

        var frame = 0
        while (flights.flying && frame < MOST_FRAMES) {
            frames(1)
            frame++
            assertEquals("never a fade over the hero", 1f, flights.deck.bedAlpha(bed))
        }
        assertFalse("landed", flights.flying)
        assertFalse("the hero is shown in the step it lands", hero.hidden)
        assertFalse("the card is back on its own page", card.hidden)
        assertTrue("on the spring's time: $frame frames", frame * FRAME_MS in LANDS_FROM_MS..LANDS_BY_MS)
    }

    @Test
    fun `it lands as the hero's look, so landing changes no pixel of the hero`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        val (before, after) = landing()
        assertEquals("pixels of the hero that change as it lands", 0, before.differences(after, 0f, HERO_DP.toFloat()))
    }

    @Test
    fun `the flyer is the card's picture as it leaves and turns into the hero's look on its way`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        val early = screen().at(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2)
        assertTrue("the card's red, just leaving: $early", early.isRed())
        rule.mainClock.advanceTimeBy(NEARLY_THERE_MS)
        val late = screen().at(HERO_MIDDLE_X, HERO_MIDDLE_Y)
        assertTrue("mostly the hero's look by now: $late", late.blue > late.red + .2f)
    }

    @Test
    fun `once over the hero the flyer is drawn on every frame, its corner's spring going past none included`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        var over = false
        var frame = 0
        while ((flights.flying || frame < TAKE_OFF_FRAMES) && frame < MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val middle = screen().at(HERO_MIDDLE_X, HERO_MIDDLE_Y)
            val drawn = middle != Color.Black
            assertTrue("frame $frame: the flyer is gone from over the hero", drawn || !over)
            over = over || drawn
            frame++
        }
        assertTrue(over)
    }

    @Test
    fun `going home its first frame is the hero as it stood, and it lands as the card, pixel for pixel`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        val standing = screen()
        rule.runOnIdle { flights.deck.fly(FlightPlan(hero, card)) }
        var first: PixelMap? = null
        repeat(TAKE_OFF_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val now = screen()
            if (flights.flying && first == null) first = now
        }
        val leaving = checkNotNull(first) { "it took off" }
        assertEquals(
            "pixels of the hero changed as it took off",
            0,
            standing.differences(leaving, 0f, HERO_DP.toFloat()),
        )
        val (before, after) = landing()
        assertFalse(card.hidden)
        assertTrue(after.at(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2).isRed())
        assertEquals("pixels of the card changed as it landed", 0, before.differences(after, CARD_Y, CARD_Y + CARD_H))
    }

    @Test
    fun `a look baked after take-off grows in on the way, and it still lands as the hero in one frame`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, lookLater = true)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES + 1)
        assertTrue("it flies without waiting for the look", flights.flying)
        frames(LATE_LOOK_FRAMES)
        rule.runOnIdle { look.value = baked }
        frames(1)
        val (before, after) = landing()
        assertEquals(0, before.differences(after, 0f, HERO_DP.toFloat()))
    }

    @Test
    fun `a landing holds over a hero whose look is not baked, grows it in where it rests, then goes`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, lookLater = true)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.mainClock.advanceTimeBy(LANDED_MS)
        frames(1)
        assertTrue("still over the hero", flights.flying)
        assertTrue("the hero is not shown yet", hero.hidden)

        rule.runOnIdle { look.value = baked }
        val (before, after) = landing()
        assertFalse(hero.hidden)
        assertEquals(0, before.differences(after, 0f, HERO_DP.toFloat()))
    }

    @Test
    fun `a hero that never gets a look is shown under the flyer, which fades over it`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, lookLater = true)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.mainClock.advanceTimeBy(LANDED_MS)
        assertTrue("waiting for the look", flights.flying)
        var faded = false
        var frame = 0
        while (flights.flying && frame < MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            if (flights.deck.bedAlpha(bed) < 1f) faded = !hero.hidden
            frame++
        }
        assertFalse(flights.flying)
        assertTrue("the flyer faded over the hero, shown under it", faded)
    }

    @Test
    fun `the hero is hidden from the moment a flight to it is asked for`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        assertTrue("before the card has even recorded", hero.hidden)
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
        assertFalse(hero.hidden)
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

    private fun Color.isRed(): Boolean = red > .8f && blue < .2f

    private companion object {
        const val HERO_DP = 560
        const val CARD_X = 16f
        const val CARD_Y = 600f
        const val CARD_W = 128f
        const val CARD_H = 192f
        const val HERO_MIDDLE_X = 196f
        const val HERO_MIDDLE_Y = 200f
        const val TAKE_OFF_FRAMES = 4
        const val LATE_LOOK_FRAMES = 8
        const val FRAME_MS = 16L
        const val MOST_FRAMES = 200

        /**
         * `Feels.Ghost` (.5, .84) comes to rest, a picture's width from where it left, in about three quarters of a
         * second.
         */
        const val LANDS_FROM_MS = 500L
        const val LANDS_BY_MS = 1_000L

        /** Past the spring's rest. */
        const val LANDED_MS = 1_100L
        const val HANDED_OVER_MS = 400L

        /** Most of the way: the flyer is mostly the hero's look. */
        const val NEARLY_THERE_MS = 450L
    }
}
