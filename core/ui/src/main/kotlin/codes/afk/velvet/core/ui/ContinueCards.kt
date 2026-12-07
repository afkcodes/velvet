package codes.afk.velvet.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import codes.afk.velvet.core.designsystem.component.CardCaption
import codes.afk.velvet.core.designsystem.component.StillProgress
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.phoneHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.tvWidth

/**
 * A continue-watching still on TV: a 16:9 picture with a progress bar, the title and "S2, E5 · 31 min left" under it.
 * OK resumes ([onClick]); hold OK opens the title ([onLongClick]).
 */
@Composable
public fun TvContinueCard(
    model: ContinueCardModel,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val width = CardKind.Wide.tvWidth
    val artwork = rememberAsyncArtwork(model.artwork, width, width / CardKind.Wide.aspectRatio)
    TvCard(
        artwork = artwork,
        contentDescription = "${model.name}, ${model.label}",
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Wide,
        onLongClick = onLongClick,
        halo = rememberHaloArt(model.artwork),
        label = { CardCaption(model.name, model.label, card = this) },
    ) {
        StillProgress(model.fraction)
    }
}

/**
 * A continue-watching still on the phone (236 x 133), its title and what is left under it: tap resumes, a long press
 * calls [onLongClick] (its menu).
 */
@Composable
public fun PhoneContinueCard(
    model: ContinueCardModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val width = CardKind.Wide.phoneWidth
    val artwork = rememberAsyncArtwork(model.artwork, width, CardKind.Wide.phoneHeight, arrives = true)
    PhoneCard(
        artwork = artwork,
        contentDescription = "${model.name}, ${model.label}",
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Wide,
        onLongClick = onLongClick,
        label = { CardCaption(model.name, model.label) },
    ) {
        StillProgress(model.fraction)
    }
}
