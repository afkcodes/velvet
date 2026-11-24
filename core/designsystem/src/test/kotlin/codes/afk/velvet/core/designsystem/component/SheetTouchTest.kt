package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * A finger that lands on the sheet while it is not ready for one (still rising, changing what it shows, or on its way
 * down) chooses nothing: the sources' picker once showed 4K that nobody tapped (#32). These drive the sheet with the
 * sources' own shape, a resolution control over a list of releases, and a second tap that comes too soon.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class SheetTouchTest : PhoneScreenshotTest() {
    private val sheet = SheetState()
    private var resolution by mutableStateOf("all")
    private val picked = mutableListOf<String>()
    private var releaseTaps = 0

    private val resolutions =
        persistentListOf(
            Segment("all", "All", 6),
            Segment("4k", "4K", 3),
            Segment("1080p", "1080p", 2),
            Segment("720p", "720p", 1),
            Segment("480p", "480p", 1),
        )

    /** The sources: the resolution control (a picker, five of them) over releases. */
    private val sources =
        SheetContent(
            body = {
                Column(Modifier.fillMaxWidth()) {
                    GlassSegments(
                        resolutions,
                        resolution,
                        {
                            picked += it
                            resolution = it
                        },
                        SegmentsSurface.OnGlass,
                        "Resolution",
                    )
                    repeat(ROWS) { index ->
                        Box(
                            Modifier.fillMaxWidth().height(72.dp).pressable({ releaseTaps++ }).testTag("release:$index")
                        ) {
                            BasicText("Release $index")
                        }
                    }
                }
            },
            tag = "sources",
        )

    private fun open() {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Box(Modifier.fillMaxSize()) { SheetHost(sheet, null) }
            }
        }
        compose.runOnIdle { sheet.show(sources) }
        compose.waitForIdle()
    }

    private fun tapAt(point: Offset) =
        compose.onRoot().performTouchInput {
            down(point)
            up()
        }

    private fun centre(tag: String): Offset {
        val bounds = compose.onNodeWithTag(tag).getBoundsInRoot()
        return with(compose.density) {
            Offset(
                ((bounds.left + bounds.right) / 2).toPx(),
                ((bounds.top + bounds.bottom) / 2).toPx(),
            )
        }
    }

    @Test
    fun `a second tap while the sheet goes down chooses nothing on it`() {
        open()
        compose.mainClock.autoAdvance = false
        val release = centre("release:1")
        tapAt(release)
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, releaseTaps)

        // The row's own action lowers the sheet, as a source row does.
        compose.runOnIdle {
            sheet.dismiss()
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeBy(WENT_MILLIS)
        assertTrue("still on its way down", compose.onAllSheets())
        tapAt(release)
        compose.mainClock.advanceTimeByFrame()

        assertEquals("the sheet on its way down takes no tap", 1, releaseTaps)
    }

    @Test
    fun `a tap on the control the instant it appears under the finger chooses no resolution`() {
        open()
        // Open the picker, which takes the place of the sources on the same sheet.
        compose.onNodeWithTag("segments:picker").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(PICKER))

        compose.mainClock.autoAdvance = false
        val row = centre("sheet:choice:720p")
        tapAt(row)
        compose.mainClock.advanceTimeByFrame()
        assertEquals(listOf("720p"), picked)
        // The sources are back where the picker was; a second tap of the same finger lands on them.
        assertTrue(sheet.isShowing("sources"))
        compose.mainClock.advanceTimeBy(40)
        tapAt(row)
        compose.mainClock.advanceTimeByFrame()
        tapAt(centre("segments:picker"))
        compose.mainClock.advanceTimeByFrame()

        assertEquals("no release was started by the second tap", 0, releaseTaps)
        assertEquals("nothing else was chosen", listOf("720p"), picked)
    }

    @Test
    fun `a tap while the sheet is still rising chooses nothing on it`() {
        open()
        val release = centre("release:0")
        compose.runOnIdle { sheet.dismiss() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle {
            sheet.show(sources)
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(RISING_MILLIS)
        tapAt(release)
        compose.mainClock.advanceTimeByFrame()

        assertEquals(0, releaseTaps)
    }

    @Test
    fun `once it has settled a tap chooses, as before`() {
        open()
        tapAt(centre("release:1"))
        compose.waitForIdle()

        assertEquals(1, releaseTaps)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllSheets(): Boolean =
        onAllNodes(androidx.compose.ui.test.hasTestTag("sheet")).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val ROWS = 4
        const val RISING_MILLIS = 250L
        const val WENT_MILLIS = 60L
        const val PICKER = "segments:picker"
    }
}
