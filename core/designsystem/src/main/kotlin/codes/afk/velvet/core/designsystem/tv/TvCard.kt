package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.CardSlot
import codes.afk.velvet.core.designsystem.focus.HaloArt
import codes.afk.velvet.core.designsystem.focus.LocalCardPlace
import codes.afk.velvet.core.designsystem.focus.ReportFocus
import codes.afk.velvet.core.designsystem.focus.rememberCardFocus
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The card's width on TV (the TV Home mock): a title's tile 112, a still 200. */
public val CardKind.tvWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 112.dp
            CardKind.Wide -> 200.dp
        }

/** The room between the cards of a TV row (`.th-rail`): 28 between stills, 20 between tiles. */
public val CardKind.tvGap: Dp
    get() =
        when (this) {
            CardKind.Poster -> 20.dp
            CardKind.Wide -> 28.dp
        }

/**
 * The base focusable card on TV (`.tv-card`): [artwork] in Hanji's art (radius 12, the ground's second surface under a
 * picture still on its way, a hairline over it) of a [kind] (2:3 tile or 16:9 still), cut to fill it at [alignment],
 * with [content] drawn over it (a tile's shade and logo) and an optional [label] below (a still's progress, name and
 * line). Focus, click and [onLongClick] come from tv-material; focus looks as ADR 0020 has it, the one treatment for
 * every card: the card grows to 1.08, its art takes a 3 dp ring in the accent, and its own picture glows behind it (the
 * Projector light). On the light paper the art stands on a soft shadow; on a dark one that shadow would not be seen, so
 * none is drawn.
 *
 * It is [width] wide, its kind's in a row; a grid passes [Dp.Unspecified] and sizes it with [modifier]. Inside a
 * `TvCardRow` the card knows its place in the row, which glides to it; the caller says nothing about it. Rows leave
 * room enough for the light around their cards. [contentDescription] is what a screen reader says. [artwork] in
 * graphics memory (a hardware bitmap, which software cannot read) comes with its [halo]: where the light gets its
 * colours.
 */
@Composable
public fun TvCard(
    artwork: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    onLongClick: (() -> Unit)? = null,
    halo: HaloArt? = null,
    alignment: Alignment = Alignment.Center,
    width: Dp = kind.tvWidth,
    label: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val interactions = remember { MutableInteractionSource() }
    val place = LocalCardPlace.current
    val focused = interactions.collectIsFocusedAsState()
    val slot = remember(place, focused) { CardSlot(place, focused) }
    ReportFocus(slot)
    val focus = rememberCardFocus(kind, VelvetRadius.sm, artwork, halo, slot)
    val ground = VelvetTheme.colors.surface2
    Box(modifier.then(focus.lift).then(if (width.isSpecified) Modifier.width(width) else Modifier)) {
        Column(focus.card) {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(kind.aspectRatio)
                    .then(focus.art)
                    .clip(VelvetShapes.sm)
                    .then(focus.rim)
                    .drawBehind { drawRect(ground) }
                    .paint(artwork, sizeToIntrinsics = false, alignment = alignment, contentScale = ContentScale.Crop)
            ) {
                content()
            }
            label?.invoke()
        }
        TvFocusTarget(
            onClick = onClick,
            onLongClick = onLongClick,
            interactions = interactions,
            modifier = Modifier.matchParentSize().semantics { this.contentDescription = contentDescription },
        )
    }
}
