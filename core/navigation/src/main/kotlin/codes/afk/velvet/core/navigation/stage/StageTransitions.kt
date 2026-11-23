package codes.afk.velvet.core.navigation.stage

import androidx.compose.runtime.withFrameNanos
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.Poses

// How one page gives way to another, as Uta's stage does: each is a new target for a value a page already has, so a
// transition caught in flight goes on from where it stands.

/**
 * A page pushed: it comes in from the right on [Feels.Nav]; the one under it goes to −118 dp on the same value. The
 * card tapped to open it flies into its hero, on its own spring, from the first frame on time.
 */
internal fun StageState.push(from: PageSlot, to: PageSlot, fresh: Boolean) {
    from.above = to
    to.leaving = false
    to.above = null
    stack = stack.filter { it !== to } + to
    becomeTop(to)
    starting = {
        if (reduced) {
            flights.forgetTaken()
            launchNow { to.arrival.snapTo(1f) }
        } else {
            to.opening?.cancel()
            to.opening = launchNow {
                if (fresh) awaitFramesOnTime()
                launchNow { flights.pushed(to.flight) }
                launchNow { to.arrival.animateTo(1f, Feels.Nav.progress()) }
                if (fresh) launchNow { to.parts.enter(Poses.PARTS_WAIT_MS) }
            }
        }
    }
}

/**
 * A page just composed is slow to reach the screen: its first frames compose, measure and upload its pictures, and a
 * spring started under that is well along before its first frame shows (Uta measured a page first appearing 45 % of the
 * way in). So a page's arrival starts from the first frame that came on time: a few frames at the most.
 */
private suspend fun awaitFramesOnTime() {
    var last = withFrameNanos { it }
    repeat(FRAMES_TO_SETTLE) {
        val now = withFrameNanos { it }
        val gap = now - last
        last = now
        if (gap < FRAME_ON_TIME_NS) return
    }
}

/**
 * A page popped: it goes back to the right, on [Feels.Nav] or on the spring and speed a let-go finger handed it, and
 * the picture that flew into its hero flies home to its card, if both are in view.
 */
internal fun StageState.pop(from: PageSlot, to: PageSlot) {
    from.opening?.cancel()
    // What was between them on their stack goes with no motion of its own. Another tab's page stays, under them.
    val others = stack.filter { it !== to && it !== from }
    val between = others.filter { it.place.root == to.place.root && it.place.depth > to.place.depth }
    between.forEach { it.leaving = true }
    to.above = from
    to.leaving = false
    stack = others.filter { it !in between } + to + from
    from.leaving = true
    becomeTop(to)
    val hand = handed
    handed = null
    starting = {
        launchNow {
            when {
                reduced -> from.arrival.snapTo(0f)
                hand != null ->
                    from.arrival.animateTo(
                        0f,
                        hand.feel.progress(),
                        initialVelocity = -from.arrival.value * hand.velocity,
                    )
                else -> from.arrival.animateTo(0f, Feels.Nav.progress())
            }
        }
        if (!reduced) flights.popped(from.flight, to.flight)
    }
}

/** Another tab: it fades in over the last and slides 16 dp from its side; back to a tab still going, it turns back. */
internal fun StageState.tab(from: PageSlot, to: PageSlot, dir: Int, fresh: Boolean) {
    val pages = stack
    val at = pages.indexOf(to)
    val turningBack = at >= 0 && at >= lowestShown && at < pages.lastIndex
    val above = if (turningBack) pages.drop(at + 1) else emptyList()
    if (!turningBack) stack = pages.filter { it !== to } + to
    becomeTop(to)
    val hand = handed
    handed = null
    starting = {
        flights.forgetTaken()
        when {
            reduced ->
                launchNow {
                    to.fade.snapTo(1f)
                    to.slide.snapTo(0f)
                }
            turningBack -> turnBack(above, to, dir, hand)
            else -> changeTab(from, to, dir, fresh)
        }
    }
}

/** Back to a tab that is still fading out: what came over it fades away the way it came. */
private fun StageState.turnBack(above: List<PageSlot>, to: PageSlot, dir: Int, hand: StageState.Handed?) {
    above.forEach { page ->
        page.fadingOut = true
        launchNow { page.fade.animateTo(0f, (hand?.feel ?: Feels.Fade).progress()) }
        launchNow { page.slide.animateTo(-dir * Poses.TabX.value, Feels.Nav.spec(Poses.BODY_REST_DP)) }
    }
    launchNow { to.slide.animateTo(0f, Feels.Nav.spec(Poses.BODY_REST_DP)) }
}

/** The new tab fades in on [Feels.Fade] and slides from its side on [Feels.Nav]; the old one slides away. */
private fun StageState.changeTab(from: PageSlot, to: PageSlot, dir: Int, fresh: Boolean) {
    if (!fresh) {
        launchNow {
            to.slide.snapTo(dir * Poses.TabX.value)
            to.fade.snapTo(0f)
        }
    }
    launchNow { to.fade.animateTo(1f, Feels.Fade.progress()) }
    launchNow { to.slide.animateTo(0f, Feels.Nav.spec(Poses.BODY_REST_DP)) }
    launchNow { from.slide.animateTo(dir * -Poses.TabX.value, Feels.Nav.spec(Poses.BODY_REST_DP)) }
}

/** A frame that came this soon after the one before was on time, at 60 Hz or at 120. */
private const val FRAME_ON_TIME_NS = 20_000_000L

/** How long a page's arrival waits for one: about a quarter of a second at the worst, at 120 Hz. */
private const val FRAMES_TO_SETTLE = 24

/**
 * A page that turns the screen (the player) comes in as a cross-fade over the page under it, which stays where it is:
 * the screen turns as it opens, and a page sliding across a turning screen reads as neither. Uta never turns, so this
 * is its reduced-motion cross-fade, on [Feels.Fade].
 */
internal fun StageState.crossIn(from: PageSlot, to: PageSlot) {
    from.above = to
    to.leaving = false
    to.above = null
    stack = stack.filter { it !== to } + to
    becomeTop(to)
    starting = { launchNow { if (reduced) to.fade.snapTo(1f) else to.fade.animateTo(1f, Feels.Fade.progress()) } }
}

/** And it goes the same way: it fades from over the page under it, which is already in its place. */
internal fun StageState.crossOut(from: PageSlot, to: PageSlot) {
    from.opening?.cancel()
    stack = stack.filter { it !== to && it !== from } + to + from
    to.above = from
    to.leaving = false
    from.leaving = true
    becomeTop(to)
    handed = null
    starting = { launchNow { if (reduced) from.fade.snapTo(0f) else from.fade.animateTo(0f, Feels.Fade.progress()) } }
}
