package codes.afk.velvet.core.addons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which version of a title a release is: its cut and the languages of its sound, as names and descriptions say. */
class ReleaseVersionTest {
    private val english = listOf("eng", "en")

    @Test
    fun `the cut is read from the name, and a name without one is the theatrical cut`() {
        assertEquals(Edition.Unrated, editionOf("Obsession.2026.2160p.WEB-DL.UNRATED.DV.HDR10+.MULTi.FRE.LAT.Atmos"))
        assertEquals(Edition.Extended, editionOf("The.Hobbit.2012.EXTENDED.2160p.UHD.BluRay.REMUX"))
        assertEquals(Edition.DirectorsCut, editionOf("Blade.Runner.1982.Directors.Cut.1080p.BluRay"))
        assertEquals(Edition.DirectorsCut, editionOf("Kingdom of Heaven (2005) Director's Cut 2160p"))
        assertEquals(Edition.Imax, editionOf("Dune.Part.Two.2024.IMAX.2160p.WEB-DL.DV"))
        assertNull(editionOf("Obsession.2025.DV.2160p.WEB.h265-TRB"))
        assertNull(editionOf("Maximum.Overdrive.1986.1080p"))
    }

    @Test
    fun `languages are read from Torrentio's flags, from names and from three-letter codes`() {
        assertEquals(
            setOf("en", "ru"),
            audioLanguagesOf("Obsession (2025) 1080p\n👤 17 💾 11.42 GB ⚙️ Rutor\n🇬🇧 / 🇷🇺"),
        )
        assertEquals(setOf("en", "it"), audioLanguagesOf("Obsession.2025.4K.HDR.DV.2160p.WEBDL Ita Eng x265-NAHOM"))
        assertEquals(setOf("fr", "de"), audioLanguagesOf("Film.2024.1080p.FRE.GER.BluRay"))
        assertEquals(setOf("es"), audioLanguagesOf("Obsession (2025) [4k 2160p] Spanish"))
        assertEquals(emptySet<String>(), audioLanguagesOf("Obsession.2025.DV.2160p.WEB.h265-TRB"))
    }

    @Test
    fun `a three-letter code that is also a word is never read as a language`() {
        assertEquals(emptySet<String>(), audioLanguagesOf("Dan.in.Real.Life.2007.1080p"))
        assertEquals(emptySet<String>(), audioLanguagesOf("La.Fin.Absolue.du.Monde.2024.1080p"))
    }

    @Test
    fun `a release lacks the viewer's language only when it names others and not theirs`() {
        assertTrue(lacksLanguage("Film.2024.2160p.WEB-DL.DV.ITA\n🇮🇹", english))
        assertFalse(lacksLanguage("Film.2024.2160p.WEB-DL.DV\n🇬🇧 / 🇮🇹", english))
        assertFalse(lacksLanguage("Film.2024.2160p.WEB-DL.DV", english))
        assertFalse(lacksLanguage("Film.2024.2160p.WEB-DL.DV.ITA", emptyList()))
    }

    @Test
    fun `a release with more languages than it lists lacks nothing`() {
        assertFalse(lacksLanguage("Obsession.2026.2160p.WEB-DL.UNRATED.DV.MULTi.FRE.LAT\n🇪🇸 / 🇫🇷", english))
        assertFalse(lacksLanguage("Obsessão 2026 WEB-DL 2160p x265 DV HDR10 DUAL 5.1\nDual Audio / 🇵🇹", english))
    }
}
