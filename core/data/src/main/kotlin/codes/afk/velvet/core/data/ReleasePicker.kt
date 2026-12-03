package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlayedRelease
import javax.inject.Inject
import kotlin.time.ComparableTimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * How every Play button picks what to play, so the viewer never has to choose: the releases of the video, ranked for
 * their preferred quality, the connection and what this device plays ([StreamResults.ranked], `rankReleases`), and the
 * first of them, handed to the player. A title's page shows the same ranked list as its sources, so what it marks "Play
 * picks this" is what Play starts.
 *
 * Handing a release over also marks when the start was asked for and its release chosen ([StartMarks]), and asks for
 * what the player looks up before it prepares ([StartLookups.warm]), so that is on its way while the player opens.
 *
 * A Resume ([resume]) plays the release the video last played on instead, when it still can ([resumeMatchOf]). Neither
 * picks a placeholder seen of the video ([Placeholders]) while there is another that opens without a download.
 */
public class ReleasePicker
@Inject
constructor(
    private val streams: StreamRepository,
    private val preferences: PreferencesRepository,
    private val chosen: ChosenStreamHolder,
    private val device: PlaybackCapabilities,
    private val viewings: ViewingLoader,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val lookups: StartLookups,
    private val time: TimeSource.WithComparableMarks,
    private val choices: PlayerChoicesRepository,
    private val logger: Logger,
    private val placeholders: Placeholders,
) {
    /**
     * The release Play starts for [videoId] (a movie id, or an episode id such as `tt0903747:1:1`): the first ranked
     * one ([forPlay]) as soon as any has arrived, not waiting for slower add-ons. Null once every add-on has answered
     * without one the player can open. Reading and ranking the releases runs off the main thread.
     */
    public suspend fun best(type: ContentType, videoId: String): Release? {
        val viewing = viewings.viewing(type, videoId).first()
        val seen = placeholders.seen(videoId)
        return streams
            .streams(type, videoId)
            .map { results -> results.ranked(viewing, device) to results.sources.isComplete }
            .flowOn(defaultDispatcher)
            .firstOrNull { (ranked, complete) -> ranked.without(seen).isNotEmpty() || complete }
            ?.first
            ?.forPlay(seen)
            ?.firstOrNull()
    }

    /**
     * Hands [release] of [videoId] (of the title called [title]) to the player, with the subtitles the add-on offered
     * with it and the viewer's languages. Call it right before opening the player. [tapped] is when the viewer asked
     * for the start (null: now); [byHand] says they chose this release from the sources.
     */
    public suspend fun hand(
        type: ContentType,
        videoId: String,
        title: String,
        release: Release,
        tapped: ComparableTimeMark? = null,
        byHand: Boolean = false,
    ) {
        val now = time.markNow()
        val playback = preferences.preferences.first().playback
        val choice = release.toChosen(videoId, title, playback, StartMarks(tapped ?: now, now), byHand)
        chosen.set(choice)
        lookups.warm(type, choice)
    }

    /** Now, on the clock a start's timeline is measured with: when the viewer asked for a start that [hand] makes. */
    public fun markTap(): ComparableTimeMark = time.markNow()

    /**
     * Picks the best release of [videoId] and hands it to the player: true when there was one, so the player can open.
     */
    public suspend fun start(type: ContentType, videoId: String, title: String): Boolean {
        val tapped = markTap()
        val release = best(type, videoId) ?: return false
        hand(type, videoId, title, release, tapped)
        return true
    }

    /**
     * Picks what a Resume of [videoId] plays and hands it to the player: the release it last played on when the add-ons
     * still offer it, it plays here and it is not known to need a download ([resumeMatchOf]), waiting for its add-on's
     * answer; else what Play would pick, and the log says why (naming no file). True when there was one to hand over.
     */
    public suspend fun resume(type: ContentType, videoId: String, title: String): Boolean {
        val tapped = markTap()
        val release = resumed(type, videoId) ?: return false
        hand(type, videoId, title, release, tapped)
        return true
    }

    private suspend fun resumed(type: ContentType, videoId: String): Release? {
        val played = choices.choices.first().releases[videoId]
        return if (played == null) best(type, videoId) else resumedOn(type, videoId, played)
    }

    private suspend fun resumedOn(type: ContentType, videoId: String, played: PlayedRelease): Release? {
        val viewing = viewings.viewing(type, videoId).first()
        val seen = placeholders.seen(videoId)
        val (ranked, match) =
            streams
                .streams(type, videoId)
                .map { results ->
                    val ranked = results.ranked(viewing, device)
                    ranked to resumeMatchOf(played, results, ranked, device, seen)
                }
                .flowOn(defaultDispatcher)
                .firstOrNull { (_, match) -> match != ResumeMatch.Waiting }
                ?: (emptyList<Release>() to ResumeMatch.Waiting)
        return when (match) {
            is ResumeMatch.Found -> match.release
            is ResumeMatch.Instead ->
                ranked.forPlay(seen).firstOrNull().also {
                    logger.debug(TAG, "resume: ${match.why.words}; Play's pick plays")
                }
            ResumeMatch.Waiting -> ranked.forPlay(seen).firstOrNull()
        }
    }

    /**
     * Starts again the release the player last played of [videoId], while it is still in memory and isn't a placeholder
     * seen: true when it is, and the player can open with it.
     */
    public fun handAgain(videoId: String): Boolean {
        val seen = placeholders.seen(videoId)
        val held = chosen.get(videoId)?.takeUnless { it.release?.let { release -> release in seen } == true }
        if (held == null) return false
        chosen.set(held.askedAgain(StartMarks.at(time.markNow())))
        return true
    }
}

private const val TAG = "ReleasePicker"
