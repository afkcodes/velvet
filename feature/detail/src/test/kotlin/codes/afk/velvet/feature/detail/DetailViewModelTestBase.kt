package codes.afk.velvet.feature.detail

import app.cash.turbine.ReceiveTurbine
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.Placeholders
import codes.afk.velvet.core.data.ReleasePicker
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.testing.FakeCastRepository
import codes.afk.velvet.core.testing.FakeCatalogRepository
import codes.afk.velvet.core.testing.FakeConnectionSpeedRepository
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeNetworkMonitor
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeQualityRepository
import codes.afk.velvet.core.testing.FakeStartWarmer
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.FakeSubtitleRepository
import codes.afk.velvet.core.testing.FakeTitleArtRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.subtitle
import codes.afk.velvet.core.testing.viewingLoader
import codes.afk.velvet.core.ui.ArtworkAnalysis
import codes.afk.velvet.core.ui.sources.SourcesContent
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule

/** What every ViewModel test of the title page shares: the fakes, a few releases, and ways to read the state. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
abstract class DetailViewModelTestBase {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    internal val meta = FakeMetaRepository()
    internal val streams = FakeStreamRepository()
    internal val subtitles = FakeSubtitleRepository()
    internal val preferences = FakePreferencesRepository()
    internal val holder = ChosenStreamHolder()
    internal val choices = FakePlayerChoicesRepository()
    internal val catalogs = FakeCatalogRepository()
    internal val progress = FakeProgressRepository()
    internal val watchlist = FakeWatchlistRepository()
    internal val quality = FakeQualityRepository()
    internal val casts = FakeCastRepository(hasKey = false)
    internal val speeds = FakeConnectionSpeedRepository()
    internal val warmer = FakeStartWarmer()
    internal val network = FakeNetworkMonitor()
    internal val placeholders = Placeholders()
    internal var darkLogos = true

    /** When set, looking at a logo waits for this answer. */
    internal var logoAnswer: CompletableDeferred<Boolean>? = null

    internal val aio = addon("AIOStreams", isAiostreams = true)
    internal val torrentio = addon("Torrentio")

    internal val remux =
        release(
            "[RD+] AIOStreams 4K",
            "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.7.1.Atmos\n💾 78.9 GB",
        )
    internal val webHd =
        release("[RD+] AIOStreams 1080p", "Dune.Part.Two.2024.1080p.WEB-DL.DDP5.1.Atmos.H.264\n💾 8.2 GB")
    internal val slow = release("[RD download] Torrentio\n4k", "Dune.Part.Two.2024.2160p.WEB-DL.DV.mkv")

    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = logoAnswer?.await() ?: darkLogos
        }

    internal fun showing(detail: MetaDetail) = meta.respond(detail.type, detail.id, Outcome.Success(detail))

    internal fun answering(videoId: String, vararg snapshots: StreamResults) = streams.respond(videoId, *snapshots)

    internal fun withCaptions() {
        subtitles.outcome = Outcome.Success(mapOf("eng" to listOf(subtitle("eng"))))
    }

    internal fun viewModel(type: ContentType = ContentType.Movie, id: String = "tt1", opening: Opening = Opening()) =
        DetailViewModel(
            DetailRequest(type, id, opening),
            TitleLoader(meta, analysis, catalogs, FakeTitleArtRepository(), casts),
            TitleSources(
                streams,
                subtitles,
                viewingLoader(preferences, speeds, meta),
                ReleasePicker(
                    streams,
                    preferences,
                    holder,
                    FakePlaybackCapabilities(),
                    viewingLoader(preferences, speeds, meta),
                    main.dispatcher,
                    startLookups(),
                    TimeSource.Monotonic,
                    choices,
                    FakeLogger(),
                    placeholders,
                ),
                quality,
                FakePlaybackCapabilities(),
                main.dispatcher,
                choices,
                placeholders,
            ),
            TitleMarks(progress, watchlist, CardActions(progress, watchlist, meta, FixedClock())),
            FixedClock(),
            PlayWarming(warmer, startLookups(subtitles, meta), network),
        )

    internal suspend fun ReceiveTurbine<DetailUiState>.page(): DetailUiState.Loaded =
        expectMostRecentItem() as DetailUiState.Loaded

    internal val DetailUiState.Loaded.found: SourcesContent.Found
        get() = sources.content as SourcesContent.Found

    internal fun failure() = Outcome.Failure(DomainError.NotFound)
}
