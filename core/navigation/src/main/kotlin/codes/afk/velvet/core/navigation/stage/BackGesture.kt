package codes.afk.velvet.core.navigation.stage

import androidx.navigationevent.NavigationEvent
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.FingerSpeed
import codes.afk.velvet.core.designsystem.motion.Poses
import kotlin.math.abs

/**
 * One back gesture. It takes the page from where it stood when the gesture began, so a page caught coming in does not
 * jump. The finger's own travel moves it where the system reports one; the gesture's progress otherwise.
 */
internal class BackGesture(
    val page: PageSlot,
    val tab: Boolean,
    private val startX: Float,
    val startArrival: Float,
    val dir: Int,
) {
    val speed = FingerSpeed()
    var movedDp: Float = 0f
    var answered: Boolean = false

    fun movedPx(event: NavigationEvent, width: Float): Float =
        if (event.touchX != 0f || startX != 0f) abs(event.touchX - startX) else event.progress * width
}

/**
 * A back gesture has moved: the page follows the finger 1:1. A pushed page slides back toward the right, uncovering the
 * one under it as it comes back from −118 dp; a tab's root fades and slides toward where the first tab is. Under
 * reduced motion the page only fades, a cross-fade by the finger.
 */
internal suspend fun StageState.backMoved(event: NavigationEvent, nowMs: Long) {
    val page = top
    if (page == null || widthPx <= 0f) return
    val going = gesture ?: startGesture(page, event)
    if (!going.answered) follow(page, going, event, nowMs)
}

private suspend fun StageState.follow(page: PageSlot, going: BackGesture, event: NavigationEvent, nowMs: Long) {
    val moved = going.movedPx(event, widthPx)
    val dp = with(density) { moved.toDp().value }
    going.speed.moved(dp, nowMs)
    going.movedDp = dp
    val p = (moved / widthPx).coerceIn(0f, 1f)
    when {
        reduced -> page.fade.snapTo(1f - p)
        going.tab -> {
            page.fade.snapTo(1f - p)
            page.slide.snapTo(going.dir * Poses.TabX.value * p)
        }
        else -> page.arrival.snapTo((going.startArrival - p).coerceIn(0f, 1f))
    }
}

private fun StageState.startGesture(page: PageSlot, event: NavigationEvent): BackGesture {
    val shown = entries
    val dir = if (shown == null) 1 else tabDirection(shown.visible.first().place.root, page.place.root, shown.roots)
    page.opening?.cancel()
    // The page is the finger's now: whatever is in the air comes down where it stands.
    flights.landNow()
    return BackGesture(page, page.place.depth == 0, event.touchX, page.arrival.value, dir).also { gesture = it }
}

/** The dispatcher has gone quiet. */
internal fun StageState.backIdle() {
    val going = gesture ?: return
    if (going.answered) gesture = null
}

/** The finger came off short and the system took it back. */
internal fun StageState.backCancelled() {
    val going = gesture ?: return
    going.answered = true
    returnFrom(going)
}

/**
 * The system says back. A key says so with no gesture at all, and goes; a swipe goes past Uta's 130 dp or .45 dp/ms, on
 * [Feels.BackOut] with the finger's speed, and returns short of both on [Feels.BackReturn].
 */
internal fun StageState.backCompleted(goBack: () -> Unit) {
    val going = gesture
    if (going != null) going.answered = true
    val goesOut =
        backGoesOut(going?.movedDp, going?.speed?.speed ?: 0f, Poses.BackOutDistance.value, Poses.BACK_OUT_SPEED)
    if (!goesOut && going != null) {
        returnFrom(going)
        return
    }
    if (going != null && going.movedDp > 0f) {
        val left = with(density) { widthPx.toDp().value } - going.movedDp
        handed = StageState.Handed(Feels.BackOut, Feels.handedVelocity(going.speed.speed, left))
    }
    goBack()
}

private fun StageState.returnFrom(going: BackGesture) {
    val page = going.page
    val v = Feels.handedVelocity(going.speed.speed, going.movedDp)
    when {
        reduced -> launchNow { page.fade.snapTo(1f) }
        going.tab -> {
            launchNow {
                page.fade.animateTo(1f, Feels.BackReturn.progress(), initialVelocity = (1f - page.fade.value) * v)
            }
            launchNow { page.slide.animateTo(0f, Feels.BackReturn.spec(Poses.BODY_REST_DP)) }
        }
        else ->
            launchNow {
                page.arrival.animateTo(
                    1f,
                    Feels.BackReturn.progress(),
                    initialVelocity = (1f - page.arrival.value) * v,
                )
            }
    }
}
