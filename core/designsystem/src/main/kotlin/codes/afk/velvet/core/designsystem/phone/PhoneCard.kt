package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.art
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The card's width on the phone, from the Home mock: a title's tile 128 (`.vv-tile`), a still 220 (`.cw`). */
public val CardKind.phoneWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 128.dp
            CardKind.Wide -> 220.dp
        }

/** The picture's height on the phone: a tile 192 (2:3), a still 123.75 (16:9). */
public val CardKind.phoneHeight: Dp
    get() = phoneWidth / aspectRatio

/**
 * What stands under a phone card, as the mock sets it: under a still its progress (10 and 4), its title (9 and 20) and
 * its line (17); under a tile its title (9 and 19) and its line (17).
 */
private val CardKind.captionHeight: Dp
    get() =
        when (this) {
            CardKind.Poster -> 45.dp
            CardKind.Wide -> 60.dp
        }

/**
 * A phone card with what stands under it, from the top of the picture to the foot of its last line. A row of them is
 * laid out this tall, so the rounding of each line to whole pixels never adds up down the page.
 */
public val CardKind.phoneCardHeight: Dp
    get() = phoneHeight + captionHeight

/**
 * The base tappable card on the phone: [artwork] in Hanji's art (`.vv-art`: radius 12, a hairline, a soft shadow on the
 * light paper) of a [kind] (2:3 tile or 16:9 still), cut to fill it at [alignment], with [content] drawn over it (a
 * logo, a tag) and an optional [label] below (`CardLines`). It goes down to 96.5 % while pressed, as Uta's tiles do; a
 * long press calls [onLongClick] (its menu). There is no focus effect: that is the TV's language. [contentDescription]
 * is what a screen reader says.
 */
@Composable
public fun PhoneCard(
    artwork: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    onLongClick: (() -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    label: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val colors = VelvetTheme.colors
    Column(
        modifier
            .width(kind.phoneWidth)
            .pressable(onClick, PressScale.TILE, onLongClick = onLongClick, contentDescription = contentDescription)
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(kind.phoneHeight)
                .art(colors)
                .paint(artwork, sizeToIntrinsics = false, alignment = alignment, contentScale = ContentScale.Crop)
        ) {
            content()
        }
        label?.invoke()
    }
}
