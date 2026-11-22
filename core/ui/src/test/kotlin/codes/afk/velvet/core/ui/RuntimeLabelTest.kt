package codes.afk.velvet.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RuntimeLabelTest {
    @Test
    fun `an hour or more is hours and minutes, and whole hours are hours alone`() {
        assertEquals("2 h 53 min", formatRuntime("173 min"))
        assertEquals("1 h 4 min", formatRuntime("64 min"))
        assertEquals("2 h", formatRuntime("120 min"))
        assertEquals("1 h", formatRuntime("60 min"))
    }

    @Test
    fun `under an hour is minutes alone`() {
        assertEquals("45 min", formatRuntime("45 min"))
        assertEquals("5 min", formatRuntime("5 min"))
        assertEquals("59 min", formatRuntime("59 min"))
    }

    @Test
    fun `other spellings of minutes are read`() {
        assertEquals("2 h 5 min", formatRuntime("125 minutes"))
        assertEquals("1 h 30 min", formatRuntime(" 90 MIN "))
        assertEquals("1 h 30 min", formatRuntime("90min"))
    }

    @Test
    fun `a runtime that is not plain minutes is left as it came`() {
        assertEquals("2h 53min", formatRuntime("2h 53min"))
        assertEquals("173", formatRuntime("173"))
        assertEquals("", formatRuntime(""))
        assertEquals("About 2 hours", formatRuntime("About 2 hours"))
        assertEquals("45-50 min", formatRuntime("45-50 min"))
    }

    @Test
    fun `time left uses the same format`() {
        assertEquals("2 h 53 min left", timeLeftLabel(kotlin.time.Duration.ZERO, kotlin.time.Duration.parse("2h53m")))
    }
}
