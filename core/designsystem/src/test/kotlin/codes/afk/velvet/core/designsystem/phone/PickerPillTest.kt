package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A segmented control never scrolls: more than four choices, or more than its room holds at the current font scale, and
 * it is the picker pill, whose sheet lists every choice. The switch is made as it is laid out, both ways.
 */
class PickerPillTest : PocoScreenshotTest() {
    private val sheet = SheetState()
    private val selected = mutableStateOf("2")
    private val chosen = mutableListOf<String>()
    private val room = mutableStateOf<Dp?>(null)
    private val fontScale = mutableFloatStateOf(1f)

    private fun show(segments: ImmutableList<Segment>?, surface: SegmentsSurface = SegmentsSurface.OnPage(null)) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale.floatValue)) {
                VelvetTheme(FormFactor.Phone) {
                    CompositionLocalProvider(LocalSheet provides sheet) {
                        Box(Modifier.fillMaxSize().background(VelvetColors.page)) {
                            if (segments != null) Choice(segments, surface)
                            SheetHost(sheet, null)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Choice(segments: ImmutableList<Segment>, surface: SegmentsSurface) {
        GlassSegments(
            segments,
            selected.value,
            {
                chosen += it
                selected.value = it
            },
            surface,
            "Seasons",
            Modifier.padding(Side).then(room.value?.let { Modifier.width(it) } ?: Modifier).testTag(TAG),
        )
    }

    private fun isPicker(): Boolean =
        compose.onAllNodes(hasTestTag("segments:picker")).fetchSemanticsNodes().isNotEmpty()

    private fun isSegments(): Boolean =
        compose.onAllNodes(hasTestTag("segments:capsule")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `more than four choices are the picker, saying the chosen one, and never segments`() {
        show(FiveSeasons)
        assertTrue(isPicker())
        assertFalse(isSegments())
        compose
            .onNode(hasText("Season 2") and hasAnyAncestor(hasTestTag("segments:picker")), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `four that do not fit their room are the picker, and segments again once they do`() {
        val four = FiveSeasons.take(4).toPersistentList()
        room.value = NARROW
        show(four)
        assertTrue("four seasons do not fit in $NARROW", isPicker())

        room.value = null
        compose.waitForIdle()
        assertTrue("they fit the width of the screen", isSegments())
        assertFalse(isPicker())
    }

    @Test
    fun `at the largest font, segments that fit at 100 percent become the picker`() {
        room.value = SOURCES_ROOM
        selected.value = "all"
        show(FiveResolutions.take(4).toPersistentList(), SegmentsSurface.OnGlass)
        assertTrue("four resolutions fit in $SOURCES_ROOM at 100 %", isSegments())

        fontScale.floatValue = LARGEST_FONT
        compose.waitForIdle()
        assertTrue("not at 200 %", isPicker())
        assertFalse(isSegments())
        capture("phone-picker-largest-font", compose.onNodeWithTag(TAG))
    }

    @Test
    fun `the picker raises the sheet with every choice, what each holds and the chosen one, and a row chooses`() {
        show(FiveSeasons)
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()

        assertTrue(sheet.isShowing(PICKER_SHEET))
        FiveSeasons.forEach { compose.onNodeWithTag("sheet:choice:${it.label}").assertExists() }
        compose.onNodeWithTag("sheet:choice:Season 2").assertIsSelected()
        compose.onNode(hasText("10 episodes"), useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithTag("sheet:choice:Season 4").performClick()
        compose.waitForIdle()

        assertEquals(listOf("4"), chosen)
        assertFalse(sheet.isOpen)
        compose
            .onNode(hasText("Season 4") and hasAnyAncestor(hasTestTag("segments:picker")), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `a picker on a sheet takes the sheet's place, and gives it back once a choice is made`() {
        selected.value = "all"
        show(null)
        compose.runOnIdle {
            sheet.show(
                SheetContent(
                    body = {
                        GlassSegments(
                            FiveResolutions,
                            selected.value,
                            { selected.value = it },
                            SegmentsSurface.OnGlass,
                            "Resolution",
                        )
                        BasicText("The sources")
                    },
                    tag = SOURCES,
                )
            )
        }
        compose.waitForIdle()
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(PICKER_SHEET))

        compose.onNodeWithTag("sheet:choice:720p").performClick()
        compose.waitForIdle()

        assertEquals("720p", selected.value)
        assertTrue("the sources are back", sheet.isShowing(SOURCES))
    }

    @Test
    fun pickerSheet() {
        show(FiveSeasons)
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sheet").assertIsDisplayed()
        captureWindow("phone-picker-sheet")
    }

    private companion object {
        const val TAG = "choice"
        const val SOURCES = "sources"
        const val LARGEST_FONT = 2f
        val Side = 16.dp
        val NARROW = 240.dp

        /** The sources sheet's room for its filters: the POCO's 393 less 20 each side. */
        val SOURCES_ROOM = 353.dp
    }
}
