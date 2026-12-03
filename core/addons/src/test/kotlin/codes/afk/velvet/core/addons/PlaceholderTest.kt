package codes.afk.velvet.core.addons

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MB = 1_000_000L
private const val GB = 1_000_000_000L

/** Which opened files are placeholder clips ("not available", "downloading"), and which are the real video. */
class PlaceholderTest {
    private val film = SaidLength.Film(2.hours)
    private val unknownFilm = SaidLength.Film(null)
    private val episode = SaidLength.Episode(45.minutes)

    private fun placeholder(duration: Duration, size: Long?, stated: Long?, said: SaidLength) =
        isPlaceholder(OpenedFile(duration, size), stated, said)

    @Test
    fun `a 30 s clip claiming 8 GB is a placeholder, for a film with or without a runtime and for an episode`() {
        listOf(film, unknownFilm, episode).forEach { said ->
            assertTrue("$said", placeholder(30.seconds, 5 * MB, 8 * GB, said))
        }
    }

    @Test
    fun `a 2 min clip with no stated size is a placeholder for a film of 2 h, whether its own size is known or not`() {
        assertTrue(placeholder(2.minutes, 12 * MB, null, film))
        assertTrue(placeholder(2.minutes, null, null, film))
        assertTrue(placeholder(2.minutes, null, 8 * GB, film))
    }

    @Test
    fun `a 2 min clip is a placeholder for an episode of 22 min when its size gives it away too`() {
        assertTrue(placeholder(2.minutes, 12 * MB, GB, SaidLength.Episode(22.minutes)))
    }

    @Test
    fun `the real file is never a placeholder`() {
        assertFalse(placeholder(2.hours, 8 * GB, 8 * GB, film))
        assertFalse(placeholder(45.minutes, 2 * GB, 2 * GB, episode))
        assertFalse(placeholder(45.minutes, null, null, episode))
    }

    @Test
    fun `a real short film of 5 min is not a placeholder, whatever is known of its size`() {
        val short = SaidLength.Film(5.minutes)

        assertFalse(placeholder(5.minutes, 80 * MB, 80 * MB, short))
        assertFalse(placeholder(5.minutes, 80 * MB, null, short))
        assertFalse(placeholder(5.minutes, 80 * MB, 20 * GB, short))
        assertFalse(placeholder(2.minutes, 30 * MB, 20 * GB, SaidLength.Film(2.minutes)))
    }

    @Test
    fun `a size near the stated one is the real file, whatever its length`() {
        assertFalse(placeholder(30.seconds, 8 * GB, 8 * GB, film))
        assertFalse(placeholder(2.minutes, 40 * MB, 40 * MB, film))
        // 37.5 MiB stated as 40 MB, as add-ons mix the two.
        assertFalse(placeholder(2.minutes, 38 * MB, 40 * MB, film))
        assertFalse(placeholder(2.minutes, 60 * MB, 40 * MB, episode))
    }

    @Test
    fun `a short special of a series whose typical runtime is 45 min is not a placeholder`() {
        assertFalse(placeholder(2.minutes, 60 * MB, 60 * MB, SaidLength.Unsaid))
        assertFalse(placeholder(2.minutes, 60 * MB, null, SaidLength.Unsaid))
        assertFalse(placeholder(2.minutes, 60 * MB, 40 * GB, SaidLength.Unsaid))
        assertFalse(placeholder(30.seconds, 5 * MB, 8 * GB, SaidLength.Unsaid))
    }

    @Test
    fun `an episode out of a season pack whose stated size is the whole pack is not a placeholder`() {
        assertFalse(placeholder(45.minutes, 4 * GB, 40 * GB, episode))
        assertFalse(placeholder(45.minutes, 500 * MB, 500 * GB, episode))
        // A short episode of a series of 45 minutes: 11 minutes is no clip.
        assertFalse(placeholder(11.minutes, 200 * MB, 40 * GB, episode))
    }

