package codes.afk.velvet.core.playback

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.lerp

/**
 * Holds the picture between Fit and Fill, for a pinch on the phone: give it to [PlayerSurface], and [hold] the picture
 * where the fingers have it. [FramePlacement] reads it while it lays the picture out, so nothing recomposes as the
 * picture moves, and lays the surface itself out at each size in between, as it lays it out in Fill: at either end it
 * is exactly the Fit or the Fill it has always been. It never goes past Fill, which would only upscale the picture.
 *
 * Let go of ([release]) the picture stands as the surface's fit says.
 */
@Stable
public class PictureZoom {
    /** Whether the picture is held, whatever its fit. */
    public var isHeld: Boolean by mutableStateOf(false)
        private set

    /** Where it is held: 0 is Fit, 1 is Fill. Of no meaning while it is not held. */
    public var progress: Float by mutableFloatStateOf(0f)
        private set

    /** Where the surface has the frame, which knows how far apart Fit and Fill are; null until it is laid out. */
    internal var placement: FramePlacement? = null

    /**
     * How many times as large Fill draws the picture as Fit does (1.25 for a 16:9 film on a 20:9 screen): 1 or less
     * when Fill would not be larger (Fit has taken a film's bars off the screen already), and until the video's size is
     * known.
     */
    public val reach: Float
        get() = placement?.reach() ?: 1f

    /** Holds the picture at [progress] between Fit (0) and Fill (1), and no further either way. */
    public fun hold(progress: Float) {
        this.progress = progress.coerceIn(0f, 1f)
        isHeld = true
    }

    /** Lets go: the picture stands as its fit says. */
    public fun release() {
        isHeld = false
    }
}

/**
 * How many times its laid out size the layer draws a frame held [progress] of the way from Fit to Fill, when it is
 * [fitted] wide in Fit and [filled] wide in Fill, and Fit draws it [fitZoom] times larger to take the bars in it off
 * the screen. The frame's size on the screen goes evenly from the one to the other; its layout does most of that and
 * the layer only what is left of the bars' zoom, so for a film with no bars the layer does nothing at all, and at Fill
 * it never does. Pure.
 */
internal fun heldScale(progress: Float, fitted: Float, filled: Float, fitZoom: Float): Float {
    val laidOut = lerp(fitted, filled, progress)
    return if (laidOut > 0f) lerp(fitted * fitZoom, filled, progress) / laidOut else 1f
}
