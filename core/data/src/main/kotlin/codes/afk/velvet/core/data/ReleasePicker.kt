package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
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
) {
    /**
     * The release Play starts for [videoId] (a movie id, or an episode id such as `tt0903747:1:1`): the first ranked
     * one as soon as any has arrived, not waiting for slower add-ons. Null once every add-on has answered without one
     * the player can open. Reading and ranking the releases runs off the main thread.
     */
    public suspend fun best(type: ContentType, videoId: String): Release? {
        val viewing = viewings.viewing(type, videoId).first()
        return streams
            .streams(type, videoId)
            .map { results -> results.ranked(viewing, device) to results.sources.isComplete }
            .flowOn(defaultDispatcher)
            .firstOrNull { (ranked, complete) -> ranked.isNotEmpty() || complete }
            ?.first
            ?.firstOrNull()
    }

    /**
     * Hands [release] of [videoId] (of the title called [title]) to the player, with the subtitles the add-on offered
     * with it and the viewer's languages. Call it right before opening the player. [tapped] is when the viewer asked
     * for the start (null: now).
     */
    public suspend fun hand(
        type: ContentType,
        videoId: String,
        title: String,
        release: Release,
        tapped: ComparableTimeMark? = null,
    ) {
        val now = time.markNow()
        val choice =
            release.toChosen(videoId, title, preferences.preferences.first().playback, StartMarks(tapped ?: now, now))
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
     * Starts again the release the player last played of [videoId], while it is still in memory: true when it is, and
     * the player can open with it.
     */
    public fun handAgain(videoId: String): Boolean {
        val held = chosen.get(videoId) ?: return false
        chosen.set(held.askedAgain(StartMarks.at(time.markNow())))
        return true
    }
}
