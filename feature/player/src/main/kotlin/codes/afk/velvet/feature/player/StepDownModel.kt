package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.PlayingRelease
import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.isBelowHd
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.TrackBitrate
import codes.afk.velvet.core.ui.label
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "StepDown"

/** The notice ("Switched to 1080p to keep playing") goes once it has been in view this long. */
internal const val NOTICE_MILLIS = 4_000L

/** The offer ("Switch to 1080p to keep playing") goes once it has been in view this long, not taken. */
internal const val OFFER_MILLIS = 20_000L

/** Links to these play as streams that adapt to the connection by themselves: HLS and DASH. */
private val AdaptiveExtensions = setOf("m3u8", "mpd")

/** A step down made, for the stats: from [fromHeight] lines to [toHeight] (null: not said), why, and the bitrates. */
internal data class SteppedDown(
    val fromHeight: Int?,
    val toHeight: Int?,
    val cause: StepDownCause,
    /** What the release left needed of the connection, and what the one stepped down to needs, in bits per second. */
    val fromBps: Long,
    val toBps: Long,
)

/** A lighter release offered, not yet taken, and the step it would be. */
private class Offer(val release: Release, val step: SteppedDown)

/** The release [playing] and what it needs, the [speedBps] the connection gives now, and its height (null: unsaid). */
private class Strain(val playing: PlayingRelease, val speedBps: Long, val fromHeight: Int?) {
    /** The step to [lighter], for [cause]: its bitrate is known, as only such a release is chosen. */
    fun stepTo(lighter: Release, cause: StepDownCause): SteppedDown =
        SteppedDown(
            fromHeight,
            lighter.quality.resolution?.height,
            cause,
            fromBps = playing.bitrateBps,
            toBps = lighter.bitrateBps ?: playing.bitrateBps,
        )

    /** "2160p needs 68 Mb/s, the connection gives 22 Mb/s (Connection)": for the log, never a link. */
    fun words(cause: StepDownCause): String =
        "${heightWords(fromHeight)} needs ${megabits(playing.bitrateBps)}, " +
            "the connection gives ${megabits(speedBps)} ($cause)"
}

/**
 * Steps down before a stall: while a film plays, [StallWatch] follows the engine's diagnostics (and the speed samples
 * the ViewModel hands on, [onSpeed]); when it says the connection can't keep up, the add-ons are asked again for a
 * lighter release of the same video ([codes.afk.velvet.core.data.ReleaseFinder.lighterThan]: S1's fit to the speed
 * measured now, the language heard, never a step up). Then, as Settings › Playback › "When the connection can't keep
 * up" says: switch automatically at the same second ([SameSecond], #54's path) with a short notice; ask, with a pill
 * ([take]); or never, and then nothing is watched at all. Below 720p it always asks. Nothing lighter: nothing happens.
 * Every step is logged without a link, and the stats say the last one.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: the diagnostics are collected only while the film plays
internal class StepDownModel(
    private val request: PlayerRequest,
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val sameSecond: SameSecond,
    private val local: MutableStateFlow<Local>,
) {
    private val watch = StallWatch()
    private var offer: Offer? = null
    private val taken = Channel<Offer>(Channel.CONFLATED)

    suspend fun run(): Unit = coroutineScope {
        launch {
            session.playing.collect {
                watch.newMedia()
                offer = null
            }
        }
        launch { for (step in taken) switch(step.release, step.step, notice = false) }
        launch { putAwayOnceSeen() }
        watching().collect { tick -> watch.tick(tick)?.let { cause -> stepDown(cause, tick) } }
    }

    /** A sample of the speed the connection sustains while the player loads (`PlayerController.sustainedSpeed`). */
    fun onSpeed(bitsPerSecond: Long) = watch.speed(services.clock.millis(), bitsPerSecond)

    /** The viewer took the offer: the lighter release plays from where the film is now. */
    fun take() {
        val step = offer ?: return
        offer = null
        taken.trySend(step)
    }

    /** The engine's diagnostics as ticks, while the film plays or waits for data and the setting is not Never. */
    private fun watching(): Flow<WatchTick> =
        combine(
                services.preferences.preferences.map { it.playback.stepDown != StepDownMode.Never },
                controller.state.map { it.status == PlaybackStatus.Playing || it.status is PlaybackStatus.Buffering },
            ) { allowed, going ->
                allowed && going
            }
            .distinctUntilChanged()
            .flatMapLatest { on -> if (on) controller.diagnostics.map(::tickOf) else emptyFlow() }

    private fun tickOf(diagnostics: PlaybackDiagnostics): WatchTick {
        val state = controller.state.value
        val choice = session.playing.value?.choice
        return WatchTick(
            atMs = services.clock.millis(),
            status = state.status,
            positionMs = controller.currentPositionMs(),
            network = diagnostics.network,
            needBps = choice?.release?.bitrateBps ?: measuredBitrateOf(diagnostics),
            file = state.durationMs != null && choice?.isFile == true,
        )
    }

    private suspend fun stepDown(cause: StepDownCause, tick: WatchTick) {
        watch.stepped(tick.atMs)
        val playing = session.playing.value
        val strain = playing?.let { strainOf(it, tick) }
        if (playing != null && strain != null) chooseFor(playing, strain, cause)
    }

    /** What strains the connection now: the release playing, what it needs, the speed and its height; null: unknown. */
    private suspend fun strainOf(playing: PlayingVideo, tick: WatchTick): Strain? {
        val release = playing.choice.release
        val need = tick.needBps
        val speed = watch.liveSpeedBps(tick.atMs) ?: services.speeds.current.first()?.bitsPerSecond
        if (release == null || need == null || speed == null) return null
        val height = release.quality.resolution?.height ?: controller.diagnostics.value.video?.heightPx
        return Strain(PlayingRelease(release, need), speed, height)
    }

    /** Asks the add-ons for a lighter release of what plays, and steps down to it, or offers it, as Settings says. */
    private suspend fun chooseFor(playing: PlayingVideo, strain: Strain, cause: StepDownCause) {
        val heard = controller.state.value.audioTracks.firstOrNull { it.isSelected }?.languageCode
        val lighter =
            services.releases.lighterThan(request.type, playing.videoId, strain.playing, strain.speedBps, heard)
        when {
            lighter == null -> services.logger.debug(TAG, "Nothing lighter to step down to: ${strain.words(cause)}")
            // The viewer moved on (another episode, another release) while the add-ons were asked.
            session.playing.value != playing -> Unit
            else -> act(lighter, strain.stepTo(lighter, cause), strain)
        }
    }

    private suspend fun act(lighter: Release, step: SteppedDown, strain: Strain) {
        val automatic = services.preferences.preferences.first().playback.stepDown == StepDownMode.Automatic
        if (automatic && !lighter.isBelowHd) {
            switch(lighter, step, notice = true)
        } else {
            offer = Offer(lighter, step)
            local.update { it.copy(stepDown = stepDownUiOf(lighter, step.fromHeight, offered = true)) }
            services.logger.debug(TAG, "Offered ${heightWords(step.toHeight)}: ${strain.words(step.cause)}")
        }
    }

    private suspend fun switch(release: Release, step: SteppedDown, notice: Boolean) {
        services.logger.debug(TAG, "Stepped down: ${stepWords(step)}")
        sameSecond.mark()
        watch.newMedia()
        local.update {
            it.copy(
                steppedDown = step,
                stepDown = if (notice) stepDownUiOf(release, step.fromHeight, offered = false) else null,
            )
        }
        sameSecond.swap(release, stepDown = true)
    }

    /**
     * Takes the notice or the offer away once it has been in view long enough: on screen with the controls away while
     * the film plays. The controls coming back starts the wait again.
     */
    private suspend fun putAwayOnceSeen() {
        combine(local, controller.state) { local, engine ->
                local.stepDown to (!local.controlsVisible && engine.status == PlaybackStatus.Playing)
            }
            .distinctUntilChanged()
            .collectLatest { (shown, inView) ->
                if (shown != null && inView) {
                    delay(if (shown.offered) OFFER_MILLIS else NOTICE_MILLIS)
                    if (shown.offered) offer = null
                    local.update { if (it.stepDown == shown) it.copy(stepDown = null) else it }
                }
            }
    }
}

