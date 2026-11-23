package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.vector.PathParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RemixIconTest {
    @Test
    fun everyIconHasRestAndActivePathsThatParse() {
        RemixIcon.entries.forEach { icon ->
            listOf(icon.restName, icon.activeName).forEach { symbol ->
                val path = RemixPaths[symbol].orEmpty()
                assertTrue("${icon.name}: $symbol has path data", path.isNotEmpty())
                assertTrue("${icon.name}: $symbol parses", PathParser().parsePathString(path).toNodes().isNotEmpty())
            }
        }
    }

    @Test
    fun theRestGlyphIsTheLineAndTheActiveOneTheFillUnlessNamed() {
        RemixIcon.entries.forEach { icon ->
            assertEquals("${icon.remixName}-line", icon.restName)
            if (icon != RemixIcon.Search) assertEquals("${icon.remixName}-fill", icon.activeName)
        }
    }

    @Test
    fun activeSearchIsVelvetsBolderSearchLineBecauseRemixSearchFillsAreBlobs() {
        assertEquals("search-line", RemixIcon.Search.restName)
        assertEquals("drawn from the line at rest", "search-line", RemixIcon.Search.activeName)
        assertEquals("velvet-search-bold", RemixIcon.Search.activeVector.name)
        assertEquals(1.35f, WEIGHT, 0f)
    }

    @Test
    fun theGeneratedDataHoldsExactlyTheSymbolsTheEnumNames() {
        assertEquals(RemixIcon.entries.flatMap { listOf(it.restName, it.activeName) }.toSet(), RemixPaths.keys)
    }

    @Test
    fun everyGlyphIsBuiltOnceAndCached() {
        RemixIcon.entries.forEach { icon ->
            assertEquals(icon.restName, icon.restVector.name)
            // The active Search is Velvet's own glyph, checked on its own below.
            if (icon != RemixIcon.Search) assertEquals(icon.activeName, icon.activeVector.name)
            assertSame(icon.restVector, icon.restVector)
            assertSame(icon.activeVector, icon.activeVector)
        }
    }

    @Test
    fun anIconIsItsRestGlyphAtRestAndItsActiveGlyphWhenActive() {
        assertSame(RemixIcon.Home.restVector, RemixIcon.Home.vector(active = false))
        assertSame(RemixIcon.Home.activeVector, RemixIcon.Home.vector(active = true))
    }

    @Test
    fun transportIconsAndMarksAreSolidAndAlwaysDrawTheirFill() {
        val solid = RemixIcon.entries.filter { it.solid }
        assertEquals(
            setOf("Play", "Pause", "SeekBack", "SeekForward", "Star", "Bolt", "Watched"),
            solid.map { it.name }.toSet(),
        )
        solid.forEach { icon ->
            assertSame(icon.activeVector, icon.vector(active = false))
            assertSame(icon.activeVector, icon.vector(active = true))
        }
    }

    @Test
    fun theHomeIconsAreTheOnesTheOwnerChose() {
        val chosen =
            mapOf(
                RemixIcon.Home to "home-5",
                RemixIcon.Search to "search",
                RemixIcon.Settings to "settings-3",
                RemixIcon.Library to "bookmark",
                RemixIcon.Info to "information",
                RemixIcon.Plus to "add",
                RemixIcon.Check to "check",
                RemixIcon.Play to "play",
                RemixIcon.ChevronRight to "arrow-right-s",
            )
        chosen.forEach { (icon, name) -> assertEquals(icon.name, name, icon.remixName) }
    }

    @Test
    fun theIconSetHasNoDuplicates() {
        assertEquals(RemixIcon.entries.size, RemixIcon.entries.map { it.remixName }.toSet().size)
    }
}
