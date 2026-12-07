package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.testing.PocoScreenshotTest
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hanji's segmented choice on the phone: drawn taller than the mocks at the owner's word (46 dp, 40 in a sheet or
 * beside a heading) and laid out 48 for a finger, the chosen one's fill concentric with its capsule, the words in the
 * middle of their segments; and where its segments do not fit (more than four, or a room too small at the current font
 * scale) the picker pill, as tall as they are, whose sheet lists every option.
 */
class SegmentedChoiceTest : PocoScreenshotTest() {
    private val sheet = SheetState()
    private val chosen = mutableIntStateOf(0)
    private val choices = mutableListOf<Int>()
    private val room = mutableStateOf<Dp?>(null)
    private val fontScale = mutableFloatStateOf(1f)

    private fun show(paper: Paper = Paper.Ink, content: @Composable () -> Unit) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale.floatValue)) {
                PaperSurface(FormFactor.Phone, paper, Accent.Scarlet) {
                    CompositionLocalProvider(LocalSheet provides sheet) {
                        Box(Modifier.fillMaxSize().padding(Side)) { content() }
                        SheetHost(sheet, null)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Choice(
        options: ImmutableList<String>,
        size: SegmentsSize,
        picker: PickerSheet? = null,
        fill: Boolean = false,
        descriptions: ImmutableList<String>? = null,
    ) {
        SegmentedChoice(
            options,
            chosen.intValue,
            {
                choices += it
                chosen.intValue = it
            },
            Modifier.testTag(TAG).then(room.value?.let { Modifier.width(it) } ?: Modifier),
            size = size,
            orPicker = picker,
            fillWidth = fill,
            descriptions = descriptions,
        )
    }

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    private fun isPicker(): Boolean =
        compose.onAllNodes(hasTestTag("segments:picker")).fetchSemanticsNodes().isNotEmpty()

    private fun isSegments(): Boolean = compose.onAllNodes(hasTestTag("segment:0")).fetchSemanticsNodes().isNotEmpty()

    private fun px(dp: Dp): Int = (dp.value * compose.density.density).roundToInt()

    /**
     * The capsule as drawn in [node], read from the screen down the middle of [column] (the node itself by default):
     * the rows from its top to its foot, in pixels from the top of what [node] is laid out in.
     */
    private fun drawnRows(node: SemanticsNodeInteraction, column: DpRect = node.getBoundsInRoot()): IntRange {
        val image = node.captureToImage().toPixelMap()
        val x = px((column.left + column.right) / 2 - node.getBoundsInRoot().left)
        val ground = image[x, 0]
        val rows = (0 until image.height).filter { !image[x, it].isCloseTo(ground) }
        return rows.first()..rows.last()
    }

    private fun drawnRows(segment: String): IntRange = drawnRows(compose.onNodeWithTag(TAG), bounds(segment))

    @Test
    fun `the small segments are drawn 40 dp tall in the middle of 48, each at least 48 across and as tall`() {
        show { Choice(Resolutions, SegmentsSize.Small) }
        assertEquals(48f, bounds(TAG).height.value, DP)
        Resolutions.indices.forEach {
            val segment = bounds("segment:$it")
            assertEquals(48f, segment.height.value, DP)
            assertTrue("segment $it is ${segment.width} across", segment.width.value >= 48f - DP)
        }
        val drawn = drawnRows("segment:1")
        assertEquals(px(40.dp).toFloat(), (drawn.last - drawn.first + 1).toFloat(), PX)
        assertEquals(px(4.dp).toFloat(), drawn.first.toFloat(), PX)
    }

    @Test
    fun `the page's segments are drawn 46 dp tall in the middle of 48`() {
        show { Choice(Kinds, SegmentsSize.Regular) }
        assertEquals(48f, bounds(TAG).height.value, DP)
        val drawn = drawnRows("segment:2")
        assertEquals(px(46.dp).toFloat(), (drawn.last - drawn.first + 1).toFloat(), PX)
    }

    @Test
    fun `the chosen one's fill stands 4 dp in from the capsule on every side, its ends half its height round`() {
        show { Choice(Resolutions, SegmentsSize.Small) }
        val image = compose.onNodeWithTag(TAG).captureToImage().toPixelMap()
        val top = drawnRows("segment:1").first
        val inset = px(4.dp)
        val fillHeight = px(40.dp) - 2 * inset
        val middle = top + px(20.dp)
        val surface = image[inset / 2 + 1, middle]
        // Inside the fill's round end on its middle line, before the word (14 dp in).
        val fill = image[inset + px(4.dp), middle]
        // Along the middle, the fill begins 4 dp in from the capsule's end.
        val left = (0 until image.width).first { image[it, middle].isCloseTo(fill) }
        assertEquals(inset.toFloat(), left.toFloat(), PX)
        // Down the middle of its round end, it begins 4 dp under the capsule's top and ends 4 dp over its foot.
        val apex = left + fillHeight / 2
        val lit = (0 until image.height).filter { image[apex, it].isCloseTo(fill) }
        assertEquals((top + inset).toFloat(), lit.first().toFloat(), PX)
        assertEquals(fillHeight.toFloat(), (lit.last() - lit.first() + 1).toFloat(), PX)
        // Two pixels in from its end it is a short chord of a circle half its height across, not a square's side.
        val chord = (0 until image.height).count { image[left + 2, it].isCloseTo(fill) }
        assertTrue("$chord of $fillHeight lit two pixels in", chord < fillHeight / 2)
        assertFalse("the fill is not the capsule's surface", fill.isCloseTo(surface))
    }

    @Test
    fun `every word stands in the middle of its segment, and only the chosen one says it is chosen`() {
        show { Choice(Resolutions, SegmentsSize.Small) }
        Resolutions.forEachIndexed { index, label ->
            val segment = bounds("segment:$index")
            val word = compose.onNodeWithText(label, useUnmergedTree = true).getBoundsInRoot()
            assertEquals((segment.top + segment.bottom).value / 2, (word.top + word.bottom).value / 2, DP)
            assertEquals((segment.left + segment.right).value / 2, (word.left + word.right).value / 2, DP)
        }
        compose.onNodeWithTag("segment:0").assertIsSelected()
        compose.onNodeWithTag("segment:3").assertIsNotSelected()
        compose.onNodeWithTag("segment:3").performClick()
        compose.waitForIdle()
        assertEquals(listOf(3), choices)
        compose.onNodeWithTag("segment:3").assertIsSelected()
        compose.onNodeWithTag("segment:0").assertIsNotSelected()
    }

    @Test
    fun `more than four options are the picker, saying the chosen one, and never segments`() {
        chosen.intValue = 1
        show { Choice(SixSeasons, SegmentsSize.Small, Seasons) }
        assertTrue(isPicker())
        assertFalse(isSegments())
        compose
            .onNode(hasText("Season 2") and hasAnyAncestor(hasTestTag("segments:picker")), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `the picker is drawn as tall as the segments it stands for, its word in its middle`() {
        show {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SegmentedChoice(SixSeasons, 0, {}, Modifier.testTag("small"), SegmentsSize.Small, Seasons)
                SegmentedChoice(SixSeasons, 0, {}, Modifier.testTag("regular"), SegmentsSize.Regular, Seasons)
            }
        }
        for ((tag, drawn) in listOf("small" to 40.dp, "regular" to 46.dp)) {
            val node = compose.onNode(hasTestTag("segments:picker") and hasAnyAncestor(hasTestTag(tag)))
            val pill = node.getBoundsInRoot()
            assertEquals("laid out for a finger", 48f, pill.height.value, DP)
            val rows = drawnRows(node)
            assertEquals(px(drawn).toFloat(), (rows.last - rows.first + 1).toFloat(), PX)
            val word =
                compose
                    .onNode(hasText("Season 1") and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
                    .getBoundsInRoot()
            assertEquals((pill.top + pill.bottom).value / 2, (word.top + word.bottom).value / 2, DP)
        }
    }

    @Test
    fun `four that do not fit their room are the picker, and segments again once they do`() {
        val four = SixSeasons.take(4).toPersistentList()
        room.value = NARROW
        show { Choice(four, SegmentsSize.Small, Seasons) }
        assertTrue("four seasons do not fit in $NARROW", isPicker())

        room.value = null
        compose.waitForIdle()
        assertTrue("they fit the width of the screen", isSegments())
        assertFalse(isPicker())
    }

    @Test
    fun `at the largest font, segments that fit at 100 percent become the picker`() {
        room.value = SOURCES_ROOM
        show { Choice(Resolutions, SegmentsSize.Small, PickerSheet("Resolution")) }
        assertTrue("four resolutions fit in $SOURCES_ROOM at 100 %", isSegments())

        fontScale.floatValue = LARGEST_FONT
        compose.waitForIdle()
        assertTrue("not at 200 %", isPicker())
        assertFalse(isSegments())
    }

    @Test
    fun `filling its room, each segment is its word's width and an equal share of what is left, its word centred`() {
        room.value = SOURCES_ROOM
        show { Choice(ShortResolutions, SegmentsSize.Small, PickerSheet("Quality"), fill = true) }
        val whole = bounds(TAG)
        assertEquals(SOURCES_ROOM.value, whole.width.value, DP)
        assertEquals(whole.left.value + INSET, bounds("segment:0").left.value, DP)
        assertEquals(whole.right.value - INSET, bounds("segment:3").right.value, DP)
        val shares = ShortResolutions.mapIndexed { index, label ->
            val segment = bounds("segment:$index")
            val word = compose.onNodeWithText(label, useUnmergedTree = true).getBoundsInRoot()
            assertEquals((segment.left + segment.right).value / 2, (word.left + word.right).value / 2, DP)
            // Its own width is its word's and 14 dp beside it, or a finger's 48 where that is less.
            segment.width.value - maxOf(word.width.value + 2 * SMALL_PADDING, TOUCH)
        }
        assertTrue("the room left is shared out: $shares", shares.all { it > 1f })
        assertTrue("equally: $shares", shares.max() - shares.min() <= 2 * DP)
    }

    @Test
    fun `filling a room too small for their words, they are the picker`() {
        room.value = NARROW
        show { Choice(SixSeasons.take(4).toPersistentList(), SegmentsSize.Small, Seasons, fill = true) }
        assertTrue(isPicker())
        assertFalse(isSegments())
    }

    @Test
    fun `a segment's description is said in place of its word`() {
        val said = persistentListOf("All, 7 sources", "4K, 4 sources", "1080p, 2 sources", "720p, 1 source")
        show { Choice(ShortResolutions, SegmentsSize.Small, descriptions = said) }
        said.forEachIndexed { index, description ->
            val node = compose.onNodeWithTag("segment:$index").fetchSemanticsNode()
            assertEquals(listOf(description), node.config.getOrNull(SemanticsProperties.ContentDescription))
        }
    }

    @Test
    fun `the picker raises the sheet with every option, what each holds and the chosen one, and a row chooses`() {
        chosen.intValue = 1
        show { Choice(SixSeasons, SegmentsSize.Small, Seasons) }
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()

        assertTrue(sheet.isShowing(PICKER_SHEET))
        SixSeasons.forEach { compose.onNodeWithTag("sheet:choice:$it").assertExists() }
        compose.onNodeWithTag("sheet:choice:Season 2").assertIsSelected()
        compose.onNode(hasText("7 episodes"), useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithTag("sheet:choice:Season 4").performClick()
        compose.waitForIdle()

        assertEquals(listOf(3), choices)
        assertFalse(sheet.isOpen)
        compose
            .onNode(hasText("Season 4") and hasAnyAncestor(hasTestTag("segments:picker")), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `a picker on a sheet takes the sheet's place, and gives it back once a choice is made`() {
        show {}
        compose.runOnIdle {
            sheet.show(
                SheetContent(
                    body = {
                        Column {
                            Choice(SixSeasons, SegmentsSize.Small, Seasons)
                            BasicText("The episodes")
                        }
                    },
                    tag = EPISODES,
                )
            )
        }
        compose.waitForIdle()
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(PICKER_SHEET))

        compose.onNodeWithTag("sheet:choice:Season 5").performClick()
        compose.waitForIdle()

        assertEquals(listOf(4), choices)
        assertTrue("the episodes are back", sheet.isShowing(EPISODES))
    }

    @Composable
    private fun Every() {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SegmentedChoice(Kinds, 0, {})
            SegmentedChoice(Resolutions, 1, {}, size = SegmentsSize.Small)
            SegmentedChoice(SixSeasons.take(3).toPersistentList(), 1, {}, size = SegmentsSize.Small, orPicker = Seasons)
            SegmentedChoice(SixSeasons, 1, {}, size = SegmentsSize.Small, orPicker = Seasons)
            PickerPill(persistentListOf("All genres", "Action", "Drama"), 0, {}, PickerSheet("Genres"))
        }
    }

    /** Every form at rest on Ink: the page's segments, the small ones, the seasons as segments and as the picker. */
    @Test
    fun everyFormOnInk() {
        show { Every() }
        capture("phone-hanji-segments-ink")
    }

    @Test
    fun everyFormOnPaper() {
        show(Paper.Paper) { Every() }
        capture("phone-hanji-segments-paper")
    }

    @Test
    fun theSeasonsPickersSheet() {
        chosen.intValue = 1
        show { Choice(SixSeasons, SegmentsSize.Small, Seasons) }
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sheet").assertIsDisplayed()
        capture("phone-hanji-picker-sheet")
    }

    private fun Color.isCloseTo(other: Color): Boolean =
        maxOf(abs(red - other.red), abs(green - other.green), abs(blue - other.blue)) <= COLOUR_SLACK

    private companion object {
        const val TAG = "choice"
        const val EPISODES = "episodes"
        const val DP = .5f
        const val PX = 1.5f
        const val LARGEST_FONT = 2f
        const val COLOUR_SLACK = 2f / 255f
        val Side = 20.dp
        val NARROW = 240.dp

        /** The sources sheet's room for its filters: the POCO's 393 less 20 each side. */
        val SOURCES_ROOM = 353.dp

        val Kinds = persistentListOf("All", "Movies", "Series")
        val Resolutions = persistentListOf("All 7", "4K 4", "1080p 2", "720p 1")
        val ShortResolutions = persistentListOf("All", "4K", "1080p", "720p")

        /** The small capsule's inset, the room beside a small segment's word, and a finger's width. */
        const val INSET = 4f
        const val SMALL_PADDING = 14f
        const val TOUCH = 48f
        val SixSeasons = (1..6).map { "Season $it" }.toPersistentList()
        val Seasons = PickerSheet("Seasons", (1..6).map<Int, String?> { "${it + 5} episodes" }.toPersistentList())
    }
}
