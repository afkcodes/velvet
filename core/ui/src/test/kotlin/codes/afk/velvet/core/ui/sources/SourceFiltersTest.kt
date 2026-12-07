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
import androidx.compose.ui.test.assertIsDisplayed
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
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.hanji.PICKER_SHEET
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
 * The resolutions over the phone's sources ("All", "4K", "1080p", "720p": their counts are said, not shown): they never
 * scroll, they stand inside the sheet's words (20 dp in at each side) sharing that width, no word is cut or ellipsized,
 * and where even so they cannot fit (more than four, or a font too large) they are the picker pill. On the POCO (393
 * dp) and the owner's Motorola (1264 px at 480 dpi: 421 dp), at 100, 130 and 200 % type.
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

    /**
     * Every case on [phone], [width] dp wide: the filters inside the sheet's words, whole, never scrolled; up to four
     * short words fit at every scale, and five are the picker (ADR 0020: a few is up to four).
     */
    private fun assertEveryCaseFits(phone: String, width: Float) {
        show()
        assertEquals(
            "$phone is $width dp wide",
            width,
            compose.onAllNodes(isRoot()).onFirst().getBoundsInRoot().width.value,
            1f,
        )
        for (set in listOf(Three, Four, Five)) {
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

                val room = content()
                val parts = if (isPicker()) listOf("segments:picker") else set.indices.map { "segment:$it" }
                for (part in parts) {
                    val drawn = bounds(part)
                    assertTrue(
                        "$case: $part starts at ${drawn.left}, before ${room.left}",
                        drawn.left.value >= room.left.value - DP,
                    )
                    assertTrue(
                        "$case: $part ends at ${drawn.right}, past ${room.right}",
                        drawn.right.value <= room.right.value + DP,
                    )
                }
                val shown = words()
                assertTrue("$case: some words are shown", shown.isNotEmpty())
                for (word in shown) {
                    val layout = word.layout()
                    val text = word.config[SemanticsProperties.Text].joinToString()
                    assertEquals("$case: \"$text\" is one line", 1, layout.lineCount)
                    assertFalse("$case: \"$text\" is ellipsized", layout.isLineEllipsized(0))
                    // Its whole width is in what it is laid out, and that is inside the sheet's words.
                    val whole = ceil(layout.multiParagraph.intrinsics.maxIntrinsicWidth).toInt()
                    assertTrue("$case: \"$text\" needs $whole px, has ${layout.size.width}", whole <= layout.size.width)
                    val at = word.boundsInRoot
                    val density = compose.density.density
                    assertTrue("$case: \"$text\" starts outside", at.left / density >= room.left.value - DP)
                    assertTrue("$case: \"$text\" ends outside", at.right / density <= room.right.value + DP)
                }

                val segments = set.size <= MOST
                assertEquals("$case: ${if (segments) "segments" else "the picker"}", !segments, isPicker())
            }
        }
    }

    @Test
    fun onThePocoTheResolutionsFitTheSheetOrAreThePicker() {
        assertEveryCaseFits("the POCO", POCO_WIDTH)
    }

    @Test
    @Config(qualifiers = MOTOROLA)
    fun onTheMotorolaTheResolutionsFitTheSheetOrAreThePicker() {
        assertEveryCaseFits("the Motorola", MOTOROLA_WIDTH)
    }

    @Test
    fun theSegmentsShareTheSheetsWidthEachWordInTheMiddleOfItsSegment() {
        show()
        val room = content()
        assertEquals(room.left.value, bounds("segment:0").left.value - INSET, DP)
        assertEquals(room.right.value, bounds("segment:3").right.value + INSET, DP)
        Four.indices.forEach { index ->
            val segment = bounds("segment:$index")
            val word =
                compose
                    .onNode(hasText(Four[index].label) and hasAnyAncestor(hasTestTag("segment:$index")), true)
                    .getBoundsInRoot()
            assertEquals((segment.left + segment.right).value / 2, (word.left + word.right).value / 2, DP)
        }
    }

    @Test
    fun eachSegmentSaysHowManyItHoldsWithoutShowingIt() {
        show()
        val all = compose.onNodeWithTag("segment:0").fetchSemanticsNode().config
        assertEquals(listOf("All, 7 sources"), all.getOrNull(SemanticsProperties.ContentDescription))
        val hd = compose.onNodeWithTag("segment:3").fetchSemanticsNode().config
        assertEquals(listOf("720p, 1 source"), hd.getOrNull(SemanticsProperties.ContentDescription))
        val shown = words().map { it.config[SemanticsProperties.Text].joinToString() }
        assertEquals("only the resolutions are shown", Four.map { it.label }, shown)

        compose.onNodeWithTag("segment:1").performClick()
        compose.waitForIdle()
        assertEquals(listOf<SourceFilter>(SourceFilter.Only(Resolution.Uhd)), chosen)
    }

    @Test
    fun theFivesPickerListsEveryResolutionWithHowManyItHolds() {
        filters.value = Five
        show()
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(PICKER_SHEET))
        compose.onNodeWithTag("sheet:choice:480p").assertIsDisplayed()
        compose.onNode(hasText("4 sources"), useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithTag("sheet:choice:1080p").performClick()
        compose.waitForIdle()
        assertEquals(listOf<SourceFilter>(SourceFilter.Only(Resolution.FullHd)), chosen)
        assertTrue("the sources are back", sheet.isShowing(SOURCES))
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
    fun fiveOnInkAreThePicker() {
        filters.value = Five
        show()
        captureWindow("phone-sources-filters-picker-ink")
    }

    @Test
    fun fiveOnPaperAreThePicker() {
        filters.value = Five
        show(Paper.Paper)
        captureWindow("phone-sources-filters-picker-paper")
    }

    private companion object {
        const val SOURCES = "sources"
        const val MOST = 4
        const val DP = .5f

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

        fun all(count: Int) = SourceFilterUi(SourceFilter.All, "All", count, selected = true)

        val Three = persistentListOf(all(6), Uhd, FullHd)
        val Four = persistentListOf(all(7), Uhd, FullHd, Hd)
        val Five = persistentListOf(all(8), Uhd, FullHd, Hd, Sd)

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
