package codes.afk.velvet.core.designsystem.icon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PhosphorIconTest {
    @Test
    fun everyIconHasBothWeightsInTheGeneratedData() {
        PhosphorIcon.entries.forEach { icon ->
            assertTrue("${icon.name} regular", PhosphorRegularPaths[icon.phosphorName].orEmpty().isNotEmpty())
            assertTrue("${icon.name} fill", PhosphorFillPaths[icon.phosphorName].orEmpty().isNotEmpty())
        }
    }

    @Test
    fun theGeneratedDataHoldsExactlyTheIconsTheEnumNames() {
        val names = PhosphorIcon.entries.map { it.phosphorName }.toSet()
        assertEquals("regular", names, PhosphorRegularPaths.keys)
        assertEquals("fill", names, PhosphorFillPaths.keys)
    }

    @Test
    fun everyIconBuildsAnOutlineAndADifferentFill() {
        PhosphorIcon.entries.forEach { icon ->
            assertNotNull(icon.outline.root)
            assertNotEquals("${icon.name} outline and fill are the same drawing", icon.outline, icon.fill)
        }
    }

    @Test
    fun theVectorsAreBuiltOnceAndCached() {
        PhosphorIcon.entries.forEach { icon ->
            assertSame(icon.outline, icon.outline)
            assertSame(icon.fill, icon.fill)
        }
    }

    @Test
    fun outlineAtRestAndFillWhenActive() {
        assertSame(PhosphorIcon.Plus.outline, PhosphorIcon.Plus.vector(active = false))
        assertSame(PhosphorIcon.Plus.fill, PhosphorIcon.Plus.vector(active = true))
    }

    @Test
    fun transportAndStatusIconsAreAlwaysFill() {
        val solid = PhosphorIcon.entries.filter { it.alwaysFill }
        assertEquals(
            setOf("Play", "Pause", "Next", "SeekBack", "SeekForward", "Wifi", "Battery"),
            solid.map { it.name }.toSet(),
        )
        solid.forEach { icon ->
            assertSame(icon.fill, icon.vector(active = false))
            assertSame(icon.fill, icon.vector(active = true))
        }
    }

    @Test
    fun theIconSetIsTheOneThePrototypeUses() {
        assertEquals(36, PhosphorIcon.entries.size)
        assertEquals(PhosphorIcon.entries.size, PhosphorIcon.entries.map { it.phosphorName }.toSet().size)
    }
}
