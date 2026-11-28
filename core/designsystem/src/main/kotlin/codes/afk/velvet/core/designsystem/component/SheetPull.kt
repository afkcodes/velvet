package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.motion.Feels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A finger on the sheet: how far it has pulled it out (down, or towards the edge a panel stands at: [outwards] is the
 * sign of a pull that way along the drag's axis), and where it lets go.
 */
internal class SheetPull(
    private val state: SheetState,
    private val scope: CoroutineScope,
    private val density: Density,
    private val outwards: Float,
) {
    /** The sheet's height, or a panel's width: how far it travels to go. */
    var extentPx: Float = 0f
    private var pulled = 0f

    fun started() {
        pulled = (1f - state.progress.value) * extentPx
    }

    fun moved(delta: Float) {
        if (!state.open || extentPx <= 0f) return
        pulled += delta * outwards
        val d = if (pulled > 0f) pulled else pulled * SheetDims.UPWARD_RUBBER
        scope.launch { state.progress.snapTo(1f - d / extentPx) }
    }

    fun letGo(velocityPxPerSecond: Float) {
        if (!state.open || extentPx <= 0f) return
        val movedDp = with(density) { pulled.coerceAtLeast(0f).toDp() }
        val speed = with(density) { (velocityPxPerSecond * outwards).toDp().value } / MS_PER_SECOND
        if (sheetGoes(movedDp, speed)) {
            val left = with(density) { (extentPx - pulled).coerceAtLeast(0f).toDp().value }
            state.closing = Feels.DragOut to -Feels.handedVelocity(speed, left)
            state.dismiss()
        } else {
            val handed = -Feels.handedVelocity(speed, with(density) { pulled.coerceAtLeast(0f).toDp().value })
            scope.launch { state.progress.animateTo(1f, Feels.SheetReturn.progress(), initialVelocity = handed) }
        }
        pulled = 0f
    }
}

/** Reports how far the sheet travels to go, in pixels: its height, or a panel's width ([side]). */
internal fun Modifier.onExtent(side: Boolean, report: (Float) -> Unit): Modifier = onSizeChanged {
    report((if (side) it.width else it.height).toFloat())
}

/**
 * Whether a sheet let go after a pull of [moved] at [speed] (dp per millisecond, outwards positive: down, or towards a
 * panel's edge) goes: past [SheetDims.DismissDistance], or flicked out faster than [SheetDims.DISMISS_SPEED]. Pure.
 */
internal fun sheetGoes(moved: Dp, speed: Float): Boolean =
    moved > SheetDims.DismissDistance || speed > SheetDims.DISMISS_SPEED

private const val MS_PER_SECOND = 1000f
