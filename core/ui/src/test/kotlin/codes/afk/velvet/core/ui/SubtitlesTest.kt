package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a styled file's lines go, and the sizes and inks of the viewer's choices. Pure. */
class SubtitleLookTest {
    private val frame = Rect(0f, 100f, 1000f, 500f)

    @Test
    fun `the picture is shown whole and centred, bars above and below a wide film and at the sides of a tall one`() {
        val wide = videoFrame(IntSize(1000, 568), 2.39f)
        assertEquals(0f, wide.left)
        assertEquals(1000f, wide.right)
        assertEquals(74.795f, wide.top, .01f)
        assertEquals(493.205f, wide.bottom, .01f)
        assertEquals(Rect(250f, 0f, 750f, 500f), videoFrame(IntSize(1000, 500), 1f))
        assertEquals(Rect(0f, 0f, 1000f, 500f), videoFrame(IntSize(1000, 500), null))
    }

    @Test
    fun `a line stands with its anchor on the file's point, inside the frame`() {
        val topLeft = FileLook(.1f, 0f, .1f, 0f, null, null)
        val foot = FileLook(.5f, .5f, .95f, 1f, null, null)

        assertEquals(IntOffset(100, 140), placeFileLine(topLeft, IntSize(200, 40), frame, floor = 600f))
        assertEquals(IntOffset(400, 440), placeFileLine(foot, IntSize(200, 40), frame, floor = 600f))
        assertEquals(
            IntOffset(800, 460),
            placeFileLine(FileLook(1f, 0f, 1f, 0f, null, null), IntSize(200, 40), frame, 600f),
        )
    }

    @Test
    fun `a line in the lower half keeps clear of the controls, one at the top stays where its file puts it`() {
        val foot = FileLook(.5f, .5f, .95f, 1f, null, null)
        val sign = FileLook(.1f, 0f, .1f, 0f, null, null)

        assertEquals(IntOffset(400, 360), placeFileLine(foot, IntSize(200, 40), frame, floor = 400f))
        assertEquals(IntOffset(100, 140), placeFileLine(sign, IntSize(200, 40), frame, floor = 100f))
    }

    @Test
    fun `a line wraps at the frame's edge on its open sides`() {
        assertEquals(800f, fileLineWidth(FileLook(.2f, 0f, .5f, 0f, null, null), 1000f))
        assertEquals(600f, fileLineWidth(FileLook(.3f, .5f, .5f, 0f, null, null), 1000f))
        assertEquals(100f, fileLineWidth(FileLook(1f, 0f, .5f, 0f, null, null), 1000f))
    }

    @Test
    fun `the sizes are the base's, and a file's own size is kept at Large`() {
        assertEquals(18.sp, subtitleBaseSize(FormFactor.Phone))
        assertEquals(22.sp, subtitleBaseSize(FormFactor.Tv))
        assertEquals(1f, SubtitleSize.Large.againstDefault)
        assertEquals(1.75f / 1.45f, SubtitleSize.Huge.againstDefault)
    }
}

/** The one subtitle renderer, in every edge and over a bright and a dark picture. */
class SubtitlesScreenshotTest : PhoneScreenshotTest() {
    private val line = persistentListOf(SubtitleLine(AnnotatedString("We were never supposed\nto find this place.")))

    private fun showEdges(color: SubtitleColor = SubtitleColor.White) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SubtitleEdge.entries.forEach { edge ->
                        Box(Modifier.fillMaxWidth().height(160.dp).background(Brush.horizontalGradient(Picture))) {
                            Subtitles(line, SubtitleStyle(color = color, edge = edge), FormFactor.Phone, scale = .8f)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun everyEdgeOverADarkAndABrightPicture() {
        showEdges()
        capture("subtitles-edges")
    }

    @Test
    fun everyEdgeInYellow() {
        showEdges(SubtitleColor.Yellow)
        capture("subtitles-edges-yellow")
    }

    @Test
    fun theWordsAreReadOutOnceWhateverTheEdgeDrawsUnderThem() {
        showEdges()

        assertEquals(
            4,
            compose.onAllNodesWithText("We were never supposed\nto find this place.").fetchSemanticsNodes().size,
        )
    }

    private companion object {
        val Picture = listOf(Color(0xFF101418), Color(0xFF6C7A86), Color(0xFFF2EEE6))
    }
}
