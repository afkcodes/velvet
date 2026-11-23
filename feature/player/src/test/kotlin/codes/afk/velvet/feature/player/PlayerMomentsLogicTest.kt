package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.EpisodeInfo
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.watchProgress
import java.time.Instant
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The pure rules behind the player's moments. */
internal class PlayerMomentsLogicTest {
    private val duration = 49 * 60_000L
    private val now = Instant.parse("2026-11-23T10:00:00Z")

    // --- credits ----------------------------------------------------------------------------------------------------

    @Test
    fun `the credits start at the last chapter named like credits`() {
        val chapters =
            listOf(Chapter("Opening Credits", 0), Chapter("Story", 90_000), Chapter("End Credits", 2_800_000))

        assertEquals(2_800_000L, creditsStartMs(chapters, duration, hintMs = null))
    }

    @Test
    fun `an opening credits chapter in the first half is not the end credits`() {
        assertEquals(duration - 40_000, creditsStartMs(listOf(Chapter("Credits", 1_000)), duration, hintMs = null))
    }

    @Test
    fun `without chapters the credits are the last forty seconds`() {
        assertEquals(duration - 40_000, creditsStartMs(emptyList(), duration, hintMs = null))
    }

    @Test
    fun `the add-on's hint wins over the chapters`() {
        val chapters = listOf(Chapter("Credits", 2_800_000))

        assertEquals(2_700_000L, creditsStartMs(chapters, duration, hintMs = 2_700_000))
    }

    @Test
    fun `a hint outside the video is ignored, and the credits never start before the middle`() {
        assertEquals(duration - 40_000, creditsStartMs(emptyList(), duration, hintMs = duration + 5))
        assertEquals(30_000L, creditsStartMs(emptyList(), 60_000, hintMs = null))
    }

    // --- next episode ---------------------------------------------------------------------------------------------

    private fun episode(season: Int, number: Int, released: Instant? = null) =
        Video("tt5:$season:$number", "E$number", season, number, released, null, null)

    private val videos = listOf(episode(1, 1), episode(1, 2), episode(2, 1), episode(0, 1))

    @Test
    fun `the next episode is the next of the season, then the first of the next season`() {
        assertEquals("tt5:1:2", nextEpisodeOf(videos, "tt5:1:1", now)?.id)
        assertEquals("tt5:2:1", nextEpisodeOf(videos, "tt5:1:2", now)?.id)
    }

    @Test
    fun `the last episode and specials have no next, and neither has a film`() {
        assertNull(nextEpisodeOf(videos, "tt5:2:1", now))
        assertNull(nextEpisodeOf(videos, "tt5:0:1", now))
        assertNull(nextEpisodeOf(emptyList(), "tt1", now))
    }

    @Test
    fun `an episode that is not out yet is not offered`() {
        val unreleased = listOf(episode(1, 1), episode(1, 2, released = now.plusSeconds(3_600)))

        assertNull(nextEpisodeOf(unreleased, "tt5:1:1", now))
    }

    // --- episodes list --------------------------------------------------------------------------------------------

    @Test
    fun `the list tells watched, in progress, playing and unwatched apart`() {
        val saved =
            listOf(
                    watchProgress("tt5:1:1", position = 48.minutes, duration = 49.minutes),
                    watchProgress("tt5:1:2", position = 18.minutes, duration = 49.minutes),
                    watchProgress("tt5:1:3", position = 10.minutes, duration = 40.minutes),
                )
                .associateBy { it.videoId }
        val season = (1..4).map { episode(1, it) } + episode(2, 1)

        val ui = episodesUi(season, season = 1, playingId = "tt5:1:3", progress = saved, runtime = "49 min")

        assertEquals(listOf(1, 2), ui.seasons)
        assertEquals(
            listOf(EpisodeState.Watched, EpisodeState.InProgress, EpisodeState.Playing, EpisodeState.Unwatched),
            ui.rows.map { it.state },
        )
        assertEquals(listOf("49 min", "31 min left", "Playing · 30 min left", "49 min"), ui.rows.map { it.meta })
        assertEquals(1f, ui.rows[0].fraction, 0f)
    }

