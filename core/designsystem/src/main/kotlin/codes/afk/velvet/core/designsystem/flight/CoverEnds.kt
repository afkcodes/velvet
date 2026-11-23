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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.CoverShadow
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/**
 * A card's side of a flight: [modifier] goes on its picture, inside the clip that rounds it, and only what it draws
 * flies; [take] is called as the card is tapped, before it opens its page. [cardModifier] goes on the whole card where
 * it stands (what stands on the picture, a shade, a logo, its shadow): it is hidden with the picture while the picture
 * is away, and the flyer carries the shadow.
 */
@Stable
public class CoverOrigin
internal constructor(
    public val modifier: Modifier,
    public val cardModifier: Modifier,
    private val onTake: () -> Unit,
) {
    public fun take(): Unit = onTake()
}

private val NoOrigin = CoverOrigin(Modifier, Modifier) {}

/**
 * The picture on a card that opens [key]'s page: tapped, it flies into that page's hero, and back to this very card on
 * a pop. Off a stage (the TV, a preview) or with no [key], it does nothing.
 *
 * @param radius the picture's corner where it stands.
 * @param shadow the shadow it has where it stands, for the flyer to carry (Search's top poster).
 * @param keepsPlace the picture is its page's ground, with words on it (Home's hero): it stays where it is and is seen
 *   flying only over the page it opens.
 * @param crop the card shows its picture cropped to fill it with this alignment (a tile cut from a backdrop): what
 *   [CoverOrigin.modifier] goes on draws the picture uncut, and the flyer opens from the card's cut to the hero's.
 * @param pictureAspect the picture's own width over height, for a card that crops it; 0 while it is not known.
 */
@Composable
public fun rememberCoverOrigin(
    key: FlightKey?,
    radius: Dp = VelvetShapes.artRadius,
    shadow: CoverShadow? = null,
    keepsPlace: Boolean = false,
    crop: BiasAlignment? = null,
    pictureAspect: () -> Float = { 0f },
): CoverOrigin {
    val page = LocalFlightPage.current
    if (page == null || key == null) return NoOrigin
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
        val whole = if (pressed) Modifier.drawWithContent { if (!end.hidden) drawContent() } else Modifier
        CoverOrigin(picture, whole) { flights.take(page.key, identity, key, end) }
    }
}

/** A hero's side of a flight: [modifier] goes on its picture. */
@Stable public class CoverTarget internal constructor(public val modifier: Modifier)

private val NoTarget = CoverTarget(Modifier)

/**
 * The picture at the head of [key]'s page, where a card's picture lands and from where it flies back. It shows any
 * picture it is given cropped to fill it, aligned by [crop], as its `Image` does; the flyer is drawn in [bed], under
 * what stands on the picture. Off a stage, or with no [key], it does nothing.
 *
 * @param fade how its foot fades into the page, which the flyer comes to as it lands.
 * @param radius its corner: none for a picture full bleed.
 * @param ready its picture is there to be shown (read as a flight lands): the flyer holds until it is.
 */
@Composable
public fun rememberCoverTarget(
    key: FlightKey?,
    crop: BiasAlignment,
    bed: FlightBed,
    fade: FootFade? = null,
    radius: Dp = 0.dp,
    ready: () -> Boolean = { true },
): CoverTarget {
    val page = LocalFlightPage.current
    if (page == null || key == null) return NoTarget
    val end =
        remember(page, key, crop, bed, fade, radius, ready) {
            FlightEnd(radius, crop = crop, fade = fade, bed = bed, ready = ready, alwaysRecording = true)
        }
    SideEffect { page.targets[key] = end }
    return remember(end, page) { CoverTarget(Modifier.flightEnd(end, page.root)) }
}
