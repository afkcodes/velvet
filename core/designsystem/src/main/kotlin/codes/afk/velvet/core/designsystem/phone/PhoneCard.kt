package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** The card's width on the phone: from the prototype. */
public val CardKind.phoneWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 128.dp
            CardKind.Wide -> 256.dp
        }

/**
 * The base tappable card on the phone: [artwork] in a radius-10 card of a [kind] (2:3 poster or 16:9), with [content]
 * drawn over it (progress, a logo, a badge) and an optional [label] below. It sinks a little while pressed. There is no
 * focus effect: that is the TV's language. [contentDescription] is what a screen reader says.
 */
@Composable
public fun PhoneCard(
    artwork: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    label: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions)
    Column(
        modifier.width(kind.phoneWidth).pressScale(scale).tappable(interactions, onClick).semantics {
            this.contentDescription = contentDescription
        }
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(kind.aspectRatio).clip(VelvetShapes.art).background(VelvetColors.card)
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
