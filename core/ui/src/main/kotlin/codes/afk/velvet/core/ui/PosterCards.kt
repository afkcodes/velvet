package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.model.MetaPreview

private const val FALLBACK_LINES = 4

/**
 * A poster in a catalog row on TV: the title's picture in a `TvCard` with the Projector, Loupe or Depth focus the theme
 * says. OK calls [onClick], hold OK [onLongClick]. A title without a picture, or whose picture fails, shows its name on
 * the card instead of an empty rectangle. The picture is decoded in software at the card's size, because the focus halo
 * draws it into a bitmap.
 */
@Composable
public fun TvPosterCard(
    title: MetaPreview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val width = CardKind.Poster.tvWidth
    val artwork = rememberAsyncArtwork(title.poster, width, width / CardKind.Poster.aspectRatio)
    TvCard(
        artwork = artwork,
        contentDescription = title.name,
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Poster,
        onLongClick = onLongClick,
    ) {
        if (artwork.isMissing()) NameInPlaceOfPicture(title.name)
    }
}

/**
 * A poster in a catalog row on the phone: tap calls [onClick]. A title without a picture, or whose picture fails, shows
 * its name on the card. At least 48 dp in both directions.
 */
@Composable
public fun PhonePosterCard(title: MetaPreview, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val width: Dp = CardKind.Poster.phoneWidth
    val artwork = rememberAsyncArtwork(title.poster, width, width / CardKind.Poster.aspectRatio)
    PhoneCard(
        artwork = artwork,
        contentDescription = title.name,
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Poster,
    ) {
        if (artwork.isMissing()) NameInPlaceOfPicture(title.name)
    }
}

@Composable
private fun NameInPlaceOfPicture(name: String) {
    Box(Modifier.fillMaxSize().padding(VelvetSpacing.sm), contentAlignment = Alignment.Center) {
        BasicText(
            name,
            style = VelvetTheme.typography.titleMedium.copy(color = VelvetColors.fg2, textAlign = TextAlign.Center),
            maxLines = FALLBACK_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