    // --- failures -------------------------------------------------------------------------------------------------

    @Test
    fun `a refused link is told apart by the status the server answered`() {
        assertEquals(FailureKind.LinkExpired, PlaybackError.SourceUnavailable(403).toKind())
        assertEquals(FailureKind.LinkExpired, PlaybackError.SourceUnavailable(410).toKind())
        assertEquals(FailureKind.FileMissing, PlaybackError.SourceUnavailable(404).toKind())
        assertEquals(FailureKind.SourceUnavailable, PlaybackError.SourceUnavailable(null).toKind())
        assertEquals(FailureKind.UnsupportedFormat, PlaybackError.UnsupportedFormat.toKind())
    }

    @Test
    fun `each failure is one plain sentence, naming who said so, with the next release when there is one`() {
        assertEquals(
            "RealDebrid says the link has expired. The next best release is ready.",
            failureMessage(FailureKind.LinkExpired, "RealDebrid", hasNext = true),
        )
        assertEquals(
            "RealDebrid no longer has this file.",
            failureMessage(FailureKind.FileMissing, "RealDebrid", false),
        )
        assertEquals("The link has expired.", failureMessage(FailureKind.LinkExpired, null, false))
        assertEquals(
            "This device can't play this format.",
            failureMessage(FailureKind.UnsupportedFormat, "TorBox", false),
        )
        assertEquals(
            "The connection dropped and Velvet could not get it back.",
            failureMessage(FailureKind.Network, null, false),
        )
    }

    // --- releases -------------------------------------------------------------------------------------------------

    @Test
    fun `a release is its badges and the service it plays from`() {
        val details =
            searchResult().copy(service = "realdebrid", visualTags = listOf("DV"), audioTags = listOf("Atmos"))
        val release = releaseOf(addon("AIOStreams"), 0, stream(name = "Severance 2160p"), details)

        val ui = releaseUiOf(release)

        assertEquals(listOf("4K", "Dolby Vision", "Atmos"), ui.badges)
        assertEquals("RealDebrid", ui.source)
    }

    @Test
    fun `without a service the add-on is the source`() {
        assertEquals("Torrentio", sourceOf(releaseOf(addon("Torrentio"), 0, stream(), null)))
        assertNull(sourceOf(null))
    }

    // --- labels ---------------------------------------------------------------------------------------------------

    @Test
    fun `the delays move in ten millisecond steps, are signed and stop at five seconds`() {
        assertEquals(120, delayAfter(100, 2))
        assertEquals(-5_000, delayAfter(-4_990, -5))
        assertEquals("+120 ms", delayLabel(120))
        assertEquals("0 ms", delayLabel(0))
        assertEquals("−40 ms", delayLabel(-40))
    }

    @Test
    fun `speeds read as the mock writes them`() {
        assertEquals(listOf("0.5×", "0.75×", "1×", "1.25×", "1.5×", "2×"), SPEEDS.map(::speedLabel))
    }

    @Test
    fun `the resume line counts whole minutes`() {
        assertEquals("You stopped 18 minutes in.", stoppedLabel(18 * 60_000L + 12_000))
        assertEquals("You stopped 1 minute in.", stoppedLabel(75_000))
        assertEquals("You stopped less than a minute in.", stoppedLabel(30_000))
        assertEquals("You stopped 1 h 5 min in.", stoppedLabel(65 * 60_000L))
    }

    @Test
    fun `an episode is named as the start screen says it`() {
        assertEquals("S2, E3 · Who Is Alive?", episodeWhat(EpisodeInfo(2, 3, "Who Is Alive?")))
        assertEquals("S2, E3", episodeWhat(EpisodeInfo(2, 3, null)))
    }
}
