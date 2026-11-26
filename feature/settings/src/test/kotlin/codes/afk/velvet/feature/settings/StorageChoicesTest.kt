package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.model.StorageBufferSize
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageChoicesTest {
    @Test
    fun `the sizes are 1, 2 and 4 GB, smallest first, every one the preferences hold`() {
        assertEquals(StorageBufferSize.entries, storageChoices(StorageBufferSize.Two).map { it.size })
        assertEquals(listOf(1, 2, 4), storageChoices(StorageBufferSize.Two).map { it.size.gigabytes })
    }

    @Test
    fun `only the chosen one is ticked, and 2 GB is the default`() {
        val choices = storageChoices(StorageBufferSize.Four)

        assertEquals(listOf(false, false, true), choices.map { it.isSelected })
        assertEquals(listOf(false, true, false), choices.map { it.isDefault })
    }

    @Test
    fun `every size says what it keeps ahead in its own words`() {
        assertEquals(3, storageChoices(StorageBufferSize.Two).map { it.meaning }.toSet().size)
    }
}
