package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.min
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.Feel
import codes.afk.velvet.core.designsystem.motion.Feels
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay

/**
 * One thing a sheet offers: a glyph, a verb and, when it helps, what it is about at the row's end ([value]: "E4",
 * "Remove"). The [primary] action (the first, Resume or Play) has its glyph whole and bright. A [detail] is a quiet
 * line under the verb, for a row whose words are too long to share it (a backup's file, and under it when it was
 * written); the verb then shows whole.
 */
@Immutable
public class SheetAction(
    public val icon: VelvetGlyph,
    public val label: String,
    public val onClick: () -> Unit,
    public val value: String? = null,
    public val primary: Boolean = false,
    public val detail: String? = null,
)

/**
 * What a sheet shows: a [head] (what it is about: a title with its picture, or a heading), and under it either
 * [actions] (rows of what can be done with it) or a [body] of its own (a list of sources, a setting's choices).
 *
 * Every sheet is as tall as what is on it (Uta's action sheet), up to the mock's 652 dp and never more than three
 * quarters of the window. A [body] is given what is left under the head, which stays where it is, and wraps its content
 * within it, so a list in it scrolls only once it is taller than that ([scrollFade] on its viewport); it ends with the
 * room the system's navigation needs ([sheetFoot]).
 *
 * @param tag the caller's name for what the sheet is about, so it can tell whether it is still up
 *   ([SheetState.isShowing]).
 * @param back for a sheet shown in the place of the one it was opened from: the way back to that one, which a
 *   [SheetTitle] in its [head] shows as an arrow before its name and which Back takes. Without it Back lowers the
 *   sheet.
 * @param onDismissed told once the sheet goes, however it goes (an action, the scrim, Back, a pull down).
 */
@Immutable
public class SheetContent(
    public val head: (@Composable () -> Unit)? = null,
    public val actions: ImmutableList<SheetAction> = persistentListOf(),
    public val body: (@Composable () -> Unit)? = null,
    public val tag: String? = null,
    public val back: SheetBack? = null,
    public val onDismissed: (() -> Unit)? = null,
)

/** The way back from a sheet to the one it was opened from: [onClick] goes there, and [label] says so to a reader. */
@Immutable public class SheetBack(public val label: String, public val onClick: () -> Unit)

/** Where the sheet stands. */
public enum class SheetPlacement {
    /** Rising from the window's foot, as wide as the window (Uta's sheet). */
    Bottom,

    /**
     * A panel at the window's end, its whole height and [SheetWidth.Side] wide, coming in from that edge: the player's
     * menus in landscape, so the film beside it stays where it is (the owner, 2026-11-28; ADR 0015).
     */
    Side,
}

/**
 * The one sheet in the app, and how anything under it asks for it (Uta's sheet). The app hosts one [SheetHost] above
 * the pages and the tab bar, so every sheet is the same sheet over the same dim; a screen asks with [show] from a
 * click, through [LocalSheet], and never composes a sheet of its own.
 *
 * Its [glass] is the sheet's, or [GlassStyle.SheetOverFilm] for the player's over the film, which dims the film less
 * ([SheetDims.FILM_DIM]) and has the words on it take the quiet ink its lighter frost needs ([SheetInk]).
 */
@Stable
public class SheetState internal constructor(internal val glass: GlassStyle = GlassStyle.Sheet) {
    internal var content: SheetContent? by mutableStateOf(null)
    internal var open: Boolean by mutableStateOf(false)

    /**
     * Whether what is on the sheet has been there long enough to be touched: false while it rises, and for
     * [SheetDims.SETTLE_MILLIS] after it shows something else (a picker taking the sources' place). Until then a finger
     * lands on a sheet that is moving or has just changed under it, and chooses nothing.
     */
    internal var settled: Boolean by mutableStateOf(false)

    /** The sheet: 0 clear of the screen, 1 at rest. Read in a layer's block: it moves without recomposing. */
    internal val progress = Animatable(0f)

    /** How the next close moves: [Feels.SheetClose], or [Feels.DragOut] with the finger's speed after a pull. */
    internal var closing: Pair<Feel, Float> = Feels.SheetClose to 0f

    /** What [showOver] put [content] in place of: it comes back when [content] goes. */
    private var under: SheetContent? = null

    /** The panel at the side's whole width and the part of it past the screen's edge, in pixels; 0 without one. */
    internal var sideWidthPx: Float by mutableFloatStateOf(0f)
    internal var sidePastEdgePx: Float by mutableFloatStateOf(0f)

