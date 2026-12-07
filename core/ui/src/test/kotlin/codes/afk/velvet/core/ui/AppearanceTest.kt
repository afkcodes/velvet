package codes.afk.velvet.core.ui

import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.PaperChoice
import org.junit.Assert.assertEquals
import org.junit.Test

/** The viewer's choice and what the design system draws are the same papers and accents, in the picker's order. */
class AppearanceTest {
    @Test
    fun everyPaperChoiceIsTheDesignSystemsPaperOfTheSameName() {
        assertEquals(Paper.entries.toList(), PaperChoice.entries.map { it.paper })
        PaperChoice.entries.forEach { assertEquals(it.name, it.paper.name) }
    }

    @Test
    fun everyAccentChoiceIsTheDesignSystemsAccentOfTheSameNameInTheSameOrder() {
        assertEquals(Accent.entries.toList(), AccentChoice.entries.map { it.accent })
        AccentChoice.entries.forEach { assertEquals(it.name, it.accent.name) }
    }
}
