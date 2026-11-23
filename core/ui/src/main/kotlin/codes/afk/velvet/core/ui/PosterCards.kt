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
import codes.afk.velvet.core.designsystem.component.CardCaption
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.phoneHeight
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
 * A poster in a catalog row on the phone (128 x 192), its name and [caption] under it ("2023 · Drama" unless said
 * otherwise): tap calls [onClick], which opens the title's page, and the poster flies into that page's hero; a long
 * press [onLongClick] (its menu). A title without a picture, or whose picture fails, shows its name on the card too.
 */
@Composable
public fun PhonePosterCard(
    title: MetaPreview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = title.posterLine,
    onLongClick: (() -> Unit)? = null,
) {
    val width: Dp = CardKind.Poster.phoneWidth
    val artwork = rememberAsyncArtwork(title.poster, width, CardKind.Poster.phoneHeight, arrives = true)
    PhoneCard(
        artwork = artwork,
        contentDescription = title.name,
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Poster,
        onLongClick = onLongClick,
        label = { CardCaption(title.name, caption) },
        flight = title.flightKey,
    ) {
        if (artwork.isMissing()) NameInPlaceOfPicture(title.name)
    }
}

/** The title's page, which a card of it opens and whose hero its picture flies into. */
public val MetaPreview.flightKey: FlightKey
    get() = FlightKey(type.value, id)

private val Year = Regex("""\d{4}""")

/** What goes under a poster: its year and first genre ("2023 · Drama"), or as much as is known; null for neither. */
public val MetaPreview.posterLine: String?
    get() = listOfNotNull(year, genres.firstOrNull()).joinToString(" · ").ifEmpty { null }

/** The year the title came out ("2023"), from what the add-on says of its release; null when it says none. */
public val MetaPreview.year: String?
    get() = releaseInfo?.let { Year.find(it)?.value }

@Composable
private fun NameInPlaceOfPicture(name: String) {
    Box(Modifier.fillMaxSize().padding(VelvetSpacing.sm), contentAlignment = Alignment.Center) {
        BasicText(
            name,
            style = VelvetTheme.typography.cardTitle.copy(color = VelvetColors.fg2, textAlign = TextAlign.Center),
            maxLines = FALLBACK_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