    /**
     * How much of the window's end the panel at the side ([SheetPlacement.Side]) stands over now, in pixels: none while
     * it is away or the sheet rises from the foot, its width on the screen at rest, and between as it slides. Read it
     * while laying out or drawing (the player's subtitles keep to the film beside it): it changes every frame the panel
     * moves, and follows its edge exactly.
     */
    public val endCoverPx: Float
        get() = (progress.value.coerceIn(0f, 1f) * sideWidthPx - sidePastEdgePx).coerceAtLeast(0f)

    /** How much of the window's end the panel at the side stands over at rest, in pixels: 0 while there is none. */
    public val endCoverAtRestPx: Float
        get() = (sideWidthPx - sidePastEdgePx).coerceAtLeast(0f)

    /** Raises the sheet with [content], over whatever sheet was up. */
    public fun show(content: SheetContent) {
        if (open && this.content !== content) {
            this.content?.onDismissed?.invoke()
            under?.onDismissed?.invoke()
        }
        under = null
        this.content = content
        closing = Feels.SheetClose to 0f
        open = true
    }

    /**
     * Shows [content] on the sheet that is up, in place of what it shows, which comes back when [content] goes: a
     * choice made from a sheet (the sources' resolutions when they are a picker). Still one sheet, which changes height
     * on `Feels.Sheet`. With no sheet up it is [show].
     */
    public fun showOver(content: SheetContent) {
        if (!open || under != null) return show(content)
        under = this.content
        this.content = content
        closing = Feels.SheetClose to 0f
    }

    /** Lowers it, or brings back what [showOver] showed this in place of. */
    public fun dismiss() {
        if (!open) return
        content?.onDismissed?.invoke()
        val back = under
        if (back == null) {
            open = false
        } else {
            under = null
            content = back
            closing = Feels.SheetClose to 0f
        }
    }

    /** Back: to the sheet this one was opened from ([SheetContent.back]) where it has one, else [dismiss]. */
    internal fun back() {
        val way = content?.back
        if (way != null) way.onClick() else dismiss()
    }

    /** Whether the sheet is up. */
    public val isOpen: Boolean
        get() = open

    /**
     * How far the sheet stands: 0 down, 1 up, between while it rises, goes down or follows a finger. Read it while
     * drawing (or through `derivedStateOf`): it changes every frame the sheet moves.
     */
    public val risen: Float
        get() = progress.value

    /** Whether the sheet is up and about what [tag] names. */
    public fun isShowing(tag: String): Boolean = open && content?.tag == tag

    /** Runs [action] and lowers the sheet, unless the action raised another sheet in its place. */
    internal fun act(action: SheetAction) {
        if (!open) return
        val shown = content
        action.onClick()
        if (content === shown) dismiss()
    }
}

/** The app's sheet, or with [glass] one of another glass (the player's over its film). */
@Composable
public fun rememberSheetState(glass: GlassStyle = GlassStyle.Sheet): SheetState = remember(glass) { SheetState(glass) }

/**
 * Where a screen finds the sheet. Null where there is none (a preview, a test of a screen alone): a screen then offers
 * nothing that needs one.
 */
public val LocalSheet: androidx.compose.runtime.ProvidableCompositionLocal<SheetState?> = staticCompositionLocalOf {
    null
}

/**
 * The dim and the sheet, over everything, while one is up (Uta's sheet, the mock's `.sheet`).
 *
 * It comes up on [Feels.Sheet] from just below the screen and goes down on [Feels.SheetClose]; nothing recomposes as it
 * moves, its place is read in a layer's block. **Dragged down** it follows the finger; let go past
 * [SheetDims.DismissDistance] or faster than [SheetDims.DISMISS_SPEED] it goes on [Feels.DragOut], else it springs back
 * on [Feels.SheetReturn], either way with the finger's speed. Pulled up it gives a fifth as much. It goes with a tap on
 * the dim, Back, a pull down, or an action. The dim takes touches only while the sheet is open, so a sheet on its way
 * down never holds the app's touches; and the sheet itself takes none (they are swallowed, not passed to the page)
 * while it rises, after what it shows changes, and as it goes down, so a second tap that comes too soon chooses
 * nothing. While the keyboard is up (a field on the sheet) the sheet stands on it.
 *
 * Its glass reads [backdrop], which must not contain the sheet: the pages under it, or the player's copy of the film.
 * At the [SheetPlacement.Side] it is a panel at the window's end instead ([SideSurface]): it comes in from that edge on
 * the same springs, and a pull towards the edge does what a pull down does. The dim always takes the whole window.
 */
