package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.OpenedFile
import codes.afk.velvet.core.addons.isPlaceholder
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.StartMarks
import codes.afk.velvet.core.data.saidLengthOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerState
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "Placeholder"
private const val BYTES_PER_MB = 1_000_000

/** The most releases the player opens by itself, one after another, before it leaves the choice to the viewer. */
internal const val MAX_TRIES = 4

/** What becomes of a release that opened a placeholder clip. */
internal enum class PlaceholderStage {
    /** What plays, or is starting, isn't known to be one. */
    None,

    /** The clip is gone and the next release is being found: the start screen stays. */
    MovingOn,

    /** There is no other release to open by itself: the failure card speaks. */
    NoneLeft,
}

/**
 * Looks at every file the player opens, as soon as its length is known (before its first frame). A clip an add-on gave
 * in place of the video ([isPlaceholder]) is stopped at once ([PlayerController.discard]), kept in mind
 * ([codes.afk.velvet.core.data.Placeholders]) and left for the next best release, at the place the viewer wanted: only
 * one whose opening makes no service fetch anything, never one tried before, [MAX_TRIES] at most. Once the next one
 * plays, a short note says so. A placeholder seen before that the viewer chooses by hand plays, and nothing of it is
 * saved ([PlayingVideo.placeholder]).
 */
internal class PlaceholderModel(
    private val request: PlayerRequest,
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
) {
    /** The releases that opened placeholders since the viewer's own start, by their links: in memory, never logged. */
    private val tried = mutableListOf<StreamSource>()

    /** What the player went on to by itself; null once it played, or when the viewer started what plays. */
    private var movedTo: ChosenStream? = null

    suspend fun run(): Unit = coroutineScope {
        // The meta says how long the video is: on its way before the file's length is.
        launch { session.detail() }
        launch { controller.state.map(PlayerState::openedFile).distinctUntilChanged().filterNotNull().collect(::look) }
        launch { sayOnceNextPlays() }
        launch { putNoteAwayOnceSeen() }
    }

    private suspend fun look(opened: OpenedFile) {
        val playing = session.playing.value ?: return
        val choice = playing.choice
        val said = saidLengthOf(request.type, playing.videoId, session.detail())
        val stated = choice.release?.sizeBytes ?: choice.stream.hints.videoSize
        when {
            // The viewer moved on while the meta was read.
            session.playing.value?.choice !== choice -> Unit
            !isPlaceholder(opened, stated, said) -> isReal(choice)
            choice.byHand && choice.isSeen() -> session.mark(placeholder = true)
            else -> moveOn(playing, opened, stated)
        }
    }

    private fun isReal(choice: ChosenStream) {
        tried.clear()
        services.placeholders.remove(choice)
        session.mark(placeholder = false)
    }

    private fun ChosenStream.isSeen(): Boolean = release?.let { it in services.placeholders.seen(videoId) } == true

    private fun moveOn(playing: PlayingVideo, opened: OpenedFile, stated: Long?) {
        val left = StartMarks.at(services.time.markNow())
        if (playing.choice !== movedTo) tried.clear()
        tried += playing.choice.stream.source
        services.logger.debug(TAG, "${wordsOf(opened, stated)} is a placeholder clip, not the video (${tried.size})")
        services.placeholders.add(playing.choice)
        session.mark(placeholder = true)
        val at = session.wanted
        controller.discard()
        local.update { it.copy(placeholder = PlaceholderStage.MovingOn, hasPlayed = false, resume = null) }
        session.beginFound(playing.videoId, at) { next(playing, left) }
    }

    /** The next release to open by itself in place of [playing]'s; with none, the failure card takes over. */
    private suspend fun next(playing: PlayingVideo, left: StartMarks): ChosenStream? {
        val found =
            if (tried.size > MAX_TRIES) null
            else services.releases.afterPlaceholders(request.type, playing.videoId, tried.toList())
        if (found == null) {
            services.logger.debug(TAG, "no other release to open by itself")
            // The card's buttons need the remote's keys, which a hidden screen's controls would take.
            local.update { it.copy(placeholder = PlaceholderStage.NoneLeft, controlsVisible = true) }
            return null
        }
        val playback = services.preferences.preferences.first().playback
        return found.toChosen(playing.videoId, playing.choice.title, playback, left).also { movedTo = it }
    }

    private suspend fun sayOnceNextPlays() {
        controller.state
            .map { it.status == PlaybackStatus.Playing }
            .distinctUntilChanged()
            .collect { plays ->
                val video = session.playing.value?.takeUnless { it.placeholder }
                if (plays && video != null && video.choice === movedTo) {
                    movedTo = null
                    val note = PlaceholderNoteUi(episode = request.type == ContentType.Series)
                    local.update { it.copy(placeholderNote = note) }
                }
            }
    }

    private suspend fun putNoteAwayOnceSeen() {
        combine(local, controller.state) { local, engine -> local.placeholderNote to local.showsOnlyFilm(engine) }
            .distinctUntilChanged()
            .collectLatest { (note, inView) ->
                if (note != null && inView) {
                    delay(NOTICE_MILLIS)
                    local.update { it.copy(placeholderNote = null) }
                }
            }
    }
}

/** What the player has opened, once its length is known; null for a stream that adapts or is live, never judged. */
private fun PlayerState.openedFile(): OpenedFile? {
    val ms = durationMs ?: return null
    return file?.let { OpenedFile(ms.milliseconds, it.sizeBytes) }
}

/** "a file of 30s and 5 MB, stated as 8000 MB": for the log, which names no file. */
private fun wordsOf(opened: OpenedFile, stated: Long?): String {
    val size = opened.sizeBytes?.let { " and ${it / BYTES_PER_MB} MB" }.orEmpty()
    val said = stated?.let { ", stated as ${it / BYTES_PER_MB} MB," }.orEmpty()
    return "a file of ${opened.duration}$size$said"
}
