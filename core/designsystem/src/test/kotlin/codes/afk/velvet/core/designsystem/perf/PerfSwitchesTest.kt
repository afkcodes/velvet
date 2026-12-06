package codes.afk.velvet.core.designsystem.perf

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The profile build's TV Home bisect: every part is on until it names some, and then exactly those are off. */
class PerfSwitchesTest {
    @After
    fun everythingBackOn() {
        PerfSwitches.switchOff("")
    }

    private fun off(): List<PerfSwitch> = PerfSwitch.entries.filterNot(PerfSwitches::isOn)

    @Test
    fun `every part is on unless the profile build switches it off`() {
        assertEquals(emptyList<PerfSwitch>(), off())
    }

    @Test
    fun `the parts named are off and every other is on`() {
        val unknown = PerfSwitches.switchOff("shades,cardClip")

        assertEquals(listOf(PerfSwitch.Shades, PerfSwitch.CardClip), off())
        assertTrue(unknown.isEmpty())
    }

    @Test
    fun `a switch is named by its key, whatever its case and the spaces around it`() {
        PerfSwitches.switchOff(" FocusScale , rowsfade,,heroText ")

        assertEquals(listOf(PerfSwitch.FocusScale, PerfSwitch.HeroText, PerfSwitch.RowsFade), off())
    }

    @Test
    fun `naming the switches again replaces the ones off before`() {
        PerfSwitches.switchOff("backdrop,halo")
        PerfSwitches.switchOff("glint")

        assertEquals(listOf(PerfSwitch.Glint), off())
    }

    @Test
    fun `a name that is no switch is returned, and the others still go off`() {
        val unknown = PerfSwitches.switchOff("cardDim,cardShadow")

        assertEquals(listOf("cardShadow"), unknown)
        assertEquals(listOf(PerfSwitch.CardDim), off())
    }

    @Test
    fun `every switch fits in the bits and one system property can name them all`() {
        // An Android system property's value holds at most 91 characters.
        val all = PerfSwitch.entries.joinToString(",") { it.key }
        PerfSwitches.switchOff(all)

        assertEquals(PerfSwitch.entries, off())
        assertTrue("$all is ${all.length} characters", all.length <= 91)
        assertTrue(PerfSwitch.entries.size <= Int.SIZE_BITS)
    }
}
