package codes.afk.velvet.feature.streams.preview

import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.feature.streams.ReleaseStatus
import codes.afk.velvet.feature.streams.StreamRowUi
import codes.afk.velvet.feature.streams.StreamSection
import codes.afk.velvet.feature.streams.StreamsContent
import codes.afk.velvet.feature.streams.StreamsUiState
import kotlinx.collections.immutable.persistentListOf

/** Invented releases and add-ons for previews and screenshot tests; nothing here is a real link or host. */
internal object StreamsSamples {
    private const val TITLE = "Dexter: Resurrection"
    private const val EPISODE = "S2 · E3 · Live Free and Die"
    private const val BACKDROP = "https://img.example.net/dexter-backdrop.jpg"

    private val aiostreams =
        StreamSection(
            key = "aiostreams",
            addonName = "AIOStreams",
            rows =
                persistentListOf(
                    StreamRowUi(
                        key = "aiostreams/0",
                        title = "[TB+] AIOStreams 4K",
                        lines = persistentListOf("Dexter.Resurrection.S02E03.2160p.AMZN.WEB-DL.DDP5.1.Atmos.DV.mkv"),
                        badges = persistentListOf("2160p", "DV", "HDR10", "Atmos", "HEVC"),
                        size = FileSize("9.8", "GB"),
                        status = ReleaseStatus.Ready,
                        source = "Torbox · Torrentio · FLUX",
                    ),
                    StreamRowUi(
                        key = "aiostreams/1",
                        title = "[TB+] AIOStreams 1080p",
                        lines = persistentListOf("Dexter.Resurrection.S02E03.1080p.WEB-DL.DDP5.1.H.264.mkv"),
                        badges = persistentListOf("1080p", "DD+ 5.1", "AVC"),
                        size = FileSize("3.9", "GB"),
                        status = ReleaseStatus.Ready,
                        source = "Torbox · Comet · NTb",
                    ),
                    StreamRowUi(
                        key = "aiostreams/2",
                        title = "[RD download] AIOStreams 720p",
                        lines = persistentListOf("Dexter.Resurrection.S02E03.720p.WEBRip.x264.mkv"),
                        badges = persistentListOf("720p", "AAC 2.0"),
                        size = FileSize("872", "MB"),
                        status = ReleaseStatus.NotCached,
                        source = "Real-Debrid · Comet · ELiTE",
                    ),
                ),
        )

    private val torrentio =
        StreamSection(
            key = "torrentio",
            addonName = "Torrentio",
            rows =
                persistentListOf(
                    StreamRowUi(
                        key = "torrentio/0",
                        title = "Torrentio 1080p",
                        lines =
                            persistentListOf("Dexter Resurrection S02E03 1080p", "👤 41  💾 2.4 GB  ⚙️ ThePirateBay"),
                        badges = persistentListOf(),
                        size = FileSize("2.4", "GB"),
                        status = null,
                        source = null,
                    )
                ),
        )

    private fun state(content: StreamsContent, backdrop: String? = BACKDROP) =
        StreamsUiState(TITLE, EPISODE, backdrop, content)

    val loading = state(StreamsContent.Loading)

    val full =
        state(StreamsContent.Loaded(persistentListOf(aiostreams, torrentio), persistentListOf(), isSearching = false))

    /** AIOStreams answered, Torrentio is still being asked, and Comet failed. */
    val partial =
        state(
            StreamsContent.Loaded(
                persistentListOf(aiostreams),
                persistentListOf("No answer from Comet"),
                isSearching = true,
            )
        )

    val empty = state(StreamsContent.Empty(persistentListOf("No answer from Comet")))

    val failed = state(StreamsContent.Failed(persistentListOf("No answer from AIOStreams", "No answer from Torrentio")))
}
