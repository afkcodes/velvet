package codes.afk.velvet.core.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.CoverFlights
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightPage
import codes.afk.velvet.core.designsystem.flight.LocalFlightPage
import codes.afk.velvet.core.designsystem.flight.flightRoot
import codes.afk.velvet.core.designsystem.flight.flightStage
import codes.afk.velvet.core.designsystem.flight.rememberCoverTarget
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.installFakeArtwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val IMG = "https://img.example.net"

/** A title with its backdrop and logo, as a row's tile shows it. */
private val Sintel =
    MetaPreview(
        "tt1",
        ContentType.Movie,
        "Sintel",
        "$IMG/tt1.jpg",
        "2010",
        7.6,
        listOf("Animation"),
        background = "$IMG/hero-tt1.jpg",
        logo = "$IMG/tt1-logo.png",
    )

/**
 * A row's tile on Home and the title page's hero, on one stage: the tile's whole picture box (the backdrop as the tile
 * cuts it, its foot shade, its logo) flies into the hero and home again, and comes down on the tile as exactly the
 * tile, so nothing (no logo, no shade) appears on it after it lands; its caption under it stays the whole time.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h873dp-440dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TileFlightTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var flights: CoverFlights
    private lateinit var scope: CoroutineScope
    private lateinit var home: FlightPage
    private lateinit var title: FlightPage

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show() {
        rule.setContent {
            scope = rememberCoroutineScope()
            flights = remember { CoverFlights(scope) }
            flights.density = LocalDensity.current
            home = remember { FlightPage("home", flights, arriving = { false }, moves = {}) }
            title = remember { FlightPage("title", flights, arriving = { false }, moves = {}) }
            Box(Modifier.fillMaxSize().flightStage(flights).background(VelvetColors.page)) {
                CompositionLocalProvider(LocalFlightPage provides title) { Hero() }
                CompositionLocalProvider(LocalFlightPage provides home) {
                    Box(Modifier.fillMaxSize().flightRoot(home)) {
                        PhoneArtTile(Sintel, onClick = {}, Modifier.offset(TILE_X.dp, TILE_Y.dp))
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    /** The title page's hero, drawing its look (here plain): what the tile's picture flies into. */
    @Composable
    private fun Hero() {
        val bed = remember { FlightBed() }
        val look = remember { mutableStateOf<ImageBitmap?>(null) }
        val target = rememberCoverTarget(Sintel.flightKey, HeroArtAlignment, bed, { look.value })
        Box(Modifier.fillMaxWidth().height(HERO_DP.dp).flightRoot(title)) {
            Spacer(
                Modifier.fillMaxSize()
                    .onSizeChanged { size ->
                        if (look.value == null) {
                            look.value =
                                ImageBitmap(size.width, size.height).also {
                                    Canvas(it).drawRect(0f, 0f, size.width.toFloat(), size.height.toFloat(), Paint())
                                }
                        }
                    }
                    .then(target.modifier)
                    .drawBehind { look.value?.let { drawImage(it) } }
            )
            FlightBedLayer(bed)
        }
    }

    private fun screen(): PixelMap = rule.onRoot().captureToImage().toPixelMap()

    /** [count] frames, each drawn: a tile records its picture as the screen draws it. */
    private fun frames(count: Int) = repeat(count) { screen().also { rule.mainClock.advanceTimeByFrame() } }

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

    /** A tap on the tile, and the frames a page takes to push: the tile pressed is then its flight's end. */
    private fun tap() {
        rule.onNodeWithContentDescription("Sintel").performClick()
        frames(PUSH_FRAMES)
    }

    private fun openAndLand() {
        tap()
        rule.runOnIdle { scope.launch { flights.pushed(title) } }
        frames(TAKE_OFF_FRAMES)
        assertTrue("the tile's picture is in the air", flights.flying)
        landing()
    }

    /** The tile's picture box, in pixels of the screen: [TILE_W] x [TILE_H] dp at the tile's place. */
    private fun PixelMap.differencesInTile(other: PixelMap): Int {
        val density = rule.density.density
        var differ = 0
        for (y in (TILE_Y * density).toInt() until ((TILE_Y + TILE_H) * density).toInt()) {
            for (x in (TILE_X * density).toInt() until ((TILE_X + TILE_W) * density).toInt()) {
                if (this[x, y] != other[x, y]) differ++
            }
        }
        return differ
    }

    /** Whether the logo is drawn at the tile's foot: some of it is near white there. */
    private fun PixelMap.hasLogo(): Boolean {
        val density = rule.density.density
        val top = ((TILE_Y + TILE_H - LOGO_ZONE) * density).toInt()
        for (y in top until ((TILE_Y + TILE_H) * density).toInt()) {
            for (x in (TILE_X * density).toInt() until ((TILE_X + TILE_W) * density).toInt()) {
                if (this[x, y].luminance() > LOGO_WHITE) return true
            }
        }
        return false
    }

    @Test
    fun `home again the tile's picture lands as the tile, logo and shade and all, and the swap changes no pixel`() {
        show()
        val standing = screen()
        assertTrue("the tile shows its logo", standing.hasLogo())
        openAndLand()
        rule.runOnIdle { flights.popped(from = title, to = home) }
        frames(TAKE_OFF_FRAMES)
        assertTrue("on its way home", flights.flying)
        val (before, after) = landing()
        assertFalse(flights.flying)
        assertTrue("the logo is there in the last frame of the flight", before.hasLogo())
        assertEquals("pixels of the tile that change as it lands", 0, before.differencesInTile(after))
        assertEquals("and the tile is as it stood before it flew", 0, standing.differencesInTile(after))
    }

    @Test
    fun `the logo leaves with the flyer, in the first frame in the air`() {
        show()
        tap()
        rule.runOnIdle { scope.launch { flights.pushed(title) } }
        var first: PixelMap? = null
        repeat(TAKE_OFF_FRAMES + 2) {
            rule.mainClock.advanceTimeByFrame()
            val now = screen()
            if (flights.flying && first == null) first = now
        }
        val leaving = checkNotNull(first) { "it took off" }
        assertTrue("the logo goes with the flyer, not before it", leaving.hasLogo())
    }

    @Test
    fun `the caption under the tile stays the whole time, only the picture box goes`() {
        show()
        tap()
        rule.runOnIdle { scope.launch { flights.pushed(title) } }
        repeat(FLIGHT_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            assertTrue("frame $it: the caption is there", screen().hasCaption())
        }
        assertTrue(flights.flying)
    }

    /** Whether the caption's words are drawn under the tile's picture box: some of them are light. */
    private fun PixelMap.hasCaption(): Boolean {
        val density = rule.density.density
        val top = ((TILE_Y + TILE_H + CAPTION_GAP) * density).toInt()
        for (y in top until top + (CAPTION_DP * density).toInt()) {
            for (x in (TILE_X * density).toInt() until ((TILE_X + TILE_W) * density).toInt()) {
                if (this[x, y].luminance() > LOGO_WHITE) return true
            }
        }
        return false
    }

    private companion object {
        const val HERO_DP = 540
        const val TILE_X = 16f
        const val TILE_Y = 580f
        const val TILE_W = 128f
        const val TILE_H = 192f
        const val TAKE_OFF_FRAMES = 4
        const val PUSH_FRAMES = 3
        const val FLIGHT_FRAMES = 30
        const val MOST_FRAMES = 200
        const val LOGO_ZONE = 50f
        const val LOGO_WHITE = .8f
        const val CAPTION_GAP = 6f
        const val CAPTION_DP = 30f
    }
}
