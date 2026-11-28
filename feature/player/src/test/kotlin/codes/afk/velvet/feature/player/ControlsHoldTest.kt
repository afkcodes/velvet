package codes.afk.velvet.feature.player

import codes.afk.velvet.feature.player.ui.phone.heldShare
import org.junit.Assert.assertEquals
import org.junit.Test

/** When the controls under a sheet hold their frost, and how they come back to the film (the owner, 2026-11-28). */
class ControlsHoldTest {
    @Test
    fun `nothing is held with no sheet`() {
        assertEquals(0f, heldShare(sheetOpen = false, sheetRisen = 0f), 0f)
    }

    @Test
    fun `held whole while a sheet is open, from the first frame it rises`() {
        listOf(0f, .1f, .5f, 1f).forEach { risen ->
            assertEquals(1f, heldShare(sheetOpen = true, sheetRisen = risen), 0f)
        }
    }

    @Test
    fun `one sheet taking another's place keeps it held`() {
        // More up, then its Sleep timer in its place: the sheet stays open and up throughout.
        val more = heldShare(sheetOpen = true, sheetRisen = 1f)
        val sleep = heldShare(sheetOpen = true, sheetRisen = 1f)
        assertEquals(listOf(1f, 1f), listOf(more, sleep))
    }

    @Test
    fun `it follows the film again as the sheet goes down, from its first frame and with no cut`() {
        // Lowering: no longer open, the sheet still standing as far as it has come down.
        val going = listOf(1f, .8f, .4f, .1f, 0f).map { heldShare(sheetOpen = false, sheetRisen = it) }
        assertEquals(listOf(1f, .8f, .4f, .1f, 0f), going)
        // The first frame down is still all held: nothing jumps as it starts.
        assertEquals(heldShare(sheetOpen = true, sheetRisen = 1f), going.first(), 0f)
    }
}
