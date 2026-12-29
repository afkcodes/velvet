package codes.afk.velvet.core.navigation.stage

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.flight.LocalFlightPage
import codes.afk.velvet.core.designsystem.flight.flightRoot
import codes.afk.velvet.core.designsystem.flight.flightStage
import codes.afk.velvet.core.designsystem.motion.LocalPageParts
import codes.afk.velvet.core.designsystem.motion.Poses
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** A [StageState] for the app's pages, made once. */
@Composable
public fun rememberStageState(): StageState {
    val scope = rememberCoroutineScope()
    return remember(scope) { StageState(scope) }
}

/**
 * The phone's pages, moving as Uta's do (ADR 0016): a page pushed comes in from the right on `Feels.Nav` over the page
 * under it, which goes to −118 dp under a .26 dim and the pushed page's shadow; a pop is the same backwards; a tab
 * fades in on `Feels.Fade` and slides 16 dp from its side; the back gesture takes the page under the finger. See
 * [StageState] for why it is not a `NavDisplay`.
 *
 * **Nothing here composes while anything moves**: a page moves on one layer in the draw phase. A page that is moving or
 * under another does not change, only where it stands, so it is drawn once and moved as a texture
 * ([CompositingStrategy.Offscreen]); not while its parts are entering, which redraw it every frame anyway.
 *
 * A page out of view stays composed, so any change of page lets the keyboard go; its lifecycle stops at created
 * meanwhile ([rememberPageLifecycle]), so it never changes where it can't be seen. Only the page on top hears back:
 * each page has its own back dispatcher, enabled while it is on top.
 *
 * The card tapped to open a title flies into the title page's hero and home again (`CoverFlights`): each page's content
 * finds its side of it through `LocalFlightPage`.
 *
 * @param reduced animations are off: pages land, a back swipe is a cross-fade, and nothing flies.
 */
@Composable
public fun PageStage(
    state: StageState,
    entries: StageEntries,
    onBack: () -> Unit,
    reduced: Boolean,
    modifier: Modifier = Modifier,
) {
    state.reduced = reduced
    state.density = LocalDensity.current
    state.flights.enabled = !reduced
    state.flights.density = state.density
    state.show(entries)
    val focus = LocalFocusManager.current
    val topKey = state.top?.key
    SideEffect { state.start() }
    LaunchedEffect(topKey) { focus.clearFocus() }
    LaunchedEffect(state) {
        snapshotFlow { state.settled to state.composed.size }
            .distinctUntilChanged()
            .collectLatest { (settled, _) -> if (settled) state.tidy() }
    }
    LaunchedEffect(entries) { if (state.settled) state.tidy() }
    StageBack(state, onBack)
    StagePages(state, modifier)
}

@Composable
private fun StagePages(state: StageState, modifier: Modifier = Modifier) {
    val pages = state.composed
    Layout(
        modifier = modifier.fillMaxSize().flightStage(state.flights),
        content = {
            pages.forEach { page ->
                key(page.key) {
                    PageScrim(page)
                    PageFrame(state, page)
                }
            }
        },
    ) { measurables, constraints ->
        val fixed = Constraints.fixed(constraints.maxWidth, constraints.maxHeight)
        val placeables = measurables.map { it.measure(fixed) }
        state.widthPx = constraints.maxWidth.toFloat()
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read in placement: what comes into view places itself, and nothing composes.
            val lowest = state.lowestShown
            pages.forEachIndexed { i, page ->
                val z = state.zOf(page)
                if (z >= lowest) {
                    if (z > lowest) placeables[i * 2].place(0, 0, zIndex = z * 2f - 1f)
                    placeables[i * 2 + 1].place(0, 0, zIndex = z * 2f)
                }
            }
        }
    }
}

/**
 * One page, on a layer that moves in the draw phase, with its body on one that fades and slides for a tab change. A
 * page moving is a texture, but not while a flyer is drawn in it: a texture is cut at its edge, and a flyer goes
 * outside it.
 */
