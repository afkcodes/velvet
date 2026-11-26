package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAheadPlanTest {
    private val plan = ReadAheadPlan(minPieceBytes = 100, maxPieceBytes = 100)
    private val claim = Claim("k", start = 200, end = 300, length = 1_000, pieceBytes = 100)

    @Test
    fun `a file is cut into pieces from its start, and a first read turns into pieces a whole piece on`() {
        assertEquals(100L, plan.pieceEnd(0, 100))
        assertEquals(300L, plan.pieceEnd(250, 100))
        assertEquals(300L, plan.firstPieceEnd(150))
        assertEquals(200L, plan.firstPieceEnd(0))
    }

    @Test
    fun `a piece is about 4 seconds of the media, from 2 to 32 MiB, and 32 MiB while the rate is unknown`() {
        val sized = ReadAheadPlan()
        val mebibyte = 1_048_576L

        // A 1080p web release at 1.25 MB a second: 5 MB.
        assertEquals(5_000_000L, sized.pieceBytesFor(1_250_000))
        // Sintel's 5.1 file, 310 MB over 12 minutes, is 430 kB a second: 4 s is 1.7 MB, so the smallest piece.
        assertEquals(2 * mebibyte, sized.pieceBytesFor(430_000))
        // A remux at 6.7 MB a second would want 27 MB; at 10 MB a second, the largest piece.
        assertEquals(26_666_664L, sized.pieceBytesFor(6_666_666))
        assertEquals(32 * mebibyte, sized.pieceBytesFor(10_000_000))
        assertEquals(32 * mebibyte, sized.pieceBytesFor(null))
    }

    @Test
    fun `a first read with no size yet turns into pieces of the largest size, and the budget keeps room for one`() {
        val sized = ReadAheadPlan(minPieceBytes = 100, maxPieceBytes = 400)

        assertEquals(800L, sized.firstPieceEnd(150))
        assertEquals(600L, sized.fileBudget(1_000))
    }

    @Test
    fun `the rate is the file's size over its length, else what its tracks measure`() {
        // A 60 GB remux of two and a half hours is about 6.7 MB a second.
        assertEquals(6_666_666L, ReadAheadPlan.bytesPerSecond(60_000_000_000, 9_000_000, 5_000_000))
        assertEquals(625_000L, ReadAheadPlan.bytesPerSecond(60_000_000_000, null, 5_000_000))
        assertNull(ReadAheadPlan.bytesPerSecond(60_000_000_000, null, null))
    }

    @Test
    fun `it reads 20 minutes ahead, within three quarters of the budget, and 400 MB when the rate is unknown`() {
        // A 1080p web release at 1.25 MB a second: 20 minutes is 1.5 GB, inside a 4 GB budget.
        assertEquals(1_500_000_000L, ReadAheadPlan.aheadBytes(1_250_000, 4_000_000_000))
        // A remux at 6.7 MB a second would want 8 GB: 2 GB's three quarters is the most.
        assertEquals(1_500_000_000L, ReadAheadPlan.aheadBytes(6_666_666, 2_000_000_000))
        assertEquals(400_000_000L, ReadAheadPlan.aheadBytes(null, 2_000_000_000))
    }

    @Test
    fun `the next piece is the first after the player's that the cache doesn't hold whole`() {
        val held = setOf(300L, 400L)
        val next =
            plan.nextPiece(claim, position = 250, aheadBytes = 500) { start, length ->
                if (start in held) length else 10
            }
        assertEquals(Piece(500, 600), next)
    }

    @Test
    fun `the next piece is one no other connection fetches`() {
        val fetching = setOf(Piece(300, 400), Piece(500, 600))

        assertEquals(Piece(400, 500), plan.nextPiece(claim, 250, 500, inFlight = fetching) { _, _ -> 0 })
        val all = fetching + Piece(400, 500) + Piece(600, 700) + Piece(700, 800)
        assertNull(plan.nextPiece(claim, 250, 500, inFlight = all) { _, _ -> 0 })
    }

    @Test
    fun `nothing is next once everything up to the window's end is held`() {
        assertNull(plan.nextPiece(claim, position = 250, aheadBytes = 500) { _, length -> length })
    }

    @Test
    fun `the last piece ends with the file`() {
        val near = Claim("k", start = 900, end = 950, length = 960, pieceBytes = 100)
        assertEquals(Piece(950, 960), plan.nextPiece(near, position = 900, aheadBytes = 500) { _, _ -> 0 })
    }

    @Test
    fun `a piece is wanted while it is after the player's and within the window`() {
        assertTrue(plan.wants(Piece(300, 400), claim, position = 250, aheadBytes = 500))
        assertFalse(plan.wants(Piece(300, 400), claim.copy(start = 300, end = 400), 300, 500))
        assertFalse(plan.wants(Piece(800, 900), claim, position = 250, aheadBytes = 500))
        assertFalse(plan.wants(Piece(300, 400), null, position = 250, aheadBytes = 500))
    }

    @Test
    fun `a file may hold its budget less the piece the player writes`() {
        assertEquals(900L, plan.fileBudget(1_000))
    }
}
