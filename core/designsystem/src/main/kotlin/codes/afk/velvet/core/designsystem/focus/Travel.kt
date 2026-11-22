package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * The direction of the last D-pad move on the screen: [dx] is 1 for Right, -1 for Left, [dy] is 1 for Down, -1 for Up,
 * and both are 0 when focus did not come from a D-pad. Depth swings the card that gains focus in from there.
 *
 * It is written once per screen by a key listener at the root of the theme and read once by the card that gains focus,
 * which takes it ([take]): a focus that arrives some other way (the first focus of a screen, a restore) is flat.
 */
@Stable
internal class Travel {
    var dx: Int = 0
        private set

    var dy: Int = 0
        private set

    /** Remembers a D-pad press; never consumes the key. */
    fun onKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        when (event.key) {
            Key.DirectionLeft -> move(-1, 0)
            Key.DirectionRight -> move(1, 0)
            Key.DirectionUp -> move(0, -1)
            Key.DirectionDown -> move(0, 1)
        }
        return false
    }

    /** Forgets the direction once the card it was for has taken it. */
    fun take() {
        dx = 0
        dy = 0
    }

    private fun move(x: Int, y: Int) {
        dx = x
        dy = y
    }
}

/** Provided by `VelvetTheme`; a card composed outside it is a bug, so there is no default. */
internal val LocalTravel = staticCompositionLocalOf<Travel> { error("Wrap the UI in VelvetTheme") }

/** Listens for D-pad keys on their way to whichever element has focus, and tells [travel]. Changes no layout. */
@Composable
internal fun TravelKeys(travel: Travel, content: @Composable () -> Unit) {
    Box(Modifier.onPreviewKeyEvent(travel::onKey), propagateMinConstraints = true) { content() }
}