@Composable
private fun PageFrame(state: StageState, page: PageSlot) {
    val back = rememberNavigationEventDispatcherOwner(enabled = page.isTop)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val x = state.pageXOf(page, size.width, Poses.UnderX.toPx())
                translationX = x
                val moving = x != 0f || page.arrival.isRunning
                compositingStrategy =
                    if (moving && !page.parts.moving && !page.flight.holdsFlyer) CompositingStrategy.Offscreen
                    else CompositingStrategy.Auto
            }
            .flightRoot(page.flight)
            // Only the page on top takes a touch: what shows under one on its way in is not there to press.
            .pointerInput(page) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (!page.isTop) event.changes.forEach { it.consume() }
                    }
                }
            }
            .graphicsLayer {
                val fade = page.fade.value.coerceIn(0f, 1f)
                alpha = fade
                translationX = page.slide.value * density
                compositingStrategy =
                    if (fade < 1f || page.slide.isRunning) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
    ) {
        CompositionLocalProvider(
            LocalPageParts provides page.parts,
            LocalFlightPage provides page.flight,
            LocalNavigationEventDispatcherOwner provides back,
            LocalLifecycleOwner provides rememberPageLifecycle { state.shows(page) },
        ) {
            page.entry.Content()
        }
    }
}

/**
 * Where [page] stands, in pixels. Under reduced motion, or under a page that cross-fades, a page does not go under the
 * one above it: that one only fades.
 */
internal fun StageState.pageXOf(page: PageSlot, widthPx: Float, underPx: Float): Float {
    val over = page.above
    val above = if (reduced || over == null || over.crossFades) 0f else over.arrival.value
    return pageX(page.arrival.value, above, widthPx, underPx)
}

/**
 * What a page casts on the one under it as it comes in: the dim, and its shadow on the left. Drawn only while the page
 * is off its place: at rest the page covers all of it.
 */
@Composable
private fun PageScrim(page: PageSlot) {
    Spacer(
        Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val arrival = page.arrival.value
            if (arrival >= 1f || arrival <= 0f) return@drawBehind
            drawRect(Color.Black, alpha = pushDim(arrival, Poses.PUSH_DIM))
            drawPushShadow(arrival)
        }
    )
}

/** The pushed page's shadow, `-18px 0 44px -10px` black at .5, left of its edge at [arrival]. */
internal fun DrawScope.drawPushShadow(arrival: Float, blendMode: BlendMode = DrawScope.DefaultBlendMode) {
    val edge = (1f - arrival) * size.width
    val blur = Poses.PushShadowBlur.toPx()
    val solid = Poses.PushShadowX.toPx() - Poses.PushShadowSpread.toPx()
    val from = edge - solid - blur
    drawRect(
        brush = Brush.horizontalGradient(*PUSH_SHADOW_STOPS, startX = from, endX = edge),
        topLeft = Offset(from, 0f),
        size = Size(edge - from, size.height),
        alpha = pushShadowShare(arrival, Poses.PUSH_SHADOW_FADE),
        blendMode = blendMode,
    )
}

/** A gaussian's edge in five stops of black: the shadow of a blurred box seen from outside it. */
private val PUSH_SHADOW_STOPS: Array<Pair<Float, Color>> =
    arrayOf(
        0f to Color.Black.copy(alpha = 0f),
        .35f to Color.Black.copy(alpha = Poses.PUSH_SHADOW_ALPHA * .06f),
        .6f to Color.Black.copy(alpha = Poses.PUSH_SHADOW_ALPHA * .24f),
        .8f to Color.Black.copy(alpha = Poses.PUSH_SHADOW_ALPHA * .42f),
        1f to Color.Black.copy(alpha = Poses.PUSH_SHADOW_ALPHA * .62f),
    )

/**
 * Back: the page under the finger, with Uta's arithmetic and the system's own edge. Registered while there is somewhere
 * to go back to, so at the root of the first tab back is the platform's. A gesture holds it open until it is answered:
 * a handler taken away mid-gesture drops the rest of the gesture.
 */
@Composable
private fun StageBack(state: StageState, onBack: () -> Unit) {
    val back = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    LaunchedEffect(back, state) {
        snapshotFlow { back.transitionState }
            .collect { transition ->
                when (transition) {
                    is NavigationEventTransitionState.InProgress -> {
                        val at = transition.latestEvent.frameTimeMillis
                        state.backMoved(transition.latestEvent, if (at > 0L) at else SystemClock.uptimeMillis())
                    }
                    is NavigationEventTransitionState.Idle -> state.backIdle()
                }
            }
    }
    if (state.backEnabled) {
        NavigationBackHandler(
            state = back,
            onBackCancelled = { state.backCancelled() },
            onBackCompleted = { state.backCompleted(onBack) },
        )
    }
}
