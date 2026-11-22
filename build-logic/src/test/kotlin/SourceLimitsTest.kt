import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceLimitsTest {
    @Test
    fun `measures a composable with a wrapped signature from fun to its closing brace`() {
        val lines =
            """
            @Preview
            @Composable
            internal fun Hero(
                title: String,
                modifier: Modifier = Modifier,
            ) {
                Text(title, modifier)
            }
            """
                .trimIndent()
                .lines()
        assertEquals(mapOf("Hero" to 6), composableLengths(lines))
    }

    @Test
    fun `skips composables with an expression body`() {
        val lines =
            """
            @Composable
            fun Label() = Text("x")

            fun other() {
            }
            """
                .trimIndent()
                .lines()
        assertEquals(emptyMap<String, Int>(), composableLengths(lines))
    }

    @Test
    fun `reports long files and long composables`() {
        val body = List(MAX_COMPOSABLE_LINES) { "    Text(\"$it\")" }
        val composable = listOf("@Composable", "fun Big() {") + body + "}"
        val violations =
            sourceLimitViolations(mapOf("Big.kt" to composable, "Long.kt" to List(MAX_FILE_LINES + 1) { "" }))
        assertEquals(2, violations.size)
        assertTrue(violations.any { it.startsWith("Big.kt: composable Big") })
        assertTrue(violations.any { it.startsWith("Long.kt has") })
    }
}
