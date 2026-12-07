package codes.afk.velvet.core.designsystem.focus

import codes.afk.velvet.core.designsystem.theme.ColorMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Velvet's own picker of a title's colour: the main vivid colour of its picture, made readable under white words. */
class VividColorTest {
    private fun picture(vararg parts: Pair<Int, Int>): IntArray =
        parts.flatMap { (rgb, count) -> List(count) { OPAQUE or rgb } }.toIntArray()

    private fun hue(rgb: Int): Float = Hsl.of(rgb).hue

    @Test
    fun theMocksRustStaysAsItIsWhiteAlreadyReadsOnIt() {
        assertEquals(RUST, VividColor.of(picture(RUST to 100)))
    }

    @Test
    fun greysBlacksAndWhitesHaveNoColour() {
        assertNull(VividColor.of(picture(0x808080 to 50, 0x000000 to 50, 0xFFFFFF to 50, 0x1A1A1A to 50)))
    }

    @Test
    fun anEmptyOrTransparentPictureHasNoColour() {
        assertNull(VividColor.of(IntArray(0)))
        assertNull(VividColor.of(IntArray(40) { RUST }))
    }

    @Test
    fun aVividPatchInAGreyPictureIsItsColour() {
        val tint = VividColor.of(picture(0x707070 to 400, BLUE to 30))!!
        assertEquals(hue(BLUE), hue(tint), 1f)
    }

    @Test
    fun theBiggestVividAreaWins() {
        val tint = VividColor.of(picture(BLUE to 40, RUST to 120))!!
        assertEquals(hue(RUST), hue(tint), 2f)
    }

    @Test
    fun theMoreSaturatedAreaWinsWhenTheyAreTheSameSize() {
        val tint = VividColor.of(picture(MUTED_GREEN to 60, VIVID_ORANGE to 60))!!
        assertEquals(hue(VIVID_ORANGE), hue(tint), 3f)
    }

    @Test
    fun aLightColourIsDeepenedUntilWhiteWordsReadOnIt() {
        val tint = VividColor.of(picture(AMBER to 100))!!
        assertTrue("white on it: ${ColorMath.contrast(0xFFFFFF, tint)}", ColorMath.contrast(0xFFFFFF, tint) >= 4.5)
        assertEquals(hue(AMBER), hue(tint), 2f)
    }

    @Test
    fun aScreamingColourIsCalmed() {
        val tint = VividColor.of(picture(0xFF0000 to 100))!!
        assertTrue("saturation ${Hsl.of(tint).saturation}", Hsl.of(tint).saturation <= 0.61f)
        assertTrue(ColorMath.contrast(0xFFFFFF, tint) >= 4.5)
    }

    @Test
    fun hslRoundTrips() {
        listOf(RUST, BLUE, AMBER, 0x3C8A5A, 0x8B33C4).forEach { rgb ->
            val hsl = Hsl.of(rgb)
            assertEquals("%06x".format(rgb), rgb, Hsl.rgb(hsl.hue, hsl.saturation, hsl.lightness))
        }
    }

    private companion object {
        const val OPAQUE = 0xFF shl 24

        /** The TV Home mock's tint for "You Can See Everything" (`.th { --tint }`). */
        const val RUST = 0x9E482E
        const val BLUE = 0x2D5FA8
        const val AMBER = 0xF5C044
        /** Saturation .35: vivid enough to count, half as much as the orange. */
        const val MUTED_GREEN = 0x4A9A5E
        const val VIVID_ORANGE = 0xC8641E
    }
}
