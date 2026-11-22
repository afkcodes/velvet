package codes.afk.velvet.core.designsystem.icon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PhosphorIconTest {
    @Test
    fun everyIconHasItsSolidDrawingInTheGeneratedData() {
        PhosphorIcon.entries.forEach { icon ->
            assertTrue("${icon.name} fill", PhosphorFillPaths[icon.phosphorName].orEmpty().isNotEmpty())
        }
    }

    @Test
    fun theGeneratedDataHoldsExactlyTheIconsTheEnumNames() {
        assertEquals(PhosphorIcon.entries.map { it.phosphorName }.toSet(), PhosphorFillPaths.keys)
    }

    @Test
    fun everyIconBuildsOnceAndIsCached() {
        PhosphorIcon.entries.forEach { icon ->
            assertNotNull(icon.vector.root)
            assertSame(icon.vector, icon.vector)
        }
    }

    @Test
    fun theIconSetHasNoDuplicates() {
        assertEquals(42, PhosphorIcon.entries.size)
        assertEquals(PhosphorIcon.entries.size, PhosphorIcon.entries.map { it.phosphorName }.toSet().size)
    }
}
