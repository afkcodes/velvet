package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ContentTypeTest {
    @Test
    fun `known types use the protocol names`() {
        assertEquals("movie", ContentType.Movie.value)
        assertEquals("series", ContentType.Series.value)
    }

    @Test
    fun `an add-on may declare a type we have no constant for`() {
        assertEquals(ContentType("anime"), ContentType("anime"))
        assertNotEquals(ContentType.Movie, ContentType("anime"))
    }
}
