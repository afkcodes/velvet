import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleGraphTest {
    private fun violations(
        module: String,
        production: Set<String> = emptySet(),
        test: Set<String> = emptySet(),
        external: Set<String> = emptySet(),
        isAndroid: Boolean = false,
    ) = moduleGraphViolations(module, isAndroid, production, test, external)

    @Test
    fun `allowed core dependencies pass`() {
        assertEquals(emptyList<String>(), violations(":core:addons", setOf(":core:network", ":core:model")))
    }

    @Test
    fun `a module pointing at itself is not a dependency`() {
        assertEquals(emptyList<String>(), violations(":core:model", test = setOf(":core:model")))
    }

    @Test
    fun `storage modules may depend on core common`() {
        assertEquals(emptyList<String>(), violations(":core:datastore", setOf(":core:model", ":core:common")))
        assertEquals(emptyList<String>(), violations(":core:database", setOf(":core:model", ":core:common")))
    }

    @Test
    fun `a core module depending on something the architecture does not allow fails`() {
        assertEquals(1, violations(":core:model", setOf(":core:common")).size)
    }

    @Test
    fun `a core module missing from the graph fails`() {
        assertTrue(violations(":core:unknown").single().contains("not in the module graph"))
    }

    @Test
    fun `features never depend on each other`() {
        assertEquals(1, violations(":feature:home", setOf(":feature:detail", ":core:ui")).size)
    }

    @Test
    fun `core testing is allowed only in test configurations`() {
        assertEquals(emptyList<String>(), violations(":feature:home", test = setOf(":core:testing")))
        assertEquals(1, violations(":feature:home", production = setOf(":core:testing")).size)
    }

    @Test
    fun `only playback may use Media3`() {
        assertEquals(emptyList<String>(), violations(":core:playback", external = setOf("androidx.media3")))
        assertEquals(1, violations(":feature:player", external = setOf("androidx.media3")).size)
    }

    @Test
    fun `only playback may use the native player modules`() {
        val native = setOf("codes.afk.velvet.thirdparty")
        assertEquals(emptyList<String>(), violations(":core:playback", external = native))
        assertEquals(1, violations(":feature:player", external = native).size)
    }

    @Test
    fun `pure JVM modules may not apply Android`() {
        assertEquals(1, violations(":core:addons", isAndroid = true).size)
    }
}
