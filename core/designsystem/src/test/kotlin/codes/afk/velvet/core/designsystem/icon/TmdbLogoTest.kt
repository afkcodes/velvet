package codes.afk.velvet.core.designsystem.icon

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

/** TMDB's terms ask for its logo unmodified. */
class TmdbLogoTest {
    @Test
    fun `the logo's shape is the one TMDB published`() {
        val digest = MessageDigest.getInstance("SHA-256").digest(TMDB_LOGO_PATH.encodeToByteArray())

        assertEquals(
            "2e6a0ac342e4433efb60b7df613ec6fdcc6705a2c3e088a92be31bb20d6e9f98",
            digest.joinToString("") { "%02x".format(it) },
        )
    }
}
