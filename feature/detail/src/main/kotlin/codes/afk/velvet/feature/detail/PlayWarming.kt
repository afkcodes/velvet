package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.opensWithoutFetching
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.NetworkMonitor
import codes.afk.velvet.core.data.NotResumed
import codes.afk.velvet.core.data.ResumeMatch
import codes.afk.velvet.core.data.StartLookups
import codes.afk.velvet.core.data.playbackRequestOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.resumeAtMs
import codes.afk.velvet.core.playback.StartWarmer
import codes.afk.velvet.core.playback.WarmDepth
import codes.afk.velvet.core.playback.Warmed
import codes.afk.velvet.core.ui.sources.key
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The page gets Play's start ready once the viewer has stayed this long: they are reading it, not passing through. */
internal const val WARM_AFTER_MILLIS = 2_000L

/** What Play starts now: [release] of [videoId], from [startMs] (where the viewer stopped, else the beginning). */
internal data class PlayStart(val videoId: String, val release: Release, val startMs: Long)

/** The releases of [videoId] the warm-up found dead (refused, or silent), by row key; none for any other video. */
internal data class DeadReleases(val videoId: String? = null, val keys: Set<String> = emptySet()) {
    fun of(video: String): Set<String> = if (video == videoId) keys else emptySet()

    fun with(video: String, key: String): DeadReleases =
        if (video == videoId) copy(keys = keys + key) else DeadReleases(video, setOf(key))
}

/**
 * The release Play starts of [releases] (best first): the first, unless the warm-up found it dead ([dead], by row key);
 * then the next that [qualifies] to be got ready and isn't dead, so the next one takes over before the tap. When none
 * does, the first still: Play never jumps to a release that may make a debrid service download it, and the player's own
 * recovery takes a link that fails. The sources list keeps its order.
 */
internal fun playPick(releases: List<Release>, dead: Set<String>, qualifies: (Release) -> Boolean): Release? =
    releases.firstOrNull { it.key !in dead && (dead.isEmpty() || qualifies(it)) } ?: releases.firstOrNull()

/** What a start that isn't a Resume of a remembered release finds of one: nothing, so Play's pick stands. */
internal val NoResume: ResumeMatch = ResumeMatch.Instead(NotResumed.NothingRemembered)

/** The release a Resume plays again: the one its video last played on when [resume] found it and it isn't [dead]. */
internal fun resumedOf(resume: ResumeMatch, dead: Set<String>): Release? =
    (resume as? ResumeMatch.Found)?.release?.takeIf { it.key !in dead }

/**
 * What Play starts for [target] once its [sources] are decided: for a Resume, the release its video last played on when
 * [resume] found it (see [resumedOf]); else Play's pick of [VideoSources.forPlay], passing over the releases found
 * [dead] for the next that [qualifies] (for that video) to be got ready. Null before that, while a Resume still waits
 * for its release's add-on, with nothing to start, or when what Play starts is already known dead (nothing left to get
 * ready).
 */
internal fun playStartOf(
    target: PlayTarget?,
    sources: VideoSources?,
    dead: DeadReleases,
    qualifies: (Release, String) -> Boolean,
    resume: ResumeMatch = NoResume,
): PlayStart? {
    val decided = sources?.takeIf { it.videoId == target?.videoId && it.isDecided }
    if (target == null || decided == null || resume == ResumeMatch.Waiting) return null
    val gone = dead.of(target.videoId)
    val release =
        resumedOf(resume, gone)
            ?: playPick(decided.forPlay, gone) { qualifies(it, target.videoId) }?.takeIf { it.key !in gone }
    return release?.let { PlayStart(target.videoId, it, target.progress?.resumeAtMs ?: 0) }
}

/**
 * Gets what Play starts ready while the title page is read: the subtitles and what the video is, which the player looks
 * up before it prepares ([StartLookups]), and, when the release [qualifies], its link, header, index and first seconds
 * from where Play starts ([StartWarmer]; only the link, header and index on a metered network). A release qualifies
 * only when opening it makes no debrid service fetch anything (it is known ready, or its add-on plays without such a
 * service) and the storage buffer keeps its media (a file).
 */
internal class PlayWarming
@Inject
constructor(
    private val warmer: StartWarmer,
    private val lookups: StartLookups,
    private val network: NetworkMonitor,
) {
    fun qualifies(release: Release, videoId: String): Boolean =
        release.opensWithoutFetching &&
            playbackRequestOf(choiceOf(release, videoId, ""), null, 0)?.let(warmer::keeps) == true

    /**
     * What Play picks of [found] (see [playPick]), passing over its placeholders and the releases its warm-up found
     * [dead]; for a Resume, the release its video last played on when [resume] found it (see [resumedOf]).
     */
    fun pick(found: VideoSources, dead: DeadReleases, resume: ResumeMatch = NoResume): Release? =
        resumedOf(resume, dead.of(found.videoId))
            ?: playPick(found.forPlay, dead.of(found.videoId)) { qualifies(it, found.videoId) }

    /**
     * Gets [start] of the title called [title] ready, and returns once it is done or stopped: true when its release
     * turned out dead (its link refused, or silent), and Play should pass it over. Traced as `title.warm`, around the
     * start's own (`warm.dryRun`).
     */
    suspend fun warm(type: ContentType, title: String, start: PlayStart): Boolean =
        tracedAsync("title.warm") {
            val choice = choiceOf(start.release, start.videoId, title)
            lookups.warm(type, choice)
            val request =
                playbackRequestOf(choice, null, start.startMs)?.takeIf {
                    start.release.opensWithoutFetching && warmer.keeps(it)
                } ?: return false
            val depth = if (network.isMetered.first()) WarmDepth.Index else WarmDepth.Start
            val warmed = warmer.warm(request, depth)
            warmed == Warmed.Refused || warmed == Warmed.Silent
        }

    // The viewer's languages don't change what is fetched or where it is stored: the default ones stand in for them.
    private fun choiceOf(release: Release, videoId: String, title: String): ChosenStream =
        release.toChosen(videoId, title, PlaybackPreferences())
}
