package codes.afk.velvet.core.testing

import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.StartLookups
import codes.afk.velvet.core.data.SubtitleRepository
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.playback.StartWarmer
import codes.afk.velvet.core.playback.WarmDepth
import codes.afk.velvet.core.playback.Warmed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** One warm-up asked of a [FakeStartWarmer]: what, how deep, and whether beside a player. */
public data class WarmAsked(val request: PlaybackRequest, val depth: WarmDepth, val besidePlayer: Boolean)

/**
 * A [StartWarmer] that fetches nothing: it records what it was asked ([asked]) and answers what [answer] says of each
 * request, at once, or when [hold] is set, once the test completes it. It keeps every file but an HLS or DASH link, as
 * the storage buffer does.
 */
public class FakeStartWarmer : StartWarmer {
    /** Every warm-up asked, in order. */
    public val asked: MutableList<WarmAsked> = mutableListOf()

    /** How each warm-up ends. */
    public var answer: (PlaybackRequest) -> Warmed = { Warmed.Ready }

    /** When set, a warm-up waits for it before it answers, as a slow network does. */
    public var hold: CompletableDeferred<Unit>? = null

    override fun keeps(request: PlaybackRequest): Boolean =
        request.clearKey == null && listOf(".m3u8", ".mpd").none { request.url.substringBefore('?').endsWith(it) }

    override suspend fun warm(request: PlaybackRequest, depth: WarmDepth, besidePlayer: Boolean): Warmed {
        asked += WarmAsked(request, depth, besidePlayer)
        hold?.await()
        return answer(request)
    }
}

/** [StartLookups] over fakes: [subtitles] and the meta [meta] says, asked on [dispatcher]. */
public fun startLookups(
    subtitles: SubtitleRepository = FakeSubtitleRepository(),
    meta: MetaRepository = FakeMetaRepository(),
    dispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
): StartLookups = StartLookups(subtitles, VideoInfoLoader(meta), dispatcher)
