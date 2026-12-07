package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import codes.afk.velvet.core.designsystem.focus.CardSlot
import codes.afk.velvet.core.designsystem.focus.HaloArt
import codes.afk.velvet.core.designsystem.focus.LocalCardPlace
import codes.afk.velvet.core.designsystem.focus.ReportFocus
import codes.afk.velvet.core.designsystem.focus.TvCardScope
import codes.afk.velvet.core.designsystem.focus.rememberCardFocus
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** The card's width on TV: from the Marquee mockups. */
public val CardKind.tvWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 106.dp
            CardKind.Wide -> 220.dp
        }

/**
 * The base focusable card on TV: [artwork] in a rounded card of a [kind] (2:3 poster or 16:9), with [content] drawn
 * over it (progress, a badge) and an optional [label] below. Focus, click and [onLongClick] come from tv-material;
 * focus looks as ADR 0020 has it (amended 2026-12-07), the one treatment for every card: the card grows to 1.08, its
 * own picture glows behind it (the Projector light) and its name turns the exact accent, with no ring. Nothing on the
 * screen dims. The [label] draws the name in [TvCardScope.nameInk], which is read while drawing.
 *
 * Inside a `TvCardRow` the card knows its place in the row, which glides to it; the caller says nothing about it. Rows
 * leave room enough for the light around their cards. [contentDescription] is what a screen reader says. [artwork] in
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
    label: (@Composable TvCardScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val interactions = remember { MutableInteractionSource() }
    val place = LocalCardPlace.current
    val focused = interactions.collectIsFocusedAsState()
    val slot = remember(place, focused) { CardSlot(place, focused) }
    ReportFocus(slot)
    val focus = rememberCardFocus(kind, artwork, halo, slot)
    Box(modifier.then(focus.lift).width(kind.tvWidth)) {
        Column(focus.card) {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(kind.aspectRatio)
                    .then(focus.art)
                    .clip(VelvetShapes.art)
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
