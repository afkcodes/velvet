package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** The card's width on the phone, from the Home mock: posters 128, stills 236. */
public val CardKind.phoneWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 128.dp
            CardKind.Wide -> 236.dp
        }

/** The picture's height on the phone, from the Home mock: posters 192, stills 133. */
public val CardKind.phoneHeight: Dp
    get() =
        when (this) {
            CardKind.Poster -> 192.dp
            CardKind.Wide -> 133.dp
        }

/** The caption under a phone card: 10 dp, a 14/18 title, 2 dp and a 12.5/17 line, as `CardCaption` sets them. */
private val PhoneCaptionHeight = 47.dp

/**
 * A phone card with its two-line caption, from the top of the picture to the foot of the caption. A row of them is laid
 * out this tall, so the rounding of each line to whole pixels never adds up down the page.
 */
public val CardKind.phoneCardHeight: Dp
    get() = phoneHeight + PhoneCaptionHeight

/**
 * The base tappable card on the phone: [artwork] in a radius-8 card of a [kind] (2:3 poster or 16:9), with [content]
 * drawn over it (progress, a logo, a badge) and an optional [label] below. It goes down to 96.5 % while pressed, as
 * Uta's tiles do; a long press calls [onLongClick] (its menu). There is no focus effect: that is the TV's language.
 * [contentDescription] is what a screen reader says. A card that opens a title's page says which ([flight]): tapped,
 * its picture flies into that page's hero, and back to it on Back.
 */
@Composable
public fun PhoneCard(
    artwork: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    onLongClick: (() -> Unit)? = null,
    label: (@Composable () -> Unit)? = null,
    flight: FlightKey? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val origin = rememberCoverOrigin(flight)
    Column(
        modifier
            .width(kind.phoneWidth)
            .pressable(
                onClick = {
                    origin.take()
                    onClick()
                },
                scale = PressScale.TILE,
                onLongClick = onLongClick,
                contentDescription = contentDescription,
            )
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(kind.phoneHeight)
                .clip(VelvetShapes.art)
                .then(origin.modifier)
                .background(VelvetColors.card)
        ) {
            Image(
                artwork,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            content()
        }
        label?.invoke()
    }
}
