package codes.afk.velvet.core.designsystem.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uta's timings for what is not a spring, its press depths, and the arithmetic of a page's parts. */
class MotionTest {

    @Test
    fun `what stood in gives way in 180 ms`() {
        assertEquals(180, Arrives.MS)
        assertEquals(180, Arrives.fade<Float>().durationMillis)
    }

    @Test
    fun `rows land 35 ms apart, each over 240 ms, the ninth with the eighth`() {
        assertEquals(0f, RowsArrive.shown(0, 0), 0f)
        assertEquals(1f, RowsArrive.shown(0, 240), 0f)
        assertEquals("the second waits its 35 ms", 0f, RowsArrive.shown(1, 35), 0f)
        assertTrue(RowsArrive.shown(1, 100) > 0f)
        assertEquals(RowsArrive.shown(7, 300), RowsArrive.shown(12, 300), 0f)
        assertEquals(7 * 35L + 240L, RowsArrive.TOTAL_MS)
        assertEquals(1f, RowsArrive.shown(7, RowsArrive.TOTAL_MS), 0f)
    }

    @Test
    fun `press feedback maps a zero-to-one value onto scale`() {
        assertEquals(1f, PressScale.scaleAt(0f, PressScale.CONTROL), 0f)
        assertEquals(PressScale.CONTROL, PressScale.scaleAt(1f, PressScale.CONTROL), 0f)
        assertEquals(0.95f, PressScale.scaleAt(0.5f, PressScale.CONTROL), 1e-4f)
    }

    @Test
    fun `the press depths are Uta's`() {
        assertEquals(.9f, PressScale.CONTROL, 0f)
        assertEquals(.91f, PressScale.PLAY, 0f)
        assertEquals(.93f, PressScale.TAB, 0f)
        assertEquals(.965f, PressScale.TILE, 0f)
        assertEquals(1f, PressScale.NONE, 0f)
        assertEquals(90, PressScale.DOWN_MS)
    }

    @Test
    fun `a page's parts wait, then come in one after another on Soft`() {
        val wait = Poses.PARTS_WAIT_MS
        assertEquals(0f, partEntrance(0, wait.toLong(), wait), 0f)
        assertEquals(Feels.Soft.at(.1f), partEntrance(0, wait + 100L, wait), 1e-5f)
        assertEquals(
            "the second starts one step later",
            Feels.Soft.at(.1f),
            partEntrance(1, wait + Poses.PART_STEP_MS + 100L, wait),
            1e-5f,
        )
        assertEquals("only the first eight enter", 1f, partEntrance(Poses.PARTS_THAT_ENTER, 0L, wait), 0f)
    }

    @Test
    fun `the poses are Uta's`() {
        assertEquals(-118f, Poses.UnderX.value, 0f)
        assertEquals(.26f, Poses.PUSH_DIM, 0f)
        assertEquals(16f, Poses.TabX.value, 0f)
        assertEquals(130f, Poses.BackOutDistance.value, 0f)
        assertEquals(.45f, Poses.BACK_OUT_SPEED, 0f)
    }

    @Test
    fun `a finger's speed keeps 55 percent of the last reading and takes 45 of the new`() {
        val speed = FingerSpeed()
        speed.moved(0f, 0L)
        assertEquals(0f, speed.speed, 0f)
        speed.moved(10f, 10L)
        assertEquals(.45f, speed.speed, 1e-5f)
        speed.moved(30f, 20L)
        assertEquals(.45f * .55f + 2f * .45f, speed.speed, 1e-5f)
    }
}
