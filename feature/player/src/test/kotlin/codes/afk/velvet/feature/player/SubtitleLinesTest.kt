package codes.afk.velvet.feature.player

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import codes.afk.velvet.core.playback.StyledRun
import codes.afk.velvet.core.playback.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the subtitle renderer is handed for the player's cues. */
@RunWith(RobolectricTestRunner::class)
class SubtitleLinesTest {
    @Test
    fun `a cue in the viewer's style keeps its words and emphasis, and no look of its own`() {
        val cue = SubtitleCue.Text(listOf(StyledRun("Lamb, wait for "), StyledRun("Coe", italic = true)))

        val line = subtitleLinesOf(listOf(cue)).single()

        assertEquals("Lamb, wait for Coe", line.text.text)
        assertEquals(FontStyle.Italic, line.text.spanStyles.single { it.start == 15 }.item.fontStyle)
        assertNull(line.look)
    }

    @Test
    fun `an ASS file's cues at one place are one block, a line each, with the file's colours and place`() {
        val lines = subtitleLinesOf(AssSamples.cues.toList())

        assertEquals(2, lines.size)
        val sign = lines.first { it.text.text == "MACRODATA REFINEMENT" }
        assertEquals(Color(0xFFF3D84A), sign.text.spanStyles.first().item.color)
        assertEquals(FontWeight.Bold, sign.text.spanStyles.first().item.fontWeight)
        assertEquals(0f, sign.look?.xAnchor)
        assertEquals(Color(0x99000000), sign.look?.box)
        val speakers = lines.first { it.text.text.startsWith("Who") }
        assertEquals("Who's there?\nIt's me, Helly", speakers.text.text)
        assertEquals(.5f, speakers.look?.xAnchor)
        assertEquals(1f, speakers.look?.yAnchor)
    }

    @Test
    fun `pictures are not text and are drawn apart`() {
        val picture = SubtitleCue.Image(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888), 0f, .8f, .5f, .1f)

        assertEquals(0, subtitleLinesOf(listOf(picture)).size)
    }
}
