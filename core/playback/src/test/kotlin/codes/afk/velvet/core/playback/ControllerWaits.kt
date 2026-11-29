package codes.afk.velvet.core.playback

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.ConditionVariable
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.robolectric.RobolectricUtil
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import org.robolectric.shadows.ShadowLooper

// The waits of the player tests, on the player's clock (issues #83 and #94).

/** Markers in a row that must find nothing moved, for a margin over the one that settles it. */
private const val STILL_ROUNDS = 2

/** A marker hands the clock its trip to the player's thread and its trip back. */
private const val MARKER_MESSAGES = 2

/**
 * Runs the main looper until [condition] holds, and fails, saying it waited for [what]:
 * - after [timeoutMs] of the player's clock (issue #83). The waits of Media3's `TestPlayerRunHelper` and
 *   `RobolectricUtil`'s defaults time out on the wall clock, which jumps when the machine sleeps mid-test, so a test
 *   failed for a moment it never saw. The player's clock moves only as the player does.
 * - at once when nothing more can happen (issue #94, [Stillness]): with the player's clock stopped, the timeout would
 *   never come, and a broken test would hang instead of failing.
 *
 * Every wait of the player tests goes through here.
 */
@OptIn(UnstableApi::class)
internal fun ControllerHarness.runUntil(
    what: String,
    timeoutMs: Long = RobolectricUtil.DEFAULT_TIMEOUT_MS,
    condition: () -> Boolean,
) {
    val stillness = Stillness(player, clock)
    try {
        RobolectricUtil.runMainLooperUntil({ condition() || stillness.settled() }, timeoutMs, player.clock)
    } catch (e: TimeoutException) {
        throw AssertionError("waited $timeoutMs ms of the player's clock for $what; ${playerWords()}", e)
    }
    if (!condition()) {
        throw AssertionError("waited for $what, which can no longer come: nothing is left to happen; ${playerWords()}")
    }
}

internal fun ControllerHarness.runUntilState(@Player.State state: Int) =
    runUntilWithoutErrors("the state ${stateName(state)}") { player.playbackState == state }

internal fun ControllerHarness.runUntilFirstFrame() = runUntilWithoutErrors("the first frame") { drewFirstFrame }

/** Until the player has failed; the error it failed with. */
internal fun ControllerHarness.runUntilError(): PlaybackException {
    runUntil("a player error") { player.playerError != null }
    return checkNotNull(player.playerError)
}

/** Until the player's thread has handled everything asked of it so far, and the main looper what it said back. */
@OptIn(UnstableApi::class)
internal fun ControllerHarness.runUntilCommandsHandled() {
    val done = AtomicBoolean(false)
    val back = player.clock.createHandler(Looper.getMainLooper(), null)
    player.clock.createHandler(player.playbackLooper, null).post { back.post { done.set(true) } }
    runUntil("the player's thread to handle what it was asked") { done.get() }
}

/**
 * Plays to [positionMs] and stops exactly there: the film stands still once this returns (issue #83).
 *
 * Media3's own `playUntilPosition` leaves the film playing on the player's thread, so where a test then finds the
 * playhead depends on how busy the machine is. Here the player's thread waits at the position until the pause has been
 * asked for, and the main looper waits until the player's thread is done with that moment. In between, the player's
 * clock is never free to move on to another thread's message (it would skip ahead, up to a second, to deliver one, and
 * the film with it), so the pause is the next thing the player does, at the position asked for.
 */
@OptIn(UnstableApi::class)
internal fun ControllerHarness.playToAndStop(positionMs: Long) {
    val paused = AtomicBoolean(false)
    player
        .createMessage { _, _ ->
            val pauseAsked = ConditionVariable()
            val momentDone = CountDownLatch(1)
            // Runs on the player's thread after this message, and after the clock's bookkeeping for it.
            Handler(player.playbackLooper).post { momentDone.countDown() }
            player.clock.createHandler(Looper.getMainLooper(), null).post {
                controller.pause()
                paused.set(true)
                pauseAsked.open()
                momentDone.await()
            }
            player.clock.onThreadBlocked()
            pauseAsked.block()
        }
        .setPosition(positionMs)
        .send()
    val budgetMs = positionMs - player.currentPosition + RobolectricUtil.DEFAULT_TIMEOUT_MS
    controller.play()
    // A player that fails on the way stops its clock, and would never reach the position.
    runUntil("the film to reach $positionMs ms", budgetMs) { paused.get() || player.playerError != null }
    player.playerError?.let { throw it }
    runUntilCommandsHandled()
}

/**
 * Like [runUntil], and fails on an error the player reports meanwhile, as Media3's waits for a state or a frame do: a
 * fatal error at once, a non-fatal load, codec, sink or DRM error when the wait ends.
 */
