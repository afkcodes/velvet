package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.ui.FileSize
import kotlin.math.ceil
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The resolutions over the phone's sources ("All", "4K", "1080p", "720p": their counts are said, not shown) are always
 * segments, one for each resolution there is, and never the picker (the owner's word): they never scroll, they stand
 * inside the sheet's words (20 dp in at each side) sharing that width, every one 48 dp tall for a finger, and no word
 * is cut or ellipsized. On the POCO (393 dp) and the owner's Motorola (1264 px at 480 dpi: 421 dp), at 100, 130 and 200
 * % type, with four, five and six of them.
 */
class SourceFiltersTest : PocoScreenshotTest() {
    private lateinit var sheet: SheetState
    private val filters = mutableStateOf(Four)
    private val fontScale = mutableFloatStateOf(1f)
    private val chosen = mutableListOf<SourceFilter>()

    private fun show(paper: Paper = Paper.Ink) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale.floatValue)) {
                VelvetTheme(FormFactor.Phone, paper, Accent.Scarlet) {
                    sheet = rememberSheetState()
                    CompositionLocalProvider(LocalSheet provides sheet) {
                        Box(Modifier.fillMaxSize().background(VelvetTheme.colors.bg))
                        SheetHost(sheet, null)
                    }
                }
            }
        }
        compose.runOnIdle {
            sheet.show(
                SheetContent(
                    head = { SheetTitle("Sources", line = "Dune: Part Two · 7 found") },
                    body = {
                        SourcesBody(
                            found(filters.value),
                            SourcesPlace(0.dp, sheetFoot()),
                            onFilter = { chosen += it },
                            onRetry = {},
                            onChoose = {},
                        )
                    },
                    tag = SOURCES,
                )
            )
        }
        compose.waitForIdle()
    }

    /** The sheet's words: 20 dp in from each of its sides. */
    private fun content(): DpRect {
        val sheet = compose.onNodeWithTag("sheet").getBoundsInRoot()
        return DpRect(sheet.left + SIDE, sheet.top, sheet.right - SIDE, sheet.bottom)
    }

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    private fun isPicker(): Boolean =
        compose.onAllNodes(hasTestTag("segments:picker")).fetchSemanticsNodes().isNotEmpty()

    private fun words(): List<SemanticsNode> =
        compose
            .onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and
                    hasAnyAncestor(hasTestTag("sources:filters")),
                useUnmergedTree = true,
            )
            .fetchSemanticsNodes()

    private fun SemanticsNode.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    /** Each of [count] segments stands inside the sheet's words, 48 dp tall. */
    private fun assertSegmentsContained(case: String, count: Int) {
        val room = content()
        for (index in 0 until count) {
            val drawn = bounds("segment:$index")
            assertTrue("$case: $index starts at ${drawn.left}, before ${room.left}", drawn.left >= room.left - DP.dp)
            assertTrue("$case: $index ends at ${drawn.right}, past ${room.right}", drawn.right <= room.right + DP.dp)
            assertEquals("$case: $index is a finger's 48 tall", TOUCH, drawn.height.value, DP)
        }
    }

    /** Every word shown is one line, not ellipsized, has its whole width, and stands inside the sheet's words. */
    private fun assertWordsWhole(case: String, labels: List<String>) {
        val room = content()
        val shown = words()
        assertEquals("$case: every resolution is shown", labels, shown.map { it.text() })
        val density = compose.density.density
        for (word in shown) {
            val layout = word.layout()
            val text = word.text()
            assertEquals("$case: \"$text\" is one line", 1, layout.lineCount)
            assertFalse("$case: \"$text\" is ellipsized", layout.isLineEllipsized(0))
            val whole = ceil(layout.multiParagraph.intrinsics.maxIntrinsicWidth).toInt()
            assertTrue("$case: \"$text\" needs $whole px, has ${layout.size.width}", whole <= layout.size.width)
            val at = word.boundsInRoot
            assertTrue("$case: \"$text\" starts outside", at.left / density >= room.left.value - DP)
            assertTrue("$case: \"$text\" ends outside", at.right / density <= room.right.value + DP)
        }
    }

    private fun SemanticsNode.text(): String = config[SemanticsProperties.Text].joinToString()

    /**
     * Every case on [phone], [width] dp wide: segments, never the picker, inside the sheet's words, whole, unscrolled.
     */
    private fun assertEveryCaseIsSegments(phone: String, width: Float) {
        show()
        val window = compose.onAllNodes(isRoot()).onFirst().getBoundsInRoot()
        assertEquals("$phone is $width dp wide", width, window.width.value, 1f)
        for (set in listOf(Four, Five, Six)) {
            for (scale in Scales) {
                filters.value = set
                fontScale.floatValue = scale
                compose.waitForIdle()
                val case = "${set.size} filters at ${(scale * 100).toInt()} % on $phone"

                val scrolls =
                    compose
                        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
                        .fetchSemanticsNodes()
                assertTrue("$case: nothing scrolls sideways", scrolls.isEmpty())
                assertFalse("$case: never the picker", isPicker())
                assertSegmentsContained(case, set.size)
                assertWordsWhole(case, set.map { it.label })
            }
        }
    }

    @Test
    fun onThePocoTheResolutionsAreAlwaysSegmentsInsideTheSheet() {
        assertEveryCaseIsSegments("the POCO", POCO_WIDTH)
    }

    @Test
    @Config(qualifiers = MOTOROLA)
    fun onTheMotorolaTheResolutionsAreAlwaysSegmentsInsideTheSheet() {
        assertEveryCaseIsSegments("the Motorola", MOTOROLA_WIDTH)
    }

    @Test
    fun theSegmentsShareTheSheetsWidthEachWordInTheMiddleOfItsSegment() {
        show()
        for (set in listOf(Four, Six)) {
            filters.value = set
            compose.waitForIdle()
            val room = content()
            assertEquals(room.left.value, bounds("segment:0").left.value - INSET, DP)
            assertEquals(room.right.value, bounds("segment:${set.lastIndex}").right.value + INSET, DP)
            set.indices.forEach { index ->
                val segment = bounds("segment:$index")
                val word =
                    compose
                        .onNode(hasText(set[index].label) and hasAnyAncestor(hasTestTag("segment:$index")), true)
                        .getBoundsInRoot()
                assertEquals((segment.left + segment.right).value / 2, (word.left + word.right).value / 2, DP)
            }
        }
    }

    @Test
    fun eachSegmentSaysHowManyItHoldsWithoutShowingIt() {
        filters.value = Six
        show()
        val all = compose.onNodeWithTag("segment:0").fetchSemanticsNode().config
        assertEquals(listOf("All, 9 sources"), all.getOrNull(SemanticsProperties.ContentDescription))
        val hd = compose.onNodeWithTag("segment:3").fetchSemanticsNode().config
        assertEquals(listOf("720p, 1 source"), hd.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals("only the resolutions are shown", Six.map { it.label }, words().map { it.text() })

        compose.onNodeWithTag("segment:1").performClick()
        compose.onNodeWithTag("segment:4").performClick()
        compose.waitForIdle()
        assertEquals(listOf(SourceFilter.Only(Resolution.Uhd), SourceFilter.Only(Resolution.Sd)), chosen)
    }

    @Test
    fun fourOnInk() {
        show()
        captureWindow("phone-sources-filters-ink")
    }

    @Test
    fun fourOnPaper() {
        show(Paper.Paper)
        captureWindow("phone-sources-filters-paper")
    }

    @Test
    fun sixOnInk() {
        filters.value = Six
        show()
        captureWindow("phone-sources-filters-six-ink")
    }

    @Test
    fun sixOnPaper() {
        filters.value = Six
        show(Paper.Paper)
        captureWindow("phone-sources-filters-six-paper")
    }

    /** Six at the largest type: the room beside each word at its least, the smaller words. */
    @Test
    fun sixAtTheLargestType() {
        filters.value = Six
        fontScale.floatValue = LARGEST_FONT
        show()
        captureWindow("phone-sources-filters-six-largest-type")
    }

    private companion object {
        const val SOURCES = "sources"
        const val DP = .5f
        const val TOUCH = 48f
        const val LARGEST_FONT = 2f

        /** The capsule's 4 dp inset, before the first segment and after the last. */
        const val INSET = 4f
        const val MOTOROLA = "w421dp-h927dp-480dpi"
        const val MOTOROLA_WIDTH = 421f
        const val POCO_WIDTH = 393f
        val SIDE = 20.dp
        val Scales = listOf(1f, 1.3f, 2f)

        val Uhd = SourceFilterUi(SourceFilter.Only(Resolution.Uhd), "4K", 4, selected = false)
        val FullHd = SourceFilterUi(SourceFilter.Only(Resolution.FullHd), "1080p", 2, selected = false)
        val Hd = SourceFilterUi(SourceFilter.Only(Resolution.Hd), "720p", 1, selected = false)
        val Sd = SourceFilterUi(SourceFilter.Only(Resolution.Sd), "480p", 1, selected = false)

        /** A sixth as wide as any could be ("SD"; the real sixth is "8K", a little narrower). */
        val Sixth = SourceFilterUi(SourceFilter.Only(Resolution.EightK), "SD", 1, selected = false)

        fun all(count: Int) = SourceFilterUi(SourceFilter.All, "All", count, selected = true)

        val Four = persistentListOf(all(7), Uhd, FullHd, Hd)
        val Five = persistentListOf(all(8), Uhd, FullHd, Hd, Sd)
        val Six = persistentListOf(all(9), Uhd, FullHd, Hd, Sd, Sixth)

        fun found(filters: ImmutableList<SourceFilterUi>): SourcesContent.Found =
            SourcesContent.Found(
                found = filters.first().count,
                filters = filters,
                rows =
                    persistentListOf(
                        row("a", "4K", "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.HEVC.TrueHD.7.1.Atmos"),
                        row("b", "4K", "Dune.Part.Two.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265"),
                        row("c", "1080p", "Dune.Part.Two.2024.1080p.BluRay.x264.DTS-HD.MA.7.1"),
                    ),
                notices = persistentListOf(),
                isSearching = false,
            )

        fun row(key: String, resolution: String, name: String): SourceRowUi =
            SourceRowUi(
                key = key,
                badges = persistentListOf(resolution, "Dolby Vision", "Atmos"),
                size = FileSize("30.4", "GB"),
                name = name,
                status = SourceStatus.Ready,
                via = "TorBox",
            )
    }
}
