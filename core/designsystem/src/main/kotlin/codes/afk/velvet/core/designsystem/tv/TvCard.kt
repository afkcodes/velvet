package codes.afk.velvet.core.designsystem.tv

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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.CardPivot
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** Default widths from the prototype (px at 1080p divided by two). */
private val CardKind.tvWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 106.dp
            CardKind.Wide -> 200.dp
        }

/**
 * The base focusable card on TV: [artwork] in a 12 dp card of a [kind] (2:3 poster or 16:9), with [content] drawn over
 * it (progress, a logo, a badge) and an optional [label] below. Focus, click and [onLongClick] come from tv-material;
 * how focus looks comes from the theme's `FocusStyle` (Projector: scale, the other cards dimmed, light spilling from
 * the card's own artwork), and nothing is drawn as a border.
 *
 * A row passes [CardPivot.Start] for the card pinned to its left edge so the card grows away from the edge. Rows leave
 * `FocusStyle.reach` of unclipped room around their cards. [contentDescription] is what a screen reader says.
 */
@Composable
public fun TvCard(
    artwork: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    pivot: TransformOrigin = CardPivot.Center,
    onLongClick: (() -> Unit)? = null,
    label: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val interactions = remember { MutableInteractionSource() }
    val effect = VelvetTheme.focusStyle.rememberCardEffect(interactions, kind, artwork, pivot)
    Box(modifier.then(effect.lift).width(kind.tvWidth)) {
        Column {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(kind.aspectRatio)
                    .then(effect.frame)
                    .then(effect.surface)
                    .background(VelvetColors.s2)
            ) {
                Image(
                    artwork,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                content()
            }
            if (label != null) Box(effect.label) { label() }
        }
        TvFocusTarget(
            onClick = onClick,
            onLongClick = onLongClick,
            interactions = interactions,
            modifier = Modifier.matchParentSize().semantics { this.contentDescription = contentDescription },
        )
    }
}
