package codes.afk.velvet.core.addons.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonSpansTest {
    private fun JsonSpans.valueOf(json: String, key: String): String? = member(json, 0, key)?.let(json::substring)

    @Test
    fun `finds a member's value of any kind, around whitespace`() {
        val json = """ { "a" : 1 , "b":"two", "c": {"d":[1,{"e":"}"}]}, "f":[ ], "g":null,"h":-3.5e2 } """
        val start = json.indexOf('{')

        assertEquals("1", JsonSpans.member(json, start, "a")?.let(json::substring))
        assertEquals("\"two\"", JsonSpans.member(json, start, "b")?.let(json::substring))
        assertEquals("""{"d":[1,{"e":"}"}]}""", JsonSpans.member(json, start, "c")?.let(json::substring))
        assertEquals("[ ]", JsonSpans.member(json, start, "f")?.let(json::substring))
        assertEquals("null", JsonSpans.member(json, start, "g")?.let(json::substring))
        assertEquals("-3.5e2", JsonSpans.member(json, start, "h")?.let(json::substring))
        assertNull(JsonSpans.member(json, start, "d"))
    }

    @Test
    fun `quotes, back-slashes and brackets inside strings are text`() {
        val json = """{"a":"x\"y\\","b":"]}{[","c":true}"""

        assertEquals("\"x\\\"y\\\\\"", JsonSpans.valueOf(json, "a"))
        assertEquals("\"]}{[\"", JsonSpans.valueOf(json, "b"))
        assertEquals("true", JsonSpans.valueOf(json, "c"))
    }

    @Test
    fun `only keys count as members, not text that looks like one`() {
        assertNull(JsonSpans.valueOf("""{"a":"\"b\":1"}""", "b"))
        assertNull(JsonSpans.valueOf("""{"a":{"b":1}}""", "b"))
    }

    @Test
    fun `steps over the elements of an array`() {
        val json = """[ 1, "two" ,{"three":[3]}, [4] ,null]"""
        val elements = mutableListOf<String>()
        JsonSpans.forEachElement(json, 0) { start, end ->
            elements += json.substring(start, end)
            true
        }

        assertEquals(listOf("1", "\"two\"", """{"three":[3]}""", "[4]", "null"), elements)
    }

    @Test
    fun `an empty object or array has nothing in it`() {
        var seen = 0
        JsonSpans.forEachMember("{ }", 0) { _, _, _, _ -> (++seen > 0) }
        JsonSpans.forEachElement("[ ]", 0) { _, _ -> (++seen > 0) }

        assertEquals(0, seen)
    }

    @Test
    fun `text that ends early stops the stepping`() {
        assertNull(JsonSpans.valueOf("""{"a":"open""", "a"))
        assertNull(JsonSpans.valueOf("""{"a":[1,2""", "a"))
        assertEquals(-1, JsonSpans.valueEnd("""{"a":1""", 0))
        assertEquals(-1, JsonSpans.valueEnd("", 0))
    }

    @Test
    fun `reads whole numbers only`() {
        fun int(text: String) = jsonIntAt(text, text.indices)

        assertEquals(12, int("12"))
        assertEquals(-3, int("-3"))
        assertNull(int("1.5"))
        assertNull(int("\"2\""))
        assertNull(int("-"))
        assertNull(int("12345678901"))
    }

    @Test
    fun `tells a string's text apart from another's`() {
        val json = """["tt1:1:2","tt1:1:22",3]"""

        assertTrue(isJsonString(json, 1..9, "tt1:1:2"))
        assertFalse(isJsonString(json, 11..20, "tt1:1:2"))
        assertFalse(isJsonString(json, 22..22, "3"))
    }
}
