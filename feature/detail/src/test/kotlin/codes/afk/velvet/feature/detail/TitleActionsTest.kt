package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.testing.watchProgress
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** What "⋯" offers, and the card edits each mark makes. */
class TitleActionsTest {
    private fun menu(detail: MetaDetail, vararg progress: WatchProgress, season: Int? = null) =
        menuOf(detail, progress.toList(), playTargetOf(detail, progress.toList(), Now), season, Now)

    @Test
    fun `a movie never played offers its trailer and Mark watched`() {
        assertEquals(
            listOf(TitleAction.WatchTrailer("dQw4w9WgXcQ"), TitleAction.MarkWatched(persistentListOf("tt1"))),
            menu(movie().copy(trailerYoutubeId = "dQw4w9WgXcQ")),
        )
    }

    @Test
    fun `a movie under way offers Start over and Remove from Continue Watching, and no trailer it has not got`() {
        val stopped = watchProgress("tt1", position = 30.minutes, duration = 167.minutes)

        assertEquals(
            listOf(
                TitleAction.StartOver("tt1"),
                TitleAction.MarkWatched(persistentListOf("tt1")),
                TitleAction.RemoveFromContinue("tt1"),
            ),
            menu(movie(), stopped),
        )
    }

    @Test
    fun `a movie watched offers Mark unwatched, and is not in Continue Watching`() {
        val done = watchProgress("tt1", position = 160.minutes, duration = 167.minutes)

        assertEquals(listOf(TitleAction.MarkUnwatched("tt1")), menu(movie(), done))
    }

    @Test
    fun `a series offers to mark the season shown watched, the episodes out and not yet watched`() {
        val upcoming = episode("tt5", 2, 4, releasedDaysAgo = -5)
        val watched = seriesProgress("tt5:2:1", position = 50.minutes, minutesAgo = 10)

        val offered = menu(series(extra = listOf(upcoming)), watched, season = 2)

        assertEquals(listOf(TitleAction.MarkWatched(persistentListOf("tt5:2:2", "tt5:2:3"), season = 2)), offered)
    }

    @Test
    fun `a season all watched offers nothing to mark`() {
        val all = (1..3).map { seriesProgress("tt5:1:$it", position = 50.minutes, minutesAgo = 10L - it) }

        assertEquals(emptyList<TitleAction>(), menu(series(), *all.toTypedArray(), season = 1))
    }

    @Test
    fun `marks are the long-press menu's own edits`() {
        val title = watchedTitle("tt5", ContentType.Series)
        val known = listOf(seriesProgress("tt5:2:2", position = 10.minutes, duration = 50.minutes))

        assertEquals(
            listOf(CardAction.AddToList(title)),
            editsOf(TitleAction.ToggleMyList, title, onMyList = false, known),
        )
        assertEquals(
            listOf(CardAction.RemoveFromList(ContentType.Series, "tt5")),
            editsOf(TitleAction.ToggleMyList, title, onMyList = true, known),
        )
        assertEquals(
            listOf(
                CardAction.MarkWatched(title, "tt5:2:2", 50.minutes),
                CardAction.MarkWatched(title, "tt5:2:3", Duration.ZERO),
            ),
            editsOf(TitleAction.MarkWatched(persistentListOf("tt5:2:2", "tt5:2:3"), 2), title, false, known),
        )
        assertEquals(
            listOf(CardAction.MarkUnwatched("tt5:2:2")),
            editsOf(TitleAction.StartOver("tt5:2:2"), title, false, known),
        )
        assertEquals(
            listOf(CardAction.RemoveFromContinue("tt5:2:2")),
            editsOf(TitleAction.RemoveFromContinue("tt5:2:2"), title, false, known),
        )
        assertEquals(
            emptyList<CardAction.Edit>(),
            editsOf(TitleAction.WatchTrailer("dQw4w9WgXcQ"), title, false, known),
        )
    }
}
