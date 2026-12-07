package codes.afk.velvet.core.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.VideoUnderWay
import codes.afk.velvet.core.model.WatchedTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The card menu's rows and head line, worded and drawn as `m-sheet.html` has them. */
@RunWith(RobolectricTestRunner::class)
class CardMenuRowsTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    private fun rows(menu: CardMenu) = cardMenuRows(menu, resources)

    @Test
    fun `an episode under way reads as the mock, in its order, its glyphs and its values`() {
        val rows = rows(CardMenuSamples.episodeUnderWay)

        assertEquals(
            listOf(
                "Resume S2 · E3",
                "Go to Severance",
                "Play the next episode",
                "Mark this episode watched",
                "In My List",
                "Remove from Continue Watching",
            ),
            rows.map { it.label },
        )
        assertEquals(listOf(null, null, "E4", null, "Remove", null), rows.map { it.value })
        assertEquals(
            listOf(
                VelvetGlyph.Play,
                VelvetGlyph.Info,
                VelvetGlyph.NextEpisode,
                VelvetGlyph.Watched,
                VelvetGlyph.Check,
                VelvetGlyph.Close,
            ),
            rows.map { it.icon },
        )
        assertEquals(listOf(true, false, false, false, false, false), rows.map { it.primary })
        assertEquals(CardMenuSamples.episodeUnderWay.actions, rows.map { it.action })
    }

    @Test
    fun `a film not begun is played, opened, marked watched and added`() {
        val rows = rows(CardMenuSamples.filmNotBegun)

        assertEquals(listOf("Play", "Go to Harbour Lights", "Mark watched", "Add to My List"), rows.map { it.label })
        assertEquals(VelvetGlyph.Plus, rows.last().icon)
        assertEquals(listOf(true, false, false, false), rows.map { it.primary })
    }

    @Test
    fun `a film under way resumes without an episode, and a finished one is marked unwatched`() {
        val film = WatchedTitle("tt1", ContentType.Movie, "Harbour Lights", null)
        val menu = CardMenu(film, listOf(CardAction.Resume(ContentType.Movie, "tt1"), CardAction.MarkUnwatched("tt1")))

        assertEquals(listOf("Resume", "Mark unwatched"), rows(menu).map { it.label })
        assertEquals(VelvetGlyph.EyeOff, rows(menu).last().icon)
    }

    @Test
    fun `a finished episode is marked unwatched as this episode`() {
        val menu = CardMenuSamples.episodeUnderWay.copy(actions = listOf(CardAction.MarkUnwatched("tt11280740:2:3")))

        assertEquals("Mark this episode unwatched", rows(menu).single().label)
    }

    @Test
    fun `the next episode is named by its number in the same season, and in full in another`() {
        assertEquals("E4", nextEpisodeValue("tt1:2:4", currentVideoId = "tt1:2:3"))
        assertEquals("S3 · E1", nextEpisodeValue("tt1:3:1", currentVideoId = "tt1:2:10"))
        assertEquals("S3 · E1", nextEpisodeValue("tt1:3:1", currentVideoId = null))
        assertNull(nextEpisodeValue("tt1", currentVideoId = "tt1:2:3"))
    }

    @Test
    fun `the head says the episode, its name and the time left, each only when known`() {
        assertEquals(
            "S2 · E3 · Who Is Alive? · 31 min left",
            underWayLine(VideoUnderWay("tt1:2:3", "Who Is Alive?", 18.minutes, 49.minutes)),
        )
        assertEquals("S2 · E3 · 31 min left", underWayLine(VideoUnderWay("tt1:2:3", null, 18.minutes, 49.minutes)))
        assertEquals("1 h 4 min left", underWayLine(VideoUnderWay("tt1", null, 36.minutes, 100.minutes)))
        assertNull(underWayLine(VideoUnderWay("tt1", null, 36.minutes, Duration.ZERO)))
    }
}
