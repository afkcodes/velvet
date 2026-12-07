package codes.afk.velvet.core.ui

import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** A size in gigabytes is written exactly as "%.1f" writes it, without formatting it. */
class FileSizeTest {
    private fun formatted(bytes: Long) = String.format(Locale.ROOT, "%.1f", bytes / 1e9)

    private fun assertWrittenAsFormatted(bytes: Long) =
        assertEquals("$bytes bytes", formatted(bytes), gigabytesOf(bytes))

    @Test
    fun `every halfway size and its neighbours round as formatting rounds them`() {
        // Up to 2 TB every tenth of a gigabyte; then halfway points spread to the limit.
        val random = Random(7)
        val tenths = (10L..20_000L) + List(100_000) { random.nextLong(20_000L, EXACTLY_ROUNDED_BELOW / 100_000_000) }
        for (tenth in tenths) {
            for (off in -2L..2L) assertWrittenAsFormatted(tenth * 100_000_000 + 50_000_000 + off)
            assertWrittenAsFormatted(tenth * 100_000_000)
        }
    }

    @Test
    fun `any size from a gigabyte up is written as formatting writes it`() {
        val random = Random(11)
        repeat(300_000) { assertWrittenAsFormatted(random.nextLong(1_000_000_000L, EXACTLY_ROUNDED_BELOW)) }
        for (bytes in
            listOf(
                1_000_000_000L,
                1_049_999_999L,
                1_050_000_000L,
                9_999_999_999L,
                58_400_000_000L,
                EXACTLY_ROUNDED_BELOW - 1,
                EXACTLY_ROUNDED_BELOW,
                Long.MAX_VALUE,
            )) {
            assertWrittenAsFormatted(bytes)
        }
    }
}
