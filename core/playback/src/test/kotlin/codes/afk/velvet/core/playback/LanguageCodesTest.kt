package codes.afk.velvet.core.playback

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageCodesTest {
    @Test
    fun `two letter and three letter codes meet at ISO 639-2`() {
        assertEquals("eng", LanguageCodes.normalize("en"))
        assertEquals("eng", LanguageCodes.normalize("eng"))
        assertEquals("eng", LanguageCodes.normalize("EN"))
        assertEquals("spa", LanguageCodes.normalize("es"))
    }

    @Test
    fun `region and script subtags are dropped`() {
        assertEquals("por", LanguageCodes.normalize("pt-BR"))
        assertEquals("zho", LanguageCodes.normalize("zh_Hans"))
    }

    @Test
    fun `bibliographic codes become the terminologic ones`() {
        assertEquals("fra", LanguageCodes.normalize("fre"))
        assertEquals("deu", LanguageCodes.normalize("ger"))
        assertEquals("zho", LanguageCodes.normalize("chi"))
        assertEquals("nld", LanguageCodes.normalize("dut"))
        assertEquals(LanguageCodes.normalize("fr"), LanguageCodes.normalize("fre"))
    }

    @Test
    fun `undetermined languages have no code`() {
        assertNull(LanguageCodes.normalize(null))
        assertNull(LanguageCodes.normalize(""))
        assertNull(LanguageCodes.normalize("und"))
        assertNull(LanguageCodes.normalize("zxx"))
        assertNull(LanguageCodes.normalize("mul"))
    }

    @Test
    fun `an unknown code is kept as given`() {
        assertEquals("tlh", LanguageCodes.normalize("tlh"))
    }

    @Test
    fun `display names come from either code length`() {
        assertEquals("English", LanguageCodes.displayName("eng", Locale.ENGLISH))
        assertEquals("English", LanguageCodes.displayName("en", Locale.ENGLISH))
        assertEquals("French", LanguageCodes.displayName("fre", Locale.ENGLISH))
        assertEquals("Japanese", LanguageCodes.displayName("jpn", Locale.ENGLISH))
        assertEquals("Anglais", LanguageCodes.displayName("eng", Locale.FRENCH))
    }

    @Test
    fun `no display name for undetermined languages`() {
        assertNull(LanguageCodes.displayName(null, Locale.ENGLISH))
        assertNull(LanguageCodes.displayName("und", Locale.ENGLISH))
    }
}