    @Test
    fun `an episode's typical runtime is not enough alone`() {
        assertFalse(placeholder(30.seconds, 5 * MB, null, episode))
        assertFalse(placeholder(30.seconds, null, 8 * GB, episode))
        assertFalse(placeholder(30.seconds, null, null, episode))
    }

    @Test
    fun `an episode's sizes are not enough alone, as its series' length may not be known`() {
        assertFalse(placeholder(30.seconds, 5 * MB, 8 * GB, SaidLength.Episode(null)))
        // Episodes of 3 minutes, out of a pack.
        assertFalse(placeholder(3.minutes, 60 * MB, 2 * GB, SaidLength.Episode(3.minutes)))
    }

    @Test
    fun `with no runtime a film's clip is told only by its sizes, and only when it is a minute at most`() {
        assertFalse(placeholder(30.seconds, 5 * MB, null, unknownFilm))
        assertFalse(placeholder(30.seconds, null, 8 * GB, unknownFilm))
        assertFalse(placeholder(2.minutes, 12 * MB, 8 * GB, unknownFilm))
    }

    @Test
    fun `a large file whose length is misread is not a placeholder`() {
        assertFalse(placeholder(40.seconds, 12 * GB, null, film))
        assertFalse(placeholder(40.seconds, 12 * GB, 200 * GB, episode))
    }

    @Test
    fun `a film in parts, a shorter cut and anything over three minutes are not placeholders`() {
        assertFalse(placeholder(55.minutes, GB, null, film))
        assertFalse(placeholder(1.hours, GB, null, film))
        assertFalse(placeholder(4.minutes, 20 * MB, 8 * GB, film))
    }

    @Test
    fun `a file of a few kilobytes is a clip whatever the video, as AIOStreams' own are two minutes long`() {
        // AIOStreams, StremThru, MediaFusion, Comet and Torrentio, measured: 8 to 120 s, 12 to 434 KB.
        listOf(120.seconds to 29_947L, 30.seconds to 18_847L, 30.seconds to 155_660L, 8.seconds to 433_923L).forEach {
            (length, size) ->
            listOf(film, unknownFilm, episode, SaidLength.Episode(11.minutes), SaidLength.Episode(null)).forEach { said
                ->
                assertTrue("$length $said", placeholder(length, size, 8 * GB, said))
                assertTrue("$length $said", placeholder(length, size, null, said))
            }
            assertTrue(placeholder(length, size, null, SaidLength.Unsaid))
        }
    }

    @Test
    fun `a few megabytes are no film or episode of ten minutes or more, with or without a stated size`() {
        // StreamFusion's clip, the largest measured.
        assertTrue(placeholder(10.seconds, 2_242_327, null, episode))
        assertTrue(placeholder(10.seconds, 2_242_327, null, SaidLength.Episode(11.minutes)))
        assertTrue(placeholder(2.minutes, 3 * MB, null, SaidLength.Film(10.minutes)))
        assertFalse(placeholder(2.minutes, 3 * MB, null, SaidLength.Episode(5.minutes)))
        assertFalse(placeholder(2.minutes, 3 * MB, null, SaidLength.Unsaid))
        assertFalse(placeholder(2.minutes, 5 * MB, null, episode))
    }

    @Test
    fun `a small file whose size is the stated one is the release itself`() {
        assertFalse(placeholder(30.seconds, 400_000, 400_000, episode))
        assertFalse(placeholder(2.minutes, 3 * MB, 3 * MB, film))
    }

    @Test
    fun `a file whose server says no size or an empty one is not told by it`() {
        assertFalse(placeholder(30.seconds, null, null, SaidLength.Unsaid))
        assertFalse(placeholder(30.seconds, 0, null, SaidLength.Unsaid))
    }

    @Test
    fun `an hour of something tiny is not a clip`() {
        assertFalse(placeholder(1.hours, 400_000, 8 * GB, film))
    }
}
