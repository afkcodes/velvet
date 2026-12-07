package codes.afk.velvet.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.CardLines
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.phoneHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.tvWidth

/** `.tv-card .sub`: the TV card's line stands 1 dp under its name. */
private val TvLineTop = 1.dp

/**
 * A continue-watching still on TV (`.tv-card`, 200 dp): a 16:9 picture, and under it the accent's progress, the title
 * and "S1 · E4 · 38 min left". OK resumes ([onClick]); hold OK opens the title ([onLongClick]).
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
        label = {
            // The name turns the exact accent as the card takes focus, read while drawing.
            val fg = VelvetTheme.colors.fg
            val name = remember(this, fg) { nameInk(fg) }
            CardLines(
                model.name,
                model.label.ifEmpty { null },
                progress = model.fraction,
                lineTop = TvLineTop,
                titleInk = name,
            )
        },
    )
}

/**
 * A continue-watching still on the phone (`.cw`, 220 dp): the picture, the accent's progress, the title and its line,
 * the episode in the ink before what is left ("**S1 · E4** · 38 min left"). Tap resumes; a long press calls
 * [onLongClick] (its menu).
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
        label = {
            CardLines(
                model.name,
                model.timeLeft,
                titleStyle = VelvetTheme.type.body,
                progress = model.fraction,
                lead = episodeLabel(model.videoId),
            )
        },
    )
}
