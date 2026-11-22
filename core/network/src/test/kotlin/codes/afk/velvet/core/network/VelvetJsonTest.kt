package codes.afk.velvet.core.network

import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Test

@Serializable
private data class Sample(val name: String, val tags: List<String> = emptyList(), val note: String? = null)

class VelvetJsonTest {
    @Test
    fun `ignores unknown keys at any depth`() {
        val sample = velvetJson.decodeFromString<Sample>("""{"name":"a","new":{"x":[1]},"tags":["t"]}""")

        assertEquals(Sample("a", listOf("t")), sample)
    }

    @Test
    fun `uses the default when the server sends null for a non-null field`() {
        val sample = velvetJson.decodeFromString<Sample>("""{"name":"a","tags":null}""")

        assertEquals(Sample("a"), sample)
    }

    @Test
    fun `a missing optional field is null`() {
        assertEquals(null, velvetJson.decodeFromString<Sample>("""{"name":"a"}""").note)
    }
}
