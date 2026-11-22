package codes.afk.velvet.core.data

import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.subtitle
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ChosenStreamTest {
    private fun chosen(videoId: String = "tt1", title: String = "Dune") =
        ChosenStream(
            videoId = videoId,
            title = title,
            stream = stream(url = "https://cdn.example.net/secret-token/movie.mkv"),
            subtitles = listOf(subtitle("eng", url = "https://subs.example.net/secret-subtitle-token.srt")),
            preferredAudioLanguages = listOf("eng"),
            preferredSubtitleLanguages = listOf("eng"),
        )

    @Test
    fun `nothing is chosen at first, as after the process died`() {
        assertNull(ChosenStreamHolder().get("tt1"))
    }

    @Test
    fun `the stream chosen for a video is found again for that video only`() {
        val holder = ChosenStreamHolder()
        val choice = chosen("tt1")

        holder.set(choice)

        assertSame(choice, holder.get("tt1"))
        assertNull(holder.get("tt2"))
    }

    @Test
    fun `a new choice replaces the old one, and the old one is gone`() {
        val holder = ChosenStreamHolder()
        holder.set(chosen("tt1"))
        val next = chosen("tt2")

        holder.set(next)

        assertNull(holder.get("tt1"))
        assertSame(next, holder.get("tt2"))
    }

    @Test
    fun `the choice is kept after it was read, so playing it again and resuming it work`() {
        val holder = ChosenStreamHolder()
        holder.set(chosen())

        holder.get("tt1")

        assertSame(holder.get("tt1"), holder.get("tt1"))
    }

    @Test
    fun `printing a choice shows neither the link nor a subtitle link`() {
        val text = chosen().toString()

        assertFalse(text.contains("secret"))
        assertFalse(text.contains("cdn.example.net"))
        assertFalse(text.contains("subs.example.net"))
    }

    @Test
    fun `the preferred languages are the device's, in both spellings`() {
        assertEquals(listOf("eng", "en"), preferredLanguageCodes(Locale.US))
        assertEquals(listOf("deu", "de"), preferredLanguageCodes(Locale.GERMANY))
    }
}
