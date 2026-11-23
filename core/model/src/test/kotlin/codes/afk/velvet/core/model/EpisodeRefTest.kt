package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeRefTest {
    @Test
    fun `an episode id names its season and number`() {
        assertEquals(EpisodeRef(2, 3), EpisodeRef.of("tt11280740:2:3"))
    }

    @Test
    fun `a movie id or a broken one names no episode`() {
        assertNull(EpisodeRef.of("tt1160419"))
        assertNull(EpisodeRef.of("tt1:x:3"))
        assertNull(EpisodeRef.of("tt1:2"))
    }

    @Test
    fun `episodes order by season, then number`() {
        assertTrue(EpisodeRef(1, 9) < EpisodeRef(2, 1))
        assertTrue(EpisodeRef(2, 2) > EpisodeRef(2, 1))
    }
}
