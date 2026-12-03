package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.opensWithoutFetching
import codes.afk.velvet.core.data.EpisodeRelease
import codes.afk.velvet.core.data.StartMarks
import codes.afk.velvet.core.data.playbackRequestOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.WarmDepth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TICK_MILLIS = 1_000L

/** The next episode, found and ready, with the release it plays in. */
private class NextUp(val video: Video, val release: EpisodeRelease, val series: String, val runtime: String?)

private fun cardOf(next: NextUp, secondsLeft: Int) =
    UpNextUi(
        code = episodeCode(next.video),
        title = next.video.title,
        thumbnail = next.video.thumbnail,
        runtime = next.runtime,
        sameRelease = next.release.sameRelease,
        secondsLeft = secondsLeft,
    )

/**
 * The end of an episode. Near the credits it finds the next episode's release (the same one, by `bingeGroup`, else the
 * best) and gets its start ready ([StartWarmer], from the beginning, with its subtitles and what it is), so the next
 * episode starts from storage; it offers it with a [COUNTDOWN_SECONDS]-second countdown and plays it by itself; "Watch
 * credits" cancels. After [STILL_WATCHING_AFTER] episodes played by themselves with no touch it pauses before the next
 * and asks. The controls' Next plays the release found for that episode ([found]).
 *
 * Does nothing for a film, for the last episode, for an episode not out yet, or while the sleep timer is set to the end
 * of the episode.
 */
internal class UpNextModel(
    private val request: PlayerRequest,
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) {
    private var autoPlayed = 0
    private var watchingCredits = false
    private var offered: NextUp? = null
    private var asking: NextUp? = null

    /** The next episode and the release found for it before the credits (and likely got ready); null before. */
    var found: FoundNext? = null
        private set

    /** Any touch or key starts the count of episodes that played by themselves over. */
    suspend fun resetOnTouch() {
        local.map { it.interactions }.distinctUntilChanged().drop(1).collect { autoPlayed = 0 }
    }

    /** Follows what plays for as long as it is collected: each video gets its own watch for its credits. */
    suspend fun run() {
        session.playing.filterNotNull().collectLatest { playing ->
            watchingCredits = false
            offered = null
            asking = null
            found = null
            // A placeholder clip's end is not the episode's.
            if (playing.placeholder) return@collectLatest render(null, COUNTDOWN_SECONDS)
            coroutineScope {
                prepare(playing)?.let { prepared ->
                    val next = prepared.up
                    found = FoundNext(next.video.id, next.release)
                    launch { services.warmNext(request, next.video.id, next.release.release) }
                    offer(next, prepared.creditsMs)
                }
            }
        }
    }

    private class Prepared(val up: NextUp, val creditsMs: Long)

    /**
     * Names the next episode as soon as the series' episodes are known (the controls' Next plays it), then finds its
     * release shortly before the credits; null when there is none to offer.
     */
    private suspend fun prepare(playing: PlayingVideo): Prepared? {
        val detail = session.detail()
        val video = detail?.let { nextEpisodeOf(it.videos, playing.videoId, services.clock.instant()) } ?: return null
        local.update { it.copy(next = video.id) }
        val durationMs = controller.state.map { it.durationMs }.filterNotNull().first()
        val creditsMs = creditsStartMs(controller.state.value.chapters, durationMs, playing.choice.creditsStartMs)
        controller.progress.first { it.positionMs >= creditsMs - PRELOAD_BEFORE_CREDITS_MS }
        return services.releases.forEpisode(request.type, video.id, playing.choice.bingeGroup)?.let {
            Prepared(NextUp(video, it, detail.name, detail.runtime), creditsMs)
        }
    }

    /** Once a second while the film is in its credits: shows the card, counts down, and plays on at zero. */
    private suspend fun offer(next: NextUp, creditsMs: Long) {
        var left = COUNTDOWN_SECONDS
        do {
            delay(TICK_MILLIS)
            val sleeping = local.value.tuning.sleep == SleepChoice.EndOfEpisode
            val status = controller.state.value.status
            val tick = tickOf(controller.currentPositionMs() >= creditsMs, sleeping, watchingCredits, status, left)
            left = take(tick, next, left)
        } while (tick != Tick.Advance && tick != Tick.Stop)
    }

    /** Does what [tick] says; returns the seconds left after it. */
    private fun take(tick: Tick, next: NextUp, left: Int): Int =
        when (tick) {
            Tick.Reset -> {
                watchingCredits = false
                render(null, COUNTDOWN_SECONDS)
                COUNTDOWN_SECONDS
            }
            Tick.Count -> {
                render(next, left)
                left - 1
            }
            Tick.Hide -> left.also { render(null, left) }
            Tick.Show -> left.also { render(next, left) }
            Tick.Advance -> left.also { advance(next) }
            Tick.Stop -> left
        }

    /** Shows the card for [next] at [secondsLeft], or takes it away. */
    private fun render(next: NextUp?, secondsLeft: Int) {
        offered = next
        local.update { it.copy(upNext = next?.let { card -> cardOf(card, secondsLeft) }) }
    }

    /** The countdown ran out, or the episode ended: plays the next, unless nobody has touched in a while. */
    private fun advance(next: NextUp) {
        render(null, 0)
        if (autoPlayed >= STILL_WATCHING_AFTER) {
            controller.pause()
            asking = next
            local.update { it.copy(stillWatching = StillWatchingUi(next.series, next.video.title, autoPlayed)) }
        } else {
            autoPlayed++
            play(next)
        }
    }

    private fun play(next: NextUp) {
        val asked = StartMarks.at(services.time.markNow())
        scope.launch {
            val playback = services.preferences.preferences.first().playback
            val choice = next.release.release.toChosen(next.video.id, request.title, playback, asked)
            session.begin(choice, next.video.id, StartAt.Beginning)
        }
    }

    /** The card's Play: now, without waiting for the countdown. */
    fun playNow() {
        val next = offered ?: return
        render(null, 0)
        play(next)
    }

    /** "Watch credits": the countdown is off until the film leaves its credits. */
    fun watchCredits() {
        watchingCredits = true
        render(null, 0)
    }

    /** The answer to "still watching?": yes plays the next episode, no leaves the film paused where it is. */
    fun answerStillWatching(keep: Boolean) {
        val next = asking ?: return
        asking = null
        local.update { it.copy(stillWatching = null) }
        if (keep) play(next)
    }
}

