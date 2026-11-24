package codes.afk.velvet.feature.settings

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.watchedTitle
import codes.afk.velvet.feature.settings.subtitles.PreviewFrame
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleViewModel
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class SubtitleStyleViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val clock = FixedClock()
    private val preferences = FakePreferencesRepository()
    private val progress = FakeProgressRepository(clock)
    private val meta = FakeMetaRepository()
    private val viewModel by lazy { SubtitleStyleViewModel(preferences, progress, meta) }

    private val series = watchedTitle("tt2", ContentType.Series)
    private val episode = Video("tt2:2:3", "Who Is Alive?", 2, 3, null, "https://img.example.net/sev-2-3.jpg", null)

    @Test
    fun `the page shows the viewer's style and saves each choice as it is made`() = runTest {
        viewModel.state.test {
            assertEquals(SubtitleStyle(), expectMostRecentItem().style)

            viewModel.onChange { it.copy(size = SubtitleSize.Huge) }
            viewModel.onChange { it.copy(color = SubtitleColor.Cyan, edge = SubtitleEdge.Box) }

            val chosen = SubtitleStyle(size = SubtitleSize.Huge, color = SubtitleColor.Cyan, edge = SubtitleEdge.Box)
            assertEquals(chosen, expectMostRecentItem().style)
            preferences.preferences.test { assertEquals(chosen, awaitItem().subtitleStyle) }
        }
    }

    @Test
    fun `back to the default style undoes every choice`() = runTest {
        preferences.update {
            it.copy(subtitleStyle = SubtitleStyle(size = SubtitleSize.Small, keepClearOfControls = false))
        }
        viewModel.state.test {
            viewModel.onReset()

            assertEquals(SubtitleStyle(), expectMostRecentItem().style)
        }
    }

    @Test
    fun `a choice that could not be saved is said, until the page has said it`() = runTest {
        preferences.failWith = DomainError.Storage
        viewModel.state.test {
            viewModel.onChange { it.copy(size = SubtitleSize.Small) }
            assertTrue(expectMostRecentItem().couldNotSave)

            viewModel.onProblemShown()
            assertFalse(expectMostRecentItem().couldNotSave)
        }
    }

    @Test
    fun `with nothing watched the preview stands on Velvet's neutral frame`() = runTest {
        viewModel.state.test { assertEquals(PreviewFrame.Neutral, expectMostRecentItem().frame) }
    }

    @Test
    fun `the preview stands on the still of the episode watched last`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), 10.minutes, 100.minutes)
        clock.advanceBy(5.minutes)
        progress.record(episode.id, series, 20.minutes, 50.minutes)
        meta.respond(
            ContentType.Series,
            "tt2",
            Outcome.Success(metaDetail("tt2", type = ContentType.Series).withEpisode()),
        )

        viewModel.state.test {
            assertEquals(PreviewFrame.Art("https://img.example.net/sev-2-3.jpg"), expectMostRecentItem().frame)
        }
    }

    @Test
    fun `a film watched to the end still lends its backdrop, the latest of all`() = runTest {
        progress.record(episode.id, series, 20.minutes, 50.minutes)
        clock.advanceBy(5.minutes)
        progress.record("tt1", watchedTitle("tt1"), 99.minutes, 100.minutes)
        meta.respond(
            ContentType.Movie,
            "tt1",
            Outcome.Success(metaDetail("tt1").copy(background = "https://img/bg.jpg")),
        )

        viewModel.state.test { assertEquals(PreviewFrame.Art("https://img/bg.jpg"), expectMostRecentItem().frame) }
    }

    @Test
    fun `a title whose detail has no picture leaves the neutral frame`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), 10.minutes, 100.minutes)
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1")))

        viewModel.state.test { assertEquals(PreviewFrame.Neutral, expectMostRecentItem().frame) }
    }

    private fun codes.afk.velvet.core.model.MetaDetail.withEpisode() =
        copy(background = "https://img.example.net/bg-tt2.jpg", videos = listOf(episode))
}
