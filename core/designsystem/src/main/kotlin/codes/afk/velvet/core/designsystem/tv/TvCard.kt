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
import androidx.compose.ui.Modifier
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
import codes.afk.velvet.core.designsystem.focus.TvCardScope
import codes.afk.velvet.core.designsystem.focus.rememberCardFocus
import codes.afk.velvet.core.designsystem.hanji.cardArt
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
 * picture still on its way, a hairline over it) of a [kind] (2:3 tile or 16:9 still), with [content] drawn over it (a
 * tile's logo) and an optional [label] below (a still's progress, name and line). The art is drawn with no clip
 * ([cardArt]): [artwork] comes cut to fill the card at its corners where it is decoded (`rememberCardArtwork`), and
 * [content] keeps inside those corners. Focus, click and [onLongClick] come from tv-material; focus looks as ADR 0020
 * has it (amended 2026-12-07), the one treatment for every card: the card grows to 1.08, its own picture glows behind
 * it (the Projector light) and its name turns the exact accent, with no ring. Nothing on the screen dims. The [label]
 * draws the name in [TvCardScope.nameInk], which is read while drawing. On the light paper the art stands on a soft
 * shadow; on a dark one that shadow would not be seen, so none is drawn.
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
    width: Dp = kind.tvWidth,
    label: (@Composable TvCardScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val interactions = remember { MutableInteractionSource() }
    val place = LocalCardPlace.current
    val focused = interactions.collectIsFocusedAsState()
    val slot = remember(place, focused) { CardSlot(place, focused) }
    ReportFocus(slot)
    val focus = rememberCardFocus(kind, artwork, halo, slot)
    val colors = VelvetTheme.colors
    Box(modifier.then(focus.lift).then(if (width.isSpecified) Modifier.width(width) else Modifier)) {
        Column(focus.card) {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(kind.aspectRatio)
                    .then(focus.art)
                    .cardArt(colors, artwork)
                    .paint(artwork, sizeToIntrinsics = false, contentScale = ContentScale.Crop)
            ) {
                content()
            }
            label?.invoke(focus)
        }
        TvFocusTarget(
            onClick = onClick,
            onLongClick = onLongClick,
            interactions = interactions,
            modifier = Modifier.matchParentSize().semantics { this.contentDescription = contentDescription },
        )
    }
}
