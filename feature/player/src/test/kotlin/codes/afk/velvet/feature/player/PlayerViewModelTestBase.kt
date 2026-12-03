package codes.afk.velvet.feature.player

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.Placeholders
import codes.afk.velvet.core.data.ReleaseFinder
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.playback.AudioTrackOption
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.SubtitleTrackOption
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.playback.VideoDiagnostics
import codes.afk.velvet.core.testing.FakeCastRepository
import codes.afk.velvet.core.testing.FakeConnectionSpeedRepository
import codes.afk.velvet.core.testing.FakeIntroTimingsRepository
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeNetworkMonitor
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePlayerController
import codes.afk.velvet.core.testing.FakePlayerControllerFactory
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeStartWarmer
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.FakeSubtitleRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.viewingLoader
import kotlin.time.TestTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen
internal abstract class PlayerViewModelTestBase {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    val controller = FakePlayerController()
    val factory = FakePlayerControllerFactory(controller)
    val holder = ChosenStreamHolder()
    val progress = FakeProgressRepository()
    val subtitles = FakeSubtitleRepository()
    val casts = FakeCastRepository(hasKey = false)
    val meta = FakeMetaRepository()
    val preferences = FakePreferencesRepository()
    val streams = FakeStreamRepository()
    val choices = FakePlayerChoicesRepository()
    val clock = FixedClock()
    val introTimings = FakeIntroTimingsRepository()
    val logger = FakeLogger()

    val speeds = FakeConnectionSpeedRepository()
    val warmer = FakeStartWarmer()
    val network = FakeNetworkMonitor()
    val time = TestTimeSource()
    val placeholders = Placeholders()

    val releases =
        ReleaseFinder(
            streams,
            viewingLoader(preferences, speeds, meta),
            FakePlaybackCapabilities(),
            main.dispatcher,
            placeholders,
        )
    val request = PlayerRequest(ContentType.Movie, "tt1", "Dune")

    fun choose(videoId: String = "tt1", subtitles: List<codes.afk.velvet.core.model.Subtitle> = emptyList()) {
        holder.set(
            ChosenStream(
                videoId = videoId,
                title = "Dune",
                stream = stream("4K", url = "https://cdn.example.net/secret/dune.mkv"),
                subtitles = subtitles,
                preferredAudioLanguages = listOf("eng", "en"),
                preferredSubtitleLanguages = listOf("eng", "en"),
            )
        )
    }

    /** Watches the state; what a test did not look at is of no interest. */
    suspend fun <T> Flow<T>.observe(body: suspend ReceiveTurbine<T>.() -> Unit) = test {
        body()
        cancelAndIgnoreRemainingEvents()
    }

    val store = ViewModelStore()
    var created = 0

    fun viewModel(request: PlayerRequest = this.request) =
        PlayerViewModel(
                request,
                factory,
                PlayerServices(
                    holder,
                    progress,
                    startLookups(subtitles, meta),
                    preferences,
                    meta,
                    choices,
                    releases,
                    introTimings,
                    casts,
                    speeds,
                    clock,
                    logger,
                    warmer,
                    network,
                    time,
                    placeholders,
                ),
            )
            .also { store.put("player-${created++}", it) }

    /**
     * The ViewModel's timers run for as long as it lives, so a test that never ends them would never run out of virtual
     * time to wait for: clearing the store ends them, as leaving the screen does.
     */
    fun runPlayerTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            store.clear()
        }
    }

    /** The engine reports that it is playing [positionMs] into a video [durationMs] long. */
    fun playing(positionMs: Long = 0, durationMs: Long = 100_000) {
        controller.report(PlayerState(PlaybackStatus.Playing, durationMs))
        controller.report(PlaybackProgress(positionMs, positionMs, durationMs))
    }

    /**
     * The link is refused ([code]) and stays refused: the quiet retry fails, and so does the re-fetch (when nothing
     * matches there is none), so the failure screen is what is left.
     */
    fun refuseLinkForGood(code: Int = 403) {
        val refused = PlaybackStatus.Error(PlaybackError.SourceUnavailable(code))
        controller.report(refused)
        controller.report(refused)
    }

    suspend fun saved() = progress.progress("tt1").first()

    // --- tracks ---------------------------------------------------------------------------------------------------

    fun reportTracks() {
        controller.report(
            PlayerState(
                status = PlaybackStatus.Playing,
                durationMs = 100_000,
                audioTracks =
                    listOf(
                        AudioTrackOption(TrackId(1, 0), "English · DD+ 5.1", "eng", false, false, isSelected = true),
                        AudioTrackOption(TrackId(1, 1), "French · AC-3 5.1", "fra", false, false, false),
                    ),
                subtitleTracks = listOf(SubtitleTrackOption(TrackId(2, 0), "English", "eng", false, false, false)),
            )
        )
    }

    // --- stats ----------------------------------------------------------------------------------------------------

    val diagnostics =
        PlaybackDiagnostics(
            video = VideoDiagnostics("HEVC", 3840, 2160, 23.976f, HdrFormat.HDR10, null, "c2.hevc"),
            network = NetworkDiagnostics(bufferedMs = 12_000),
        )
}
