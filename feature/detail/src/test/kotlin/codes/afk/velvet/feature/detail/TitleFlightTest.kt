package codes.afk.velvet.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.flight.CoverFlights
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.FlightPage
import codes.afk.velvet.core.designsystem.flight.LocalFlightPage
import codes.afk.velvet.core.designsystem.flight.flightRoot
import codes.afk.velvet.core.designsystem.flight.flightStage
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneArtTile
import codes.afk.velvet.core.ui.TitleHeroHeight
import codes.afk.velvet.core.ui.flightKey
import codes.afk.velvet.feature.detail.person.OpenTitle
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.RecordingPersonActions
import codes.afk.velvet.feature.detail.person.key
import codes.afk.velvet.feature.detail.person.preview.PersonSamples
import codes.afk.velvet.feature.detail.person.ui.phone.PersonPhoneScreen
import codes.afk.velvet.feature.detail.person.ui.phone.PosterOrigins
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.phone.DetailPhoneScreen
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** The title the tile opens: the movie sample's, with its backdrop and logo, as a row on Home shows it. */
private val Shore =
    MetaPreview(
        "tt9000",
        ContentType.Movie,
        "The Long Shore",
        "https://img.example.net/shore.jpg",
        "2024",
        8.4,
        listOf("Adventure"),
        background = DetailSamples.COVER,
        logo = "https://img.example.net/hero-light-logo.png",
    )

/**
 * A title whose backdrop is all white, with no logo: on the light paper the tile's hairline (black at 10 %) is the one
 * thing on its picture that is not white, so a ghost of it in the air is plain to see.
 */
private val Blank =
    MetaPreview(
        "tt9001",
        ContentType.Movie,
        "Blank Page",
        "https://img.example.net/blank.jpg",
        "2024",
        7.0,
        listOf("Drama"),
        background = "https://img.example.net/hero-white.jpg",
    )