@Composable
public fun SheetHost(
    state: SheetState,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    placement: SheetPlacement = SheetPlacement.Bottom,
) {
    val gone by remember(state) { derivedStateOf { !state.open && state.progress.value <= 0f } }
    LaunchedEffect(gone) { if (gone) state.content = null }
    val content = state.content ?: return
    SheetMotion(state, content)
    Box(modifier.fillMaxSize().imePadding()) {
        Spacer(
            Modifier.fillMaxSize()
                .sheetDim(state)
                .then(if (state.open) Modifier.tapToDismiss(state) else Modifier)
                .testTag("sheet:scrim")
        )
        val side = placement == SheetPlacement.Side
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        // At the end of a window laid out right to left the panel is at the left, and is pulled out leftwards.
        val outwards = if (side && LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        val pull = remember(state, outwards) { SheetPull(state, scope, density, outwards) }
        val dragged = remember(pull) { DraggableState(pull::moved) }
        val touch = Modifier.sheetTouch(state, pull, dragged, side)
        // What is on the sheet finds it too (a heading's close button), wherever the app put the host.
        CompositionLocalProvider(LocalSheet provides state) {
            if (side) {
                SideSurface(state, content, backdrop, Modifier.align(Alignment.CenterEnd).then(touch))
            } else {
                val window = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
                SheetSurface(
                    state,
                    content,
                    backdrop,
                    tallest = min(SheetDims.MaxHeight, window * SheetDims.MOST_OF_WINDOW),
                    modifier = Modifier.align(Alignment.BottomCenter).then(touch),
                )
            }
        }
    }
}

/**
 * How the sheet moves: up on [Feels.Sheet] when it opens, away as it closes (with a pull's speed), settling for a
 * moment after what it shows changes, and Back while it is up.
 */
@Composable
private fun SheetMotion(state: SheetState, content: SheetContent) {
    LaunchedEffect(content) {
        state.settled = false
        delay(SheetDims.SETTLE_MILLIS)
        state.settled = true
    }
    LaunchedEffect(state.open, content) {
        if (state.open) {
            state.progress.animateTo(1f, Feels.Sheet.progress())
        } else {
            val (feel, velocity) = state.closing
            state.progress.animateTo(0f, feel.progress(), initialVelocity = velocity)
        }
    }
    if (state.open) {
        NavigationBackHandler(
            state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            onBackCompleted = { state.back() },
        )
    }
}

/**
 * What a finger does on the sheet: nothing while it moves or has just changed, and a pull ([pull], through [dragged])
 * down, or towards the edge a panel stands at ([side]).
 */
private fun Modifier.sheetTouch(state: SheetState, pull: SheetPull, dragged: DraggableState, side: Boolean): Modifier =
    then(if (state.open && state.settled) Modifier else Modifier.takesNoTouch())
        .onExtent(side) { pull.extentPx = it }
        .draggable(
            dragged,
            if (side) Orientation.Horizontal else Orientation.Vertical,
            enabled = state.open,
            onDragStarted = { pull.started() },
            onDragStopped = { velocity -> pull.letGo(velocity) },
        )

/**
 * Dims what it draws as the sheet's dim does, as far as the sheet has risen ([state], read while drawing): the dim
 * [SheetHost] lays over the page under it, lighter over the player's film. Put it on a backdrop that the sheet's glass
 * reads (the player's copy of its film), so the glass frosts the stage dimmed under it, as the mock's `.sheet` frosts
 * its `.scrim`.
 */
public fun Modifier.sheetDim(state: SheetState): Modifier {
    val dim = if (state.glass == GlassStyle.SheetOverFilm) SheetDims.FILM_DIM else SheetDims.DIM
    return drawWithContent {
        drawContent()
        drawRect(SheetDims.Dim, alpha = state.progress.value.coerceIn(0f, 1f) * dim)
    }
}

/**
 * Takes every touch that lands here before what is under it sees it, and does nothing with it: the sheet while it
 * rises, changes what it shows or goes down. A button's tap is only a tap that nothing took first.
 */
private fun Modifier.takesNoTouch(): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

private fun Modifier.tapToDismiss(state: SheetState): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false).consume()
            state.dismiss()
        }
    }
