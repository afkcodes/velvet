package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.model.PreferredQuality
import org.junit.Assert.assertEquals
import org.junit.Test

class QualityChoicesTest {
    @Test
    fun `the choices are best available, 4K, 1080p and 720p, in that order`() {
        assertEquals(
            listOf(PreferredQuality.Best, PreferredQuality.Uhd, PreferredQuality.FullHd, PreferredQuality.Hd),
            qualityChoices(PreferredQuality.Best).map { it.quality },
        )
    }

    @Test
    fun `only the chosen one is ticked, and only best available is the default`() {
        val choices = qualityChoices(PreferredQuality.Uhd)

        assertEquals(listOf(false, true, false, false), choices.map { it.isSelected })
        assertEquals(listOf(true, false, false, false), choices.map { it.isDefault })
    }

    @Test
    fun `every quality of the preferences is offered, so a stored choice always shows`() {
        assertEquals(PreferredQuality.entries.toSet(), qualityChoices(PreferredQuality.Best).map { it.quality }.toSet())
    }

    @Test
    fun `every choice has its own name and its own meaning`() {
        val choices = qualityChoices(PreferredQuality.Best)

        assertEquals(4, choices.map { it.label }.toSet().size)
        assertEquals(4, choices.map { it.meaning }.toSet().size)
    }
}
