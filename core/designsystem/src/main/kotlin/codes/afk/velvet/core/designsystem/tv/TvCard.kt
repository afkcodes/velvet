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
import codes.afk.velvet.core.designsystem.perf.PerfSwitch
import codes.afk.velvet.core.designsystem.perf.PerfSwitches
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The card's width on TV: from the Marquee mockups. */
public val CardKind.tvWidth: Dp
    get() =
        when (this) {
            CardKind.Poster -> 106.dp
            CardKind.Wide -> 220.dp
        }

/**
 * The base focusable card on TV: [artwork] in a radius-10 card of a [kind] (2:3 poster or 16:9), with [content] drawn
 * over it (progress, a badge), an optional [logo] over that and an optional [label] below. A [logo] applies the
 * modifier it is given to the logo itself; in styles that float the logo (Depth) that is what lifts it off the artwork.
 * Focus, click and [onLongClick] come from tv-material; how focus looks comes from the theme's `FocusStyle` (Projector,
 * Loupe or Depth), and nothing is drawn as a border.
 *
 * Inside a `TvCardRow` the card knows its place in the row and so how far it is from the focused card, and where it
 * grows from; the caller says nothing about it. Rows leave `FocusStyle.reach` of unclipped room around their cards.
 * [contentDescription] is what a screen reader says. [artwork] in graphics memory (a hardware bitmap, which software
 * cannot read) comes with its [halo]: where a focus style that lights the card with its colours gets them.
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
    label: (@Composable () -> Unit)? = null,
    logo: (@Composable BoxScope.(floating: Modifier) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val interactions = remember { MutableInteractionSource() }
    val place = LocalCardPlace.current
    val focused = interactions.collectIsFocusedAsState()
    val slot = remember(place, focused) { CardSlot(place, focused) }
    ReportFocus(slot)
    val effect = VelvetTheme.focusStyle.rememberCardEffect(kind, artwork, halo, slot)
    Box(modifier.then(effect.lift).width(kind.tvWidth)) {
        Column {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(kind.aspectRatio)
                    .then(effect.frame)
                    .then(effect.surface)
                    .background(VelvetColors.card)
            ) {
                // Off only in the profile build's TV Home bisect (tools/tv-home-bisect.md).
                if (PerfSwitches.isOn(PerfSwitch.CardArt)) {
                    Image(
                        artwork,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                content()
                if (logo != null) logo(effect.logo)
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
