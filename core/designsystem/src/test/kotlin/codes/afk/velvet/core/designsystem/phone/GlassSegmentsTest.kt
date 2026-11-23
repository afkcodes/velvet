package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.frost.Frost
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Velvet's one segmented control: what a tap chooses, where its highlight stands (concentric with the capsule at either
 * end, in the very space the segments are laid out in), how it travels, what each surface is made of, the counts, and
 * the largest font. Pixel checks read the drawn capsule, so a highlight drawn in another space than its segment's
 * fails.
 */
class GlassSegmentsTest : PocoScreenshotTest() {
    private val selected = mutableStateOf("all")
    private val chosen = mutableListOf<String>()

    private fun show(
        segments: ImmutableList<Segment> = Sources,
        surface: SegmentsSurface = SegmentsSurface.OnGlass,
        ground: Color = VelvetColors.page,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                VelvetTheme(FormFactor.Phone) {
                    Box(Modifier.fillMaxSize().background(ground).padding(Side)) {
                        GlassSegments(
                            segments,
                            selected.value,
                            {
                                chosen += it
                                selected.value = it
                            },
                            surface,
                            "Resolution",
                            Modifier.testTag(TAG),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    private fun capsule(): ImageBitmap = compose.onNodeWithTag(TAG).captureToImage()

    @Test
    fun `a tap chooses its segment, and only the chosen one says it is selected`() {
        show()
        compose.onNodeWithTag("segment:4k").assertIsNotSelected()
        compose.onNodeWithTag("segment:4k").performClick()
        compose.waitForIdle()
        assertEquals(listOf("4k"), chosen)
        compose.onNodeWithTag("segment:4k").assertIsSelected()
        compose.onNodeWithTag("segment:all").assertIsNotSelected()
    }

    @Test
    fun `a tap on the capsule's rim above a segment chooses it`() {
        show()
        val capsule = bounds(TAG)
        val middle = bounds("segment:4k").let { (it.left + it.right) / 2f } - capsule.left
        compose.onNodeWithTag(TAG).performTouchInput { click(Offset(middle.toPx(), 1.dp.toPx())) }
        compose.waitForIdle()
        assertEquals(listOf("4k"), chosen)
    }

    @Test
    fun `the segments stand 3 dp in from every side of a 36 dp capsule, 30 dp tall`() {
        show()
        val capsule = bounds(TAG)
        val first = bounds("segment:all")
        val last = bounds("segment:720p")
        assertEquals(36f, capsule.height.value, DP)
        assertEquals(30f, first.height.value, DP)
        assertEquals(3f, (first.left - capsule.left).value, DP)
        assertEquals(3f, (first.top - capsule.top).value, DP)
        assertEquals(3f, (capsule.bottom - first.bottom).value, DP)
        assertEquals(3f, (capsule.right - last.right).value, DP)
    }

    @Test
    fun `the highlight is drawn where the first segment is, as far from the capsule's end as from its top`() {
        show()
        val capsule = Capsule(capsule())
        // The top of the highlight's round end, where it is level: half the capsule's height in from its left.
        val apex = capsule.height / 2
        val left = capsule.fromSide(capsule.height / 2)
        val top = capsule.fromTop(apex)
        assertEquals("left $left px, top $top px", left.toFloat(), top.toFloat(), 1f)
        assertEquals(insetPx(), left.toFloat(), 1f)
        assertEquals(insetPx(), capsule.fromTop(apex, bottom = true).toFloat(), 1f)
    }

    @Test
    fun `the highlight is drawn where the last segment is, as far from the capsule's end as from its top`() {
        selected.value = "720p"
        show()
        val capsule = Capsule(capsule())
        val right = capsule.fromSide(capsule.height / 2, right = true)
        val top = capsule.fromTop(capsule.width - 1 - capsule.height / 2)
        assertEquals("right $right px, top $top px", right.toFloat(), top.toFloat(), 1f)
        assertEquals(insetPx(), right.toFloat(), 1f)
    }

    @Test
    fun `the highlight travels to a new choice on one spring, and lands on it`() {
        show()
        // Along a row above the words, where only the highlight is lit: its edge there is as far in from its left as
        // its round end is narrow at that height, wherever it stands.
        val row = insetPx().toInt() + ABOVE_THE_WORDS
        val from = Capsule(capsule()).fromSide(row)
        val move = ((bounds("segment:720p").left - bounds("segment:all").left).value * density()).toInt()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("segment:720p").performClick()
        compose.mainClock.advanceTimeBy(MID_MS)
        val mid = Capsule(capsule()).fromSide(row)
        assertTrue("between $from and ${from + move}: $mid", mid in (from + 1) until from + move)
        capture("phone-segments-mid", compose.onNodeWithTag(TAG))
        compose.mainClock.advanceTimeBy(SETTLED_MS)
        assertEquals((from + move).toFloat(), Capsule(capsule()).fromSide(row).toFloat(), 1f)
    }

    @Test
    fun `a pressed segment goes down as a tab does, and the capsule stays as it is`() {
        show()
        // The words are inside the segment's layer, so they show its scale; the segment's own bounds are outside it.
        fun words() = compose.onNodeWithText("4K", useUnmergedTree = true).getBoundsInRoot().width.value
        val capsule = bounds(TAG)
        val rest = words()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("segment:4k").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(PRESSED_MS)
        assertEquals(rest * PressScale.TAB, words(), DP)
        assertEquals(capsule, bounds(TAG))
    }

    @Test
    fun `a count follows its label 5 dp after it`() {
        selected.value = "1080p"
        show()
        val label = compose.onNodeWithText("1080p", useUnmergedTree = true).getBoundsInRoot()
        val count = compose.onNodeWithText("2", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(5f, (count.left - label.right).value, DP)
        assertEquals(label.top.value + label.height.value / 2f, count.top.value + count.height.value / 2f, DP)
    }

    @Test
    fun `a choice turns its label semibold and moves no segment and neither end of the capsule`() {
        show()
        val before = Sources.map { bounds("segment:${it.key}") } + bounds(TAG)
        compose.onNodeWithTag("segment:720p").performClick()
        compose.mainClock.advanceTimeBy(SETTLED_MS)
        assertEquals(before, Sources.map { bounds("segment:${it.key}") } + bounds(TAG))
    }

    @Test
    fun `on glass the capsule is the chrome at 6 percent on the sheet, never the solid stand-in`() {
        show(ground = SheetGround)
        val pixels = capsule().toPixelMap()
        val fill = VelvetColors.chromeInlay.compositeOver(SheetGround)
        assertClose(fill, pixels[pixels.width - insetPx().toInt() - 2, pixels.height / 2])
        assertClose(VelvetColors.chromeOnGlass.compositeOver(fill), pixels[insetPx().toInt() + 4, pixels.height / 2])
    }

    @Test
    fun `on the page the capsule is frost, and the chosen one the chrome at 10 percent on it`() {
        show(surface = SegmentsSurface.OnPage(backdrop = null))
        val pixels = capsule().toPixelMap()
        // With nothing to blur, frost is its solid stand-in under the chrome glass's tint and sheen (.04 at its
        // middle).
        val frost = SheenMiddle.compositeOver(Frost.NavGlass.tint.compositeOver(Frost.Solid))
        assertClose(frost, pixels[pixels.width - insetPx().toInt() - 2, pixels.height / 2])
        assertClose(VelvetColors.chromeOn.compositeOver(frost), pixels[insetPx().toInt() + 4, pixels.height / 2])
    }

    @Test
    fun `at the largest font, segments that still fit keep every label whole on one line, never cut into`() {
        selected.value = "All"
        show(Kinds, SegmentsSurface.OnPage(backdrop = null), fontScale = LARGEST_FONT)
        val capsule = bounds(TAG)
        compose.onNodeWithTag("segments:capsule").assertExists()
        Kinds.forEach { segment ->
            val text = compose.onNodeWithText(segment.label, useUnmergedTree = true)
            val layout = textLayout(text.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action)
            assertEquals(1, layout.lineCount)
            // Laid out under no limit of width, a line reports the limit as its width: what counts is its words' own.
            val words = layout.multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue("${segment.label} is cut: $words in ${layout.size}", words <= layout.size.width + 1f)
            assertTrue("${segment.label} is cut at its foot", !layout.didOverflowHeight)
            val label = text.getBoundsInRoot()
            val box = bounds("segment:${segment.key}")
            assertTrue("${segment.label} fits its segment", label.top >= box.top && label.bottom <= box.bottom)
            assertEquals(3f, (box.top - capsule.top).value, DP)
            assertEquals(3f, (capsule.bottom - box.bottom).value, DP)
        }
        assertEquals(3f, (capsule.right - bounds("segment:Series").right).value, DP)
        capture("phone-segments-largest-font", compose.onNodeWithTag(TAG))
    }

    @Test
    fun bothSurfaces() {
        showOnPoco { Surfaces() }
        captureWindow("phone-segments")
    }

    @Test
    fun bothSurfacesPressed() {
        showOnPoco { Surfaces() }
        // Two fingers: one on each surface.
        compose.onNodeWithTag("segment:Movies").performTouchInput { down(0, center) }
        compose.onNodeWithTag("segment:1080p").performTouchInput { down(1, center) }
        compose.waitForIdle()
        captureWindow("phone-segments-pressed")
    }

    private fun density(): Float = compose.density.density

    private fun insetPx(): Float = (3.dp.value * density()).toInt().toFloat()

    private fun textLayout(get: ((MutableList<TextLayoutResult>) -> Boolean)?): TextLayoutResult =
        mutableListOf<TextLayoutResult>().also { checkNotNull(get)(it) }.single()

    private fun assertClose(expected: Color, actual: Color) {
        val off =
            maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
        assertTrue("$actual is not $expected", off <= COLOUR_TOLERANCE)
    }

    private companion object {
        const val TAG = "segments"
        const val DP = .5f
        const val MID_MS = 120L
        const val SETTLED_MS = 1500L
        const val PRESSED_MS = 400L
        const val LARGEST_FONT = 2f

        /** Pixels under the highlight's top: well above the words' glyphs, which start about 10 dp down. */
        const val ABOVE_THE_WORDS = 5
        const val COLOUR_TOLERANCE = 2.5f / 255f
        val Side = 20.dp

        /** A sheet's glass over the dimmed page, as flat as a test can have it. */
        val SheetGround = Color(0xFF1E1D20)
        val SheenMiddle = Color.White.copy(alpha = .04f)

        val Kinds = persistentListOf(Segment("All", "All"), Segment("Movies", "Movies"), Segment("Series", "Series"))

        val Sources =
            persistentListOf(
                Segment("all", "All", 6),
                Segment("4k", "4K", 3),
                Segment("1080p", "1080p", 2),
                Segment("720p", "720p", 1),
            )
    }
}