@OptIn(UnstableApi::class)
private fun ControllerHarness.runUntilWithoutErrors(what: String, condition: () -> Boolean) {
    val errors = ErrorWatch()
    player.addListener(errors)
    player.addAnalyticsListener(errors)
    try {
        runUntil(what) { errors.fatal != null || condition() }
    } finally {
        player.removeListener(errors)
        player.removeAnalyticsListener(errors)
    }
    errors.rethrow()
}

private fun ControllerHarness.playerWords() =
    "the player is ${stateName(player.playbackState)} at ${player.currentPosition} ms, " +
        "${if (player.playWhenReady) "playing" else "paused"}, error ${player.playerError?.errorCodeName}"

private fun stateName(@Player.State state: Int): String =
    when (state) {
        Player.STATE_IDLE -> "IDLE"
        Player.STATE_BUFFERING -> "BUFFERING"
        Player.STATE_READY -> "READY"
        Player.STATE_ENDED -> "ENDED"
        else -> "state $state"
    }

/**
 * Whether nothing more can happen: twice running, a marker sent through the player's thread came back to an idle main
 * looper, a player's clock where it was when the marker left, and no message handed to the clock meanwhile but the
 * marker's own two. The clock holds every message for the player's threads and sends the next due one as soon as the
 * one before is handled, so a marker comes back only after all that was due before it; anything those messages started
 * would have handed the clock more; and a message due a little later (up to a second) moves the clock to its time,
 * which the clock's own bookkeeping does on the main looper before it is idle. A player with work ahead of it moves its
 * clock, and its wait runs out on it instead.
 */
@OptIn(UnstableApi::class)
private class Stillness(private val player: ExoPlayer, private val clock: CountingFakeClock) {
    private var marker: AtomicBoolean? = null
    private var sentAtMs = 0L
    private var handedBeforeSend = 0L
    private var stillRounds = 0

    fun settled(): Boolean {
        val back = marker
        // Nothing is judged until a marker is back and the main looper has run what came with it.
        if (back == null) send()
        if (back == null || !back.get() || !mainLooperIdle()) return false
        val still = clock.elapsedRealtime() == sentAtMs && clock.messagesHanded == handedBeforeSend + MARKER_MESSAGES
        stillRounds = if (still) stillRounds + 1 else 0
        if (stillRounds < STILL_ROUNDS) send()
        return stillRounds >= STILL_ROUNDS
    }

    private fun send() {
        val back = AtomicBoolean(false)
        marker = back
        // Read before the marker goes: a message another thread hands the clock meanwhile then counts against it.
        sentAtMs = clock.elapsedRealtime()
        handedBeforeSend = clock.messagesHanded
        val main = clock.createHandler(Looper.getMainLooper(), null)
        clock.createHandler(player.playbackLooper, null).post { main.post { back.set(true) } }
    }

    // Idle as Media3's loop sees it: it runs a task only once the task is due within its allowance.
    private fun mainLooperIdle(): Boolean {
        val next = ShadowLooper.shadowMainLooper().nextScheduledTaskTime
        return next.isZero || next.toMillis() > SystemClock.elapsedRealtime() + RobolectricUtil.DEFAULT_MAX_TIME_DIFF_MS
    }
}

/** Media3's fake clock, counting the messages handed to it: the harness tells from the count when nothing came. */
@OptIn(UnstableApi::class)
internal class CountingFakeClock : FakeClock(/* isAutoAdvancing= */ true) {
    private val handed = AtomicLong()

    val messagesHanded: Long
        get() = handed.get()

    override fun addPendingHandlerMessage(message: HandlerMessage) {
        handed.incrementAndGet()
        super.addPendingHandlerMessage(message)
    }
}

/** The errors the player reports while a test waits, kept the way Media3's own waits keep them. */
@OptIn(UnstableApi::class)
private class ErrorWatch : Player.Listener, AnalyticsListener {
    var fatal: PlaybackException? = null
        private set

    private val nonFatal = mutableListOf<Exception>()

    override fun onPlayerError(error: PlaybackException) {
        fatal = error
    }

    override fun onLoadError(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        error: IOException,
        wasCanceled: Boolean,
    ) {
        nonFatal += error
    }

    override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) {
        nonFatal += audioSinkError
    }

    override fun onAudioCodecError(eventTime: AnalyticsListener.EventTime, audioCodecError: Exception) {
        nonFatal += audioCodecError
    }

    override fun onVideoCodecError(eventTime: AnalyticsListener.EventTime, videoCodecError: Exception) {
        nonFatal += videoCodecError
    }

    override fun onDrmSessionManagerError(eventTime: AnalyticsListener.EventTime, error: Exception) {
        nonFatal += error
    }

    fun rethrow() {
        fatal?.let { throw it }
        if (nonFatal.isNotEmpty()) {
            throw IllegalStateException("the player reported errors while the test waited").apply {
                nonFatal.forEach(::addSuppressed)
            }
        }
    }
}
