package codes.afk.velvet.core.designsystem.focus

import kotlin.math.abs
import kotlin.math.sign

/**
 * What Loupe does to a card as a function of its distance from the focused card, in places (0 is the focused card, 1
 * its neighbour). The distance is fractional while the loupe slides from one card to the next, and every value follows
 * a straight line between the whole places, so the whole row moves in step.
 *
 * Values are the prototype's, in dp (its px at 1080p, halved).
 */
internal object LoupeProfile {
    /** How much a card grows, for `focusGain` 1, at distance 0, 1 and 2; cards further away do not grow. */
    private val Growth = floatArrayOf(0.16f, 0.08f, 0.025f, 0f)

    /** The margin the prototype opens on each side of a card at distance 0, 1 and 2: 30, 12 and 3 px. */
    private val Margin = floatArrayOf(15f, 6f, 1.5f, 0f)

    /**
     * How far a card at each distance sits from where a plain row would put it, relative to the focused card. The
     * margins of every card between the two add up (each has one on both sides), and the focused card's own margin is
     * room it has taken for itself: 21, 28.5 and 30 dp, and 30 beyond.
     */
    private val Displacement =
        FloatArray(Margin.size) { places -> 2 * Margin.take(places).sum() + Margin[places] - Margin[0] }

    /** Cards beyond this many places keep full brightness no further; the prototype dims those past distance 2. */
    private const val LIT_PLACES = 2f

    /** Cards that are not the focused card's neighbours dim to this brightness. */
    const val BEYOND_BRIGHTNESS = 0.62f

    /** How much a card [distance] places from the focused card grows, for `focusGain` 1. */
    fun growth(distance: Float): Float = along(Growth, distance)

    /** How far, in dp, a card [offset] places from the focused card is moved sideways (negative to the left). */
    fun displacement(offset: Float): Float = sign(offset) * along(Displacement, abs(offset))

    /** 0 for the focused card and its two nearest neighbours either side, 1 for cards from three places away. */
    fun farness(distance: Float): Float = (distance - LIT_PLACES).coerceIn(0f, 1f)

    private fun along(table: FloatArray, distance: Float): Float {
        val last = table.size - 1
        if (distance >= last) return table[last]
        val below = distance.toInt()
        return table[below] + (table[below + 1] - table[below]) * (distance - below)
    }
}
