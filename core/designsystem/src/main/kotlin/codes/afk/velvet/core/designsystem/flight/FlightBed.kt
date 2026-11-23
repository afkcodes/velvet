package codes.afk.velvet.core.designsystem.flight

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
 * flight outside the page.
 */
@Stable
public class FlightBed {
    internal var coordinates: LayoutCoordinates? = null

    /** The page the bed is on: what moves it, and its frame. */
    internal var page: FlightPage? = null

    /** A layer the card's drawing fades in, as a flyer drawn here goes between it and a hero's look. */
    internal var fade: GraphicsLayer? = null
}

/**
 * Draws [bed]'s flyer, in a layer of its own, so a flight redraws this and nothing beside it: under what stands on the
 * picture, over the page's ground. Off a stage it draws nothing.
 */
@Composable
public fun FlightBedLayer(bed: FlightBed, modifier: Modifier = Modifier) {
    val page = LocalFlightPage.current ?: return
    val deck = page.flights.deck
    val fade = rememberGraphicsLayer()
    SideEffect {
        bed.page = page
        bed.fade = fade
    }
    Spacer(
        modifier
            .fillMaxSize()
            .onPlaced { bed.coordinates = it }
            .graphicsLayer { alpha = deck.bedAlpha(bed) }
            .drawBehind { with(deck) { drawBed(bed) } }
    )
}