/**
 * What the screen says of a step to [release] from [fromHeight] lines: its height, and whether it is a lighter same.
 */
private fun stepDownUiOf(release: Release, fromHeight: Int?, offered: Boolean): StepDownUi {
    val resolution = release.quality.resolution
    return StepDownUi(
        quality = resolution?.label.orEmpty(),
        sameHeight = resolution != null && resolution.height == fromHeight,
        offered = offered,
    )
}

/**
 * The stats' and the log's words for a step: "2160p → 1080p (connection)"; when the height stays, the bitrates say what
 * changed, "1080p, 3.5 → 2.6 Mb/s (connection)".
 */
internal fun stepWords(step: SteppedDown): String {
    val why =
        when (step.cause) {
            StepDownCause.Connection -> "connection"
            StepDownCause.Stalls -> "stalls"
        }
    val what =
        if (step.fromHeight == step.toHeight) {
            "${heightWords(step.toHeight)}, ${megabitsValue(step.fromBps)} → ${megabits(step.toBps)}"
        } else {
            "${heightWords(step.fromHeight)} → ${heightWords(step.toHeight)}"
        }
    return "$what ($why)"
}

private fun heightWords(height: Int?): String = height?.let { "${it}p" } ?: "unknown height"

/**
 * What the release playing needs of the connection when its own bitrate is unknown: its video's and its sound's
 * bitrates, as the container declares them or as measured since it was prepared; null while the video's is unknown.
 */
internal fun measuredBitrateOf(diagnostics: PlaybackDiagnostics): Long? {
    val video = diagnostics.video?.bitrate?.averageBps() ?: return null
    return video + (diagnostics.audio?.bitrate?.averageBps() ?: 0)
}

private fun TrackBitrate.averageBps(): Long? = declaredAverageBps?.toLong() ?: measured?.averageBps

/** A file played whole, not a stream that adapts by itself (its link names a playlist or a manifest). */
private val ChosenStream.isFile: Boolean
    get() {
        val url = (stream.source as? StreamSource.Url)?.url ?: return false
        val name = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        return name.substringAfterLast('.', "").lowercase() !in AdaptiveExtensions
    }
