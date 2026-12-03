package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.MediaFile
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

private const val CLIP_MS = 30_000L
private const val CLIP_BYTES = 5_000_000L

/**
 * What the placeholder tests share: a film of 2 hours (tt1) and a series (tt5), their releases, each stated as 8 GB,
 * and the files they turn out to be: a 30 s clip of 5 MB, or the real one.
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher
internal abstract class PlaceholderTestBase : PlayerViewModelTestBase() {
    val torrentio = addon("Torrentio")
    val first = release("A")
    val second = release("B")
    val third = release("C")

    /** A release of 8 GB, ready on RealDebrid unless [sign] says otherwise. */
    fun release(name: String, sign: String = "[RD+]", bingeGroup: String? = null): Stream =
        stream(
            "$sign Torrentio\n1080p",
            url = "https://cdn.example.net/secret/$name.mkv",
            description = "Dune.2021.1080p.$name\n💾 8 GB",
            bingeGroup = bingeGroup,
        )

    fun choice(stream: Stream, videoId: String = "tt1", byHand: Boolean = false) =
        releaseOf(torrentio, 0, stream, null, 2.hours).toChosen(videoId, "Dune", PlaybackPreferences(), byHand = byHand)

    /** The film's releases, of which the first is chosen. */
    fun film(vararg offered: Stream, byHand: Boolean = false) {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))
        streams.respond("tt1", streamResults(torrentio, *offered))
        holder.set(choice(offered.first(), byHand = byHand))
    }

    val episodes = (1..3).map { Video("tt5:1:$it", "Episode $it", 1, it, null, null, null) }
    val special = Video("tt5:0:1", "A short", 0, 1, null, null, null)

    /** Every episode's releases, each of its own link, of which the first is chosen for [playing]. */
    fun series(vararg names: String, playing: Video = episodes.first()) {
        val detail = metaDetail("tt5", "Severance", ContentType.Series)
        val videos = episodes + special
        meta.respond(ContentType.Series, "tt5", Outcome.Success(detail.copy(runtime = "49 min", videos = videos)))
        videos.forEach { video ->
            val offered = names.map { release("${video.id}-$it", bingeGroup = "binge-$it") }
            streams.respond(video.id, streamResults(torrentio, *offered.toTypedArray()))
            if (video == playing) holder.set(choice(offered.first(), video.id))
        }
    }

    fun seriesRequest(playing: Video = episodes.first(), resume: Boolean = false) =
        PlayerRequest(ContentType.Series, playing.id, "Severance", resume)

    suspend fun savedAt(position: Duration, videoId: String = "tt1") {
        progress.record(videoId, watchedTitle(videoId.substringBefore(':')), position, 2.hours)
    }

    suspend fun remembered(videoId: String = "tt1") = choices.choices.first().releases[videoId]

    /** The player's ViewModel, with its state watched as the screen watches it. */
    fun TestScope.player(request: PlayerRequest = this@PlaceholderTestBase.request): PlayerViewModel =
        viewModel(request).also { model ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        }

    /** The viewer leaves the player, as they do before they open it again. */
    fun leave() {
        store.clear()
        controller.report(PlayerState())
    }

    /** The file opened turns out to be a 30 s clip: its length is known before it plays. */
    fun opensClip() = opens(CLIP_MS, MediaFile(CLIP_BYTES))

    /** The file opened is the real film: 2 hours, 8 GB. */
    fun opensFilm() = opens(2.hours.inWholeMilliseconds, MediaFile(8_000_000_000))

    fun opens(durationMs: Long, file: MediaFile?, status: PlaybackStatus = PlaybackStatus.Buffering(50)) {
        controller.report(PlayerState(status, durationMs, file = file))
    }

    fun clipPlays(status: PlaybackStatus = PlaybackStatus.Playing, atMs: Long = 0) {
        controller.report(PlaybackProgress(atMs, CLIP_MS, CLIP_MS))
        opens(CLIP_MS, MediaFile(CLIP_BYTES), status)
    }

    fun filmPlays(at: Duration = 10.minutes) {
        opens(2.hours.inWholeMilliseconds, MediaFile(8_000_000_000), PlaybackStatus.Playing)
        controller.report(PlaybackProgress(at.inWholeMilliseconds, at.inWholeMilliseconds, null))
    }

    /** The names of the files prepared, in order. */
    val opened: List<String>
        get() = controller.prepared.map { it.url.substringAfterLast('/').removeSuffix(".mkv") }
}
