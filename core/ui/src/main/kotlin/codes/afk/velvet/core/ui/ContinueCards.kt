package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.tvWidth

/** The picture darkens towards the bottom, so the logo and the progress track read on any artwork. */
private val Scrim = Brush.verticalGradient(0.45f to Color.Transparent, 1f to VelvetColors.ground.copy(alpha = 0.78f))

private val TvLogoBox = 105.dp to 27.dp
private val TvEdge = 9.dp
private val TvLogoBottom = 18.dp
private val TvTrackBottom = 7.dp
private const val TV_TRACK_DP = 2.5f
private val PhoneLogoBox = 140.dp to 34.dp
private val PhoneEdge = 12.dp
private val PhoneLogoBottom = 20.dp
private val PhoneTrackBottom = 10.dp
private const val PHONE_TRACK_DP = 3f

/**
 * A continue-watching card on TV: a wide picture with the title's logo and a solid progress track, the title and "S2 ·
 * E5 · 31 min left" under it. OK resumes ([onClick]); hold OK opens the title ([onLongClick]).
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
        label = { CardLabel(model) },
        logo = { floating -> CardLogo(model, TvLogoBox, TvEdge, TvLogoBottom, floating) },
    ) {
        Box(Modifier.fillMaxSize().background(Scrim))
        CardProgress(model.fraction, TV_TRACK_DP, TvEdge, TvTrackBottom)
    }
}

/**
 * A continue-watching card on the phone: tap resumes. A play badge sits in the corner, so the card reads as "resume"
 * and not "open".
 */
@Composable
public fun PhoneContinueCard(model: ContinueCardModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val width = CardKind.Wide.phoneWidth
    val artwork = rememberAsyncArtwork(model.artwork, width, width / CardKind.Wide.aspectRatio)
    PhoneCard(
        artwork = artwork,
        contentDescription = "${model.name}, ${model.label}",
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Wide,
        label = { CardLabel(model) },
    ) {
        Box(Modifier.fillMaxSize().background(Scrim))
        CardLogo(model, PhoneLogoBox, PhoneEdge, PhoneLogoBottom, Modifier)
        PlayBadge()
        CardProgress(model.fraction, PHONE_TRACK_DP, PhoneEdge, PhoneTrackBottom)
    }
}

@Composable
private fun CardLabel(model: ContinueCardModel) {
    val typography = VelvetTheme.typography
    Column(Modifier.padding(top = 8.dp)) {
        BasicText(model.name, style = typography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (model.label.isNotEmpty()) {
            BasicText(
                model.label,
                modifier = Modifier.padding(top = 2.dp),
                style = typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BoxScope.CardLogo(
    model: ContinueCardModel,
    box: Pair<Dp, Dp>,
    edge: Dp,
    bottom: Dp,
    modifier: Modifier = Modifier,
) {
    val logo = model.logo ?: return
    LogoImage(
        url = logo,
        isDark = model.logoIsDark,
        contentDescription = null,
        width = box.first,
        height = box.second,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = edge, bottom = bottom).then(modifier),
    )
}

@Composable
private fun BoxScope.CardProgress(
    fraction: Float,
    thickness: Float,
    edge: Dp,
    bottom: Dp,
) {
    if (fraction <= 0f) return
    ProgressTrack(
        fraction,
        thickness = thickness.dp,
        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = edge).padding(bottom = bottom),
    )
}

@Composable
private fun BoxScope.PlayBadge() {
    Box(
        Modifier.align(Alignment.TopEnd)
            .padding(10.dp)
            .size(32.dp)
            .background(VelvetColors.ground.copy(alpha = 0.55f), VelvetShapes.circle),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(PhosphorIcon.Play, contentDescription = null, modifier = Modifier.size(14.dp))
    }
}