/**
 * A row's tile on Home and the real phone title page it opens, on one stage that moves the title page as a push and a
 * pop do: the tile's picture flies over Home into the page's hero, and home again over Home to the very tile, landing
 * on each as exactly what it is.
 *
 * The flyer is drawn on the title page, in its hero's bed, but spends most of its flight over the page under it, so
 * nothing on the title page may cut it at the page's edge. The engine's own tests (`FlightDeckTest`, `TileFlightTest`,
 * `StageFlightTest`) fly into heroes of their own making, which stood, as the title page's did until its Hanji rebuild,
 * behind its list; the rebuilt page put its hero's bed inside the list, whose scroll clip cut the flyer to the page,
 * and none of them could see it. This one flies into the title page itself.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class TitleFlightTest : ScreenshotTest() {
    private lateinit var flights: CoverFlights
    private lateinit var scope: CoroutineScope
    private lateinit var home: FlightPage
    private lateinit var title: FlightPage

    /** Where the title page stands, in shares of the screen's width right of its place. */
    private val titleAt = mutableFloatStateOf(HALF_WAY)

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    /** Home with [tile] on it, under the title page it opens, on [paper]. */
    private fun show(tile: MetaPreview = Shore, paper: Paper = Paper.Ink) =
        show(tile.background, tile.flightKey, paper) {
            Box(Modifier.fillMaxSize().background(HOME)) {
                PhoneArtTile(tile, onClick = {}, Modifier.offset(TILE_X.dp, TILE_Y.dp).testTag(TILE))
            }
        }

    /** The stage: [under], and over it the title page of [flight] opened with [cover], where [titleAt] says. */
    private fun show(cover: String?, flight: FlightKey, paper: Paper, under: @Composable () -> Unit) {
        compose.setContent {
            scope = rememberCoroutineScope()
            flights = remember { CoverFlights(scope) }
            flights.density = LocalDensity.current
            home = remember { FlightPage("home", flights, arriving = { false }, moves = {}) }
            title = remember { FlightPage("title", flights, arriving = { false }, moves = { titleAt.floatValue }) }
            VelvetTheme(FormFactor.Phone, paper, Accent.Scarlet) {
                Box(Modifier.fillMaxSize().flightStage(flights)) {
                    CompositionLocalProvider(LocalFlightPage provides home) {
                        Box(Modifier.fillMaxSize().flightRoot(home)) { under() }
                    }
                    // As the stage moves a page: on a layer, with the page's root inside it.
                    CompositionLocalProvider(LocalFlightPage provides title) {
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer { translationX = titleAt.floatValue * size.width }
                                .flightRoot(title)
                        ) {
                            DetailPhoneScreen(
                                DetailSamples.movie,
                                RecordingDetailActions(),
                                cover = cover,
                                flight = flight,
                                heroBaking = { Dispatchers.Unconfined },
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun screen(): PixelMap = compose.onRoot().captureToImage().toPixelMap()

    /** [count] frames, each drawn: a tile records its picture as the screen draws it. */
    private fun frames(count: Int) = repeat(count) { screen().also { compose.mainClock.advanceTimeByFrame() } }

    /** Frames until nothing is in the air: the last one with the flyer drawn, and the first without. */
    private fun landing(): Pair<PixelMap, PixelMap> {
        var last = screen()
        repeat(MOST_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            val now = screen()
            if (!flights.flying) return last to now
            last = now
        }
        error("still in the air after $MOST_FRAMES frames")
    }

    /** The tile is tapped and its page pushed: the picture takes off, and this is its first frame in the air. */
    private fun takeOff(): PixelMap {
        compose.onNodeWithTag(TILE).performClick()
        frames(PUSH_FRAMES)
        return pushed()
    }

    /** The title page is pushed: what was taken for it takes off, and this is its first frame in the air. */
    private fun pushed(): PixelMap {
        compose.runOnIdle { scope.launch { flights.pushed(title) } }
        repeat(TAKE_OFF_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            val now = screen()
            if (flights.flying) return now
        }
        error("nothing took off")
    }

    /** The tile's picture box, in pixels of the screen. */
    private fun tileBox(): IntRect {
        val density = compose.density.density
        return IntRect(
            (TILE_X * density).toInt(),
            (TILE_Y * density).toInt(),
            ((TILE_X + TILE_W) * density).toInt(),
            ((TILE_Y + TILE_H) * density).toInt(),
        )
    }

    /** How much of the tile's picture box shows Home's bare ground: nothing of the tile, nor of a flyer. */
    private fun PixelMap.bareShareOfTile(): Float {
        val box = tileBox()
        var bare = 0
        forEachIn(box) { x, y -> if (this[x, y] == HOME) bare++ }
        return bare.toFloat() / (box.width * box.height)
    }

    /** How many pixels of the tile's picture box differ between this frame and [other]. */
    private fun PixelMap.differencesInTile(other: PixelMap): Int = differencesIn(tileBox(), other)

    /** How many pixels of [box] differ between this frame and [other]. */
    private fun PixelMap.differencesIn(box: IntRect, other: PixelMap): Int {
        var differ = 0
        forEachIn(box) { x, y -> if (this[x, y] != other[x, y]) differ++ }
        return differ
    }

    /** How many pixels of the title page's hero, standing in its place, differ between this frame and [other]. */
    private fun PixelMap.differencesInHero(other: PixelMap): Int {
        var differ = 0
        for (y in 0 until (TitleHeroHeight.value * compose.density.density).toInt()) {
            for (x in 0 until width) if (this[x, y] != other[x, y]) differ++
        }
        return differ
    }

    /**
     * The flyer on the row through its middle, over Home alone: its first and last pixels of the white picture (or the
     * hero's look of it), and how far apart the shades between them are, in levels of 255. Null if it is not there.
     */
    private fun PixelMap.flyerRow(): FlyerRow? {
        val above = ((TILE_Y + TILE_H) * compose.density.density).toInt()
        val rows = (0 until above).filter { y -> (0 until width step 2).any { x -> this[x, y].isPicture() } }
        if (rows.isEmpty()) return null
        val y = (rows.first() + rows.last()) / 2
        val xs = (0 until width).filter { this[it, y].isPicture() }
        val inside = (xs.first() + EDGE_PX until xs.last() - EDGE_PX).map { this[it, y] }
        val spread =
            listOf(Color::red, Color::green, Color::blue).maxOf { channel ->
                inside.maxOf(channel) - inside.minOf(channel)
            }
        return FlyerRow(xs.first(), xs.last(), (spread * LEVELS).toInt())
    }

    private class FlyerRow(val left: Int, val right: Int, val spread: Int)

    /** Grey or near white: the picture, never Home's green or a shadow on it. */
    private fun Color.isPicture(): Boolean = abs(red - green) < GREY && abs(green - blue) < GREY

    private inline fun forEachIn(box: IntRect, each: (Int, Int) -> Unit) {
        for (y in box.top until box.bottom) {
            for (x in box.left until box.right) each(x, y)
        }
    }

    @Test
    fun `the tile's picture takes off over Home, where the tile stood, not cut at the title page's edge`() {
        show()
        assertTrue("the tile stands on Home", screen().bareShareOfTile() < CORNERS)
        val first = takeOff()
        assertTrue("the flyer is drawn where the tile stood", first.bareShareOfTile() < CORNERS)
    }

    @Test
    fun `it comes down on the title page's hero as exactly the hero, and the swap changes no pixel`() {
        show()
        takeOff()
        titleAt.floatValue = 0f
        val (before, after) = landing()
        assertEquals("pixels of the hero that change as it lands", 0, before.differencesInHero(after))
    }

    @Test
    fun `in the air it carries no ghost of the tile's hairline, which leaves with what stands on the picture`() {
        // The page just pushed, still off to the right: all that is in the air is over Home.
        titleAt.floatValue = 1f
        show(Blank, Paper.Paper)
        takeOff()
        val tileWidth = TILE_W * compose.density.density
        var looked = 0
        repeat(MOST_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            if (!flights.flying) return@repeat
            val frame = screen()
            val row = checkNotNull(frame.flyerRow()) { "the flyer is drawn" }
            // Half way to the hero's width and more: what stands on the picture has gone by a third of the way.
            if (row.right - row.left > tileWidth + (frame.width - tileWidth) / 2) {
                looked++
                assertTrue("frame $it: shades across the flyer's middle differ by ${row.spread}", row.spread <= SAME)
            }
        }
        assertTrue("frames looked at: $looked", looked >= MOST_LOOKED)
    }

    @Test
    fun `home again the picture comes down over Home onto the tile, and the swap changes no pixel`() {
        show()
        val standing = screen()
        takeOff()
        titleAt.floatValue = 0f
        landing()
        titleAt.floatValue = HALF_WAY
        compose.runOnIdle { flights.popped(from = title, to = home) }
        frames(PUSH_FRAMES)
        assertTrue("on its way home", flights.flying)
        val (before, after) = landing()
        assertTrue("the flyer is drawn over the tile in its last frame", before.bareShareOfTile() < CORNERS)
        assertEquals("pixels of the tile that change as it lands", 0, before.differencesInTile(after))
        assertEquals("and the tile is as it stood before it flew", 0, standing.differencesInTile(after))
    }

    @Test
    fun `a person's poster, whose page is found only after the tap, flies into its hero and home again`() {
        val film = (PersonSamples.loaded.content as PersonContent.Loaded).titles.first()
        val opens = OpenTitle(film.type, FOUND_ID, film.poster, film.key)
        val posters = PosterOrigins()
        show(film.poster, FlightKey(film.type.value, FOUND_ID), Paper.Ink) {
            PersonPhoneScreen(PersonSamples.loaded, RecordingPersonActions(), posters)
        }
        val standing = screen()
        // Tapped, its id looked up, and its page opening: the poster it was tapped on is taken just before.
        compose.runOnIdle { posters.take(opens) }
        frames(PUSH_FRAMES)
        pushed()
        titleAt.floatValue = 0f
        val (onHero, hero) = landing()
        assertEquals("pixels of the hero that change as it lands", 0, onHero.differencesInHero(hero))
        titleAt.floatValue = HALF_WAY
        compose.runOnIdle { flights.popped(from = title, to = home) }
        frames(PUSH_FRAMES)
        assertTrue("on its way home", flights.flying)
        val (before, after) = landing()
        val poster = posterBox(film.key)
        assertEquals("pixels of the poster that change as it lands", 0, before.differencesIn(poster, after))
        assertEquals("and the poster is as it stood before it flew", 0, standing.differencesIn(poster, after))
    }

    /** The picture of the person's poster [key], 2:3 at the top of its cell, in pixels of the screen. */
    private fun posterBox(key: String): IntRect {
        val cell = compose.onNodeWithTag("person:title:$key").getBoundsInRoot()
        val density = compose.density.density
        val width = (cell.right - cell.left).value * density
        val left = (cell.left.value * density).toInt()
        val top = (cell.top.value * density).toInt()
        return IntRect(left, top, left + width.toInt(), top + (width * POSTER_TALL).toInt())
    }

    private companion object {
        /** Home's ground, a colour nothing else draws: where it shows, nothing is drawn over it. */
        val HOME = Color(0xFF00C853)
        const val TILE = "tile"

        /** The title page half way in from the right, as a push or a pop has it. */
        const val HALF_WAY = .5f
        const val TILE_X = 16f
        const val TILE_Y = 600f
        const val TILE_W = 128f
        const val TILE_H = 192f

        /** A tile's rounded corners leave this little of its box bare, with room for a frame's first step. */
        const val CORNERS = .05f
        const val PUSH_FRAMES = 3
        const val TAKE_OFF_FRAMES = 8
        const val MOST_FRAMES = 200

        /** Pixels at each end of the flyer's row left out: its edge, cut smooth. */
        const val EDGE_PX = 4
        const val LEVELS = 255f
        const val GREY = .08f

        /** Shades this close are one: a picture scaled is not exact to the last level. */
        const val SAME = 3
        const val MOST_LOOKED = 3

        /** What the lookup found for the person's film: Velvet's id for it. */
        const val FOUND_ID = "tt7000"
        const val POSTER_TALL = 1.5f
    }
}