/** The next episode, [videoId], and the [release] found for it. */
internal class FoundNext(val videoId: String, val release: EpisodeRelease)

/**
 * Gets [release]'s start of the next episode, [videoId], ready while this one plays: its subtitles and what it is, and,
 * when it opens without a debrid service fetching it and the storage buffer keeps it, its link, header, index and first
 * seconds (only the link, header and index on a metered network). This near the credits the episode playing has its
 * buffer full, so the few megabytes don't starve it.
 */
private suspend fun PlayerServices.warmNext(request: PlayerRequest, videoId: String, release: Release) {
    val choice = release.toChosen(videoId, request.title, preferences.preferences.first().playback)
    lookups.warm(request.type, choice)
    val start = playbackRequestOf(choice, null, 0)?.takeIf { release.opensWithoutFetching && warmer.keeps(it) }
    if (start != null) {
        warmer.warm(start, if (network.isMetered.first()) WarmDepth.Index else WarmDepth.Start, besidePlayer = true)
    }
}

/** What one second of the credits does. */
private enum class Tick {
    /** The film went back before its credits: the countdown starts over. */
    Reset,
    Hide,

    /** Paused in the credits: the card stays, the count does not move. */
    Show,
    Count,
    Advance,

    /** The sleep timer ends this episode: nothing follows. */
    Stop,
}

private fun tickOf(inCredits: Boolean, sleeping: Boolean, watching: Boolean, status: PlaybackStatus, left: Int): Tick =
    when {
        !inCredits -> Tick.Reset
        sleeping -> if (status == PlaybackStatus.Ended) Tick.Stop else Tick.Hide
        watching -> Tick.Hide
        status == PlaybackStatus.Ended -> Tick.Advance
        status != PlaybackStatus.Playing -> Tick.Show
        left == 0 -> Tick.Advance
        else -> Tick.Count
    }
