package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.model.ContentType
import kotlin.time.ComparableTimeMark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** After this long looking for a release, Play says "Still looking…". */
internal const val STILL_LOOKING_MILLIS = 8_000L

/**
 * Starting a video from the page: the one start under way (a new one replaces it), and what came of it. A start hands
 * the release to the player through [sources] and then says [Starting.Open], which the screen turns into the player.
 */
internal class Starts(
    private val scope: CoroutineScope,
    private val sources: TitleSources,
    private val type: ContentType,
) {
    private val current = MutableStateFlow<Starting?>(null)
    private var job: Job? = null

    /** The start under way or its outcome. */
    val state: StateFlow<Starting?> = current

    /**
     * Starts [videoId] of the title called [title] with what [pick] chooses of [releases] as soon as they are decided:
     * the first row of the sources list, unless it is a placeholder ([VideoSources.forPlay]) or Play's warm-up found it
     * dead (see [playPick]). With none once every add-on has answered, an episode says [Starting.NothingToPlay]; Play
     * says so itself ([PlayStatus.NothingToPlay]) when [playsSaySo]. The start's timeline runs from now, the tap. With
     * [resume] (the viewer tapped Resume) the player plays from the saved place without asking. [pick] chooses once
     * [decided] says the releases are far enough in (by default once one is there, or none can come).
     */
    fun best(
        videoId: String,
        title: String,
        releases: Flow<VideoSources>,
        playsSaySo: Boolean,
        resume: Boolean = false,
        decided: (VideoSources) -> Boolean = { it.isDecided },
        pick: (VideoSources) -> Release? = { it.forPlay.firstOrNull() },
    ) {
        val tapped = sources.tapped()
        replace {
            current.value = Starting.Finding(videoId)
            val slow = launch {
                delay(STILL_LOOKING_MILLIS)
                current.update { if (it is Starting.Finding && it.videoId == videoId) it.copy(slow = true) else it }
            }
            val best = releases.firstOrNull(decided)?.let(pick)
            slow.cancel()
            when {
                best != null -> open(videoId, title, best, tapped, resume)
                playsSaySo -> current.value = null
                else -> current.value = Starting.NothingToPlay(videoId)
            }
        }
    }

    /** Starts [release] of [videoId], chosen from the sources. */
    fun chosen(videoId: String, title: String, release: Release) {
        val tapped = sources.tapped()
        replace { open(videoId, title, release, tapped, resume = false, byHand = true) }
    }

    /** The screen opened the player for [Starting.Open], or the viewer dismissed [Starting.NothingToPlay]. */
    fun handled() {
        current.update { it as? Starting.Finding }
    }

    private suspend fun open(
        videoId: String,
        title: String,
        release: Release,
        tapped: ComparableTimeMark,
        resume: Boolean,
        byHand: Boolean = false,
    ) {
        sources.choose(type, videoId, title, release, tapped, byHand)
        current.value = Starting.Open(videoId, resume)
    }

    private fun replace(block: suspend CoroutineScope.() -> Unit) {
        job?.cancel()
        job = scope.launch(block = block)
    }
}
