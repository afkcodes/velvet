package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Whether any card on screen has focus. Projector dims every other card while one is lit ("house lights down"), and a
 * screen where focus sits on a button or the top bar stays fully lit.
 *
 * A counter rather than a flag, so that focus handing over from one card to the next never reads as "nobody".
 */
@Stable
internal class Spotlight {
    private var focusedCards by mutableIntStateOf(0)

    /** Read in draw and graphics-layer lambdas only. */
    val isLit: Boolean
        get() = focusedCards > 0

    fun enter() {
        focusedCards++
    }

    fun leave() {
        focusedCards--
    }
}

/** Provided by `VelvetTheme`; a card composed outside it is a bug, so there is no default. */
internal val LocalSpotlight = compositionLocalOf<Spotlight> { error("Wrap the UI in VelvetTheme") }
