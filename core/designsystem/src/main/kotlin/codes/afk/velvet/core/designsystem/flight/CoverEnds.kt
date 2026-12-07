package codes.afk.velvet.core.designsystem.flight

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositeKeyHashCode
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.CoverShadow
import codes.afk.velvet.core.designsystem.theme.VelvetRadius

/**
 * A card's side of a flight: [modifier] goes on its picture's box, inside the clip that rounds it, and what that box
 * draws is what flies, hidden where it stood while it is away; [overlayModifier] goes on a box as large over it that
 * holds what stands on the picture (its foot shade, its logo or name), which flies too but goes from the flyer sooner,
 * so no ghost of the logo follows the picture up, and comes back later, whole as it lands. [take] is called as the card
 * is tapped, before it opens its page. [cardModifier] goes on what else leaves with it (the card's shadow, which the
 * flyer carries); what is in none of them (a tag over the picture, the caption) stays where it is.
 */
@Stable
public class CoverOrigin
internal constructor(
    public val modifier: Modifier,
    public val overlayModifier: Modifier,
    public val cardModifier: Modifier,
    private val onTake: (opens: FlightKey?) -> Unit,
) {
    /** The card opens the page it was made for: its picture is taken for the flight there. */
    public fun take(): Unit = onTake(null)

    /**
     * The card opens [opens]'s page, which it learns only once tapped ([rememberLateCoverOrigin]: a person's film,
     * whose id is looked up): its picture is taken for the flight there. Call it just before that page opens.
     */
    public fun take(opens: FlightKey): Unit = onTake(opens)
}

private val NoOrigin = CoverOrigin(Modifier, Modifier, Modifier) {}

/**
 * The picture on a card that opens [key]'s page: tapped, it flies into that page's hero, and back to this very card on
 * a pop. Off a stage (the TV, a preview) or with no [key], it does nothing.
 *
 * @param radius the picture's corner where it stands: Hanji's art's ([VelvetRadius.sm]) unless said.
 * @param shadow the shadow it has where it stands, for the flyer to carry (Search's top poster).
 * @param keepsPlace the picture is its page's ground, with words on it (Home's hero): it stays where it is and is seen
 *   flying only over the page it opens.
 * @param crop the card shows its picture cropped to fill it with this alignment (a tile cut from a backdrop): what
 *   [CoverOrigin.modifier] goes on draws the picture uncut (and what stands on it in the box), and the flyer opens from
 *   the card's cut to the hero's.
 * @param pictureAspect the picture's own width over height, for a card that crops it; 0 while it is not known.
 */
@Composable
public fun rememberCoverOrigin(
    key: FlightKey?,
    radius: Dp = VelvetRadius.sm,
    shadow: CoverShadow? = null,
    keepsPlace: Boolean = false,
    crop: BiasAlignment? = null,
    pictureAspect: () -> Float = { 0f },
): CoverOrigin = if (key == null) NoOrigin else rememberOrigin(key, radius, shadow, keepsPlace, crop, pictureAspect)

/**
 * The picture on a card that learns which page it opens only once it is tapped (a person's film, whose id is looked up
 * after the tap): [CoverOrigin.take] it with that page's key just before the page opens, and it flies there as a card
 * of [rememberCoverOrigin] does. Off a stage it does nothing.
 */
@Composable
public fun rememberLateCoverOrigin(radius: Dp = VelvetRadius.sm): CoverOrigin =
    rememberOrigin(key = null, radius = radius)

/** A card's side of a flight to [key]'s page, or to the page it is given as it is taken when [key] is null. */
@Composable
private fun rememberOrigin(
    key: FlightKey?,
    radius: Dp,
    shadow: CoverShadow? = null,
    keepsPlace: Boolean = false,
    crop: BiasAlignment? = null,
    pictureAspect: () -> Float = { 0f },
): CoverOrigin {
    val page = LocalFlightPage.current ?: return NoOrigin
    val flights = page.flights
    // Which card this is: its place in the composition, which a page composed again from its saved state has again.
    val identity = currentCompositeKeyHashCode
    val end =
        remember(flights, identity) {
            FlightEnd(radius, shadow, crop, keepsPlace = keepsPlace, flies = true, pictureAspect = pictureAspect)
        }
    val pressed by remember(flights, page, identity) { derivedStateOf { flights.pressed[page.key] == identity } }
    if (pressed) SideEffect { flights.card(page.key, identity, end) }
    return remember(pressed, flights, page, identity, key, end) {
        // Only the card pressed is an end: the others carry no node for it.
        val picture = if (pressed) Modifier.flightEnd(end, page.root) else Modifier
        val overlay = if (pressed) Modifier.flightOverlay(end) else Modifier
        val whole = if (pressed) Modifier.drawWithContent { if (!end.hidden) drawContent() } else Modifier
        CoverOrigin(picture, overlay, whole) { opens ->
            (opens ?: key)?.let { flights.take(page.key, identity, it, end) }
        }
    }
}

/**
 * A hero's side of a flight: [modifier] goes on its picture. [covered] says whether a flyer is in its place or on its
 * way there: what arrives under it then is simply there, with no fade of its own, for the flyer lands on it whole.
 */
@Stable
public class CoverTarget internal constructor(public val modifier: Modifier, private val end: FlightEnd?) {
    public val covered: Boolean
        get() = end?.covered == true
}

private val NoTarget = CoverTarget(Modifier, null)

/**
 * The picture at the head of [key]'s page, where a card's picture lands and from where it flies back. It shows any
 * picture it is given cropped to fill it, aligned by [crop], as its `Image` does; the flyer is drawn in [bed], under
 * what stands on the picture. Off a stage, or with no [key], it does nothing.
 *
 * @param look the very picture the hero draws in its place, its look (its art, the art's blur and its shade, baked
 *   whole), null until it is made: the flyer turns into it as it comes and lands on it pixel for pixel, and turns from
 *   it going home. Read in the draw phase.
 * @param radius its corner: none for a picture full bleed.
 */
@Composable
public fun rememberCoverTarget(
    key: FlightKey?,
    crop: BiasAlignment,
    bed: FlightBed,
    look: () -> ImageBitmap?,
    radius: Dp = 0.dp,
): CoverTarget {
    val page = LocalFlightPage.current
    if (page == null || key == null) return NoTarget
    val flights = page.flights
    val end =
        remember(page, key, crop, bed, look, radius) {
            FlightEnd(radius, crop = crop, bed = bed, look = look, awaited = { flights.awaits(key) })
        }
    SideEffect { page.targets[key] = end }
    return remember(end, page) { CoverTarget(Modifier.flightEnd(end, page.root), end) }
}
