package codes.afk.velvet.core.designsystem.focus

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Where a card's light (Projector's halo) gets its colours when the card's artwork cannot be read in software: a
 * picture decoded into graphics memory (a hardware bitmap), which the GPU draws but the CPU cannot read, so drawing it
 * into the halo's small bitmap would crash. The card's picture stays in graphics memory, and the halo asks for its own
 * copy, small and readable, only when the card is first lit.
 */
public fun interface HaloArt {
    /**
     * A readable (software) copy of the card's picture, decoded about [widthPx] by [heightPx] pixels, or null when
     * there is none. Called off the draw, at most once for a card until its picture changes.
     */
    public suspend fun small(widthPx: Int, heightPx: Int): ImageBitmap?
}
