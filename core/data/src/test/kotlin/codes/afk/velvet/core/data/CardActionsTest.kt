package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.VideoUnderWay
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.isWatched
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardActionsTest {
    private val clock = FixedClock()
    private val progress = FakeProgressRepository(clock)
    private val watchlist = FakeWatchlistRepository(clock)
    private val meta = FakeMetaRepository()
    private val actions = CardActions(progress, watchlist, meta, clock)

    private val movie = watchedTitle("tt1")
    private val series = watchedTitle("tt5", ContentType.Series)

    private fun episodes(vararg numbers: Int) = numbers.map {
        Video("tt5:1:$it", "E$it", 1, it, clock.instant().minusSeconds(86_400), null, null)
    }

    private fun knowSeries(vararg numbers: Int) =
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(metaDetail("tt5", "Show", ContentType.Series).copy(videos = episodes(*numbers))),
        )

    private suspend fun menu(title: WatchedTitle, inContinue: Boolean = false) =
        actions.menuFor(CardSubject(title, inContinue)).actions

    @Test
    fun `a movie never played can be played, opened, marked watched and added`() = runTest {
        assertEquals(
            listOf(
                CardAction.Play(ContentType.Movie, "tt1"),
                CardAction.GoToTitle(ContentType.Movie, "tt1"),
                CardAction.MarkWatched(movie, "tt1", Duration.ZERO),
                CardAction.AddToList(movie),
            ),
            menu(movie),
        )
    }

    @Test
    fun `a series never played cannot be marked watched, as no episode is known`() = runTest {
        assertEquals(
            listOf(
                CardAction.Play(ContentType.Series, "tt5"),
                CardAction.GoToTitle(ContentType.Series, "tt5"),
                CardAction.AddToList(series),
            ),
            menu(series),
        )
    }

    @Test
    fun `a movie in progress resumes, and can be removed from continue watching on that row only`() = runTest {
        progress.record("tt1", movie, 20.minutes, 100.minutes)

        val onTheRow = menu(movie, inContinue = true)
        val elsewhere = menu(movie, inContinue = false)

        assertEquals(CardAction.Resume(ContentType.Movie, "tt1"), onTheRow.first())
        assertEquals(CardAction.MarkWatched(movie, "tt1", 100.minutes), onTheRow[2])
        assertEquals(CardAction.RemoveFromContinue("tt1"), onTheRow.last())
        assertTrue(elsewhere.none { it is CardAction.RemoveFromContinue })
    }

    @Test
    fun `an episode in progress resumes it and offers the one after, in the order of the sheet`() = runTest {
        knowSeries(1, 2, 3, 4)
        progress.record("tt5:1:3", series, 12.minutes, 50.minutes)

        assertEquals(
            listOf(
                CardAction.Resume(ContentType.Series, "tt5:1:3"),
                CardAction.GoToTitle(ContentType.Series, "tt5"),
                CardAction.PlayNext(ContentType.Series, "tt5:1:4"),
                CardAction.MarkWatched(series, "tt5:1:3", 50.minutes),
                CardAction.AddToList(series),
                CardAction.RemoveFromContinue("tt5:1:3"),
            ),
            menu(series, inContinue = true),
        )
    }

    @Test
    fun `the last episode in progress has no next one to play`() = runTest {
        knowSeries(1, 2, 3)
        progress.record("tt5:1:3", series, 12.minutes, 50.minutes)

        assertTrue(menu(series).none { it is CardAction.PlayNext })
    }

    @Test
    fun `a series that cannot be looked up still gets its menu, without the next episode`() = runTest {
        progress.record("tt5:1:3", series, 12.minutes, 50.minutes)

        assertTrue(menu(series).none { it is CardAction.PlayNext })
        assertEquals(CardAction.Resume(ContentType.Series, "tt5:1:3"), menu(series).first())
    }

    @Test
    fun `an episode under way heads its menu with its name and where the viewer stopped`() = runTest {
        knowSeries(1, 2, 3, 4)
        progress.record("tt5:1:3", series, 12.minutes, 50.minutes)

        assertEquals(
            VideoUnderWay("tt5:1:3", "E3", 12.minutes, 50.minutes),
            actions.menuFor(CardSubject(series, inContinue = true)).underWay,
        )
    }

    @Test
    fun `an episode the add-on lists under another id is still named, by its season and number`() = runTest {
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(
                metaDetail("tt5", "Show", ContentType.Series)
                    .copy(videos = listOf(Video("other-3", "Who Is Alive?", 1, 3, null, null, null)))
            ),
        )
        progress.record("tt5:1:3", series, 12.minutes, 50.minutes)

        assertEquals("Who Is Alive?", actions.menuFor(CardSubject(series)).underWay?.episodeName)
    }

    @Test
    fun `a series that cannot be looked up still says where the viewer stopped, without the episode's name`() =
        runTest {
            progress.record("tt5:1:3", series, 12.minutes, 50.minutes)

            assertEquals(
                VideoUnderWay("tt5:1:3", null, 12.minutes, 50.minutes),
                actions.menuFor(CardSubject(series)).underWay,
            )
        }

    @Test
    fun `a movie under way heads its menu with where the viewer stopped`() = runTest {
        progress.record("tt1", movie, 20.minutes, 100.minutes)

        assertEquals(
            VideoUnderWay("tt1", null, 20.minutes, 100.minutes),
            actions.menuFor(CardSubject(movie)).underWay,
        )
    }

    @Test
    fun `nothing is under way for a title never played or one finished`() = runTest {
        assertNull(actions.menuFor(CardSubject(movie)).underWay)

        progress.record("tt1", movie, 99.minutes, 100.minutes)

        assertNull(actions.menuFor(CardSubject(movie)).underWay)
    }

    @Test
    fun `the still a continue-watching card showed heads its menu, and a poster's menu has none`() = runTest {
        progress.record("tt1", movie, 20.minutes, 100.minutes)

        assertEquals("still.jpg", actions.menuFor(CardSubject(movie, inContinue = true, still = "still.jpg")).still)
        assertNull(actions.menuFor(CardSubject(movie)).still)
    }

    @Test
    fun `a finished video is played again, and can be marked unwatched`() = runTest {
        progress.record("tt1", movie, 99.minutes, 100.minutes)

        val shown = menu(movie)

        assertEquals(CardAction.Play(ContentType.Movie, "tt1"), shown.first())
        assertTrue(CardAction.MarkUnwatched("tt1") in shown)
        assertTrue(
            shown.none {
                it is CardAction.MarkWatched || it is CardAction.PlayNext || it is CardAction.RemoveFromContinue
            }
        )
    }

    @Test
    fun `a title in the list can be taken out of it`() = runTest {
        watchlist.add(movie)

        assertEquals(CardAction.RemoveFromList(ContentType.Movie, "tt1"), menu(movie).last())
    }

    @Test
    fun `adding and removing a title changes the list`() = runTest {
        actions.perform(CardAction.AddToList(movie))
        assertEquals(listOf("tt1"), watchlist.items.first().map { it.id })

        actions.perform(CardAction.RemoveFromList(ContentType.Movie, "tt1"))
        assertTrue(watchlist.items.first().isEmpty())
    }

    @Test
    fun `marking a video watched finishes it, so it leaves continue watching and joins watched`() = runTest {
        progress.record("tt1", movie, 20.minutes, 100.minutes)

        actions.perform(CardAction.MarkWatched(movie, "tt1", 100.minutes))

        assertTrue(progress.continueWatching().first().isEmpty())
        assertEquals(listOf("tt1"), progress.watched().first().map { it.videoId })
    }

    @Test
    fun `a video of unknown length is still finished when marked watched`() = runTest {
        actions.perform(CardAction.MarkWatched(movie, "tt1", Duration.ZERO))

        val saved = progress.progress("tt1").first()!!
        assertTrue(saved.isWatched)
        assertEquals(1.seconds, saved.duration)
    }

    @Test
    fun `marking unwatched or removing from continue watching forgets the video`() = runTest {
        progress.record("tt1", movie, 99.minutes, 100.minutes)
        progress.record("tt2", watchedTitle("tt2"), 5.minutes, 100.minutes)

        actions.perform(CardAction.MarkUnwatched("tt1"))
        actions.perform(CardAction.RemoveFromContinue("tt2"))

        assertTrue(progress.watched().first().isEmpty())
        assertTrue(progress.continueWatching().first().isEmpty())
    }

    @Test
    fun `a write that fails is reported`() = runTest {
        watchlist.failWith = DomainError.Storage

        assertEquals(DomainError.Storage, (actions.perform(CardAction.AddToList(movie)) as Outcome.Failure).error)
    }

    @Test
    fun `a Go action goes to the screen's own navigation`() {
        val seen = mutableListOf<String>()
        val navigate: (CardAction.Go) -> Unit = {
            it.dispatch(
                onOpenTitle = { type, id -> seen += "open ${type.value} $id" },
                onPlayTitle = { type, id -> seen += "play ${type.value} $id" },
                onResume = { type, id -> seen += "resume ${type.value} $id" },
            )
        }

        navigate(CardAction.GoToTitle(ContentType.Series, "tt5"))
        navigate(CardAction.Play(ContentType.Movie, "tt1"))
        navigate(CardAction.Resume(ContentType.Series, "tt5:1:3"))
        navigate(CardAction.PlayNext(ContentType.Series, "tt5:1:4"))

        assertEquals(
            listOf("open series tt5", "play movie tt1", "resume series tt5:1:3", "resume series tt5:1:4"),
            seen,
        )
    }
}
