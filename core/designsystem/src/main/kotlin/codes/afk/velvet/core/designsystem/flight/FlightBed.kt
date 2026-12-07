package codes.afk.velvet.core.designsystem.flight

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/**
 * Where a flyer is drawn when things stand over what it lands on: on the page itself, rather than over the pages (Uta's
 * `FlightBed`).
 *
 * A title page's hero is the whole top of the page, and its words, its buttons of frost, Back and "⋯" and the status
 * bar's strip all stand on it. A flyer drawn over them would cover them all the way and they would come back in one
 * frame as it landed. So it is drawn here, under what stands on the picture and inside what their glass reads, and they
 * stay where they are.
 *
 * Only where it is drawn changes: its rectangle is the stage's, and this takes off where the page now stands, so it
 * travels the same path while the page moves under it. **The layer that moves the page must not be a texture while it
 * flies** (`PageStage` asks [CoverFlights.holdsFlyer]): a texture is cut at its own edge, and the flyer spends its
 * flight outside the page. **Nor may anything around the bed cut what it draws**: it stands on the page behind its
 * list, never inside a lazy list or anything else that scrolls, which clips what it holds at its edges (sideways only
 * 30 dp past them). The title page's Hanji rebuild put it in the list's first item with the hero, and the flyer was cut
 * to the incoming page: over Home it was never seen.
 */
@Stable
public class FlightBed {
    internal var coordinates: LayoutCoordinates? = null

    /** The page the bed is on: what moves it, and its frame. */
    internal var page: FlightPage? = null

    /** The layers a flyer drawn here fades the card's drawing in, as it goes between it and a hero's look. */
    internal var layers: FlyerLayers? = null
}

/**
 * The layers a flyer fades in: [card], the card's drawing, as it turns into the hero's look; [overlay], what stands on
 * the card's picture (its shade, its logo), which goes sooner.
 */
internal class FlyerLayers(val card: GraphicsLayer, val overlay: GraphicsLayer)

/**
 * Draws [bed]'s flyer, in a layer of its own, so a flight redraws this and nothing beside it: under what stands on the
 * picture, over the page's ground, and outside anything that scrolls ([FlightBed]). Off a stage it draws nothing.
 */
@Composable
public fun FlightBedLayer(bed: FlightBed, modifier: Modifier = Modifier) {
    val page = LocalFlightPage.current ?: return
    val deck = page.flights.deck
    val card = rememberGraphicsLayer()
    val overlay = rememberGraphicsLayer()
    val layers = remember(card, overlay) { FlyerLayers(card, overlay) }
    SideEffect {
        bed.page = page
        bed.layers = layers
    }
    Spacer(
        modifier
            .fillMaxSize()
            .onPlaced { bed.coordinates = it }
            .graphicsLayer { alpha = deck.bedAlpha(bed) }
            .drawBehind { with(deck) { drawBed(bed) } }
    )
}
