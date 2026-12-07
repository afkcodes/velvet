package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.model.MetaPreview

/**
 * A title's tile in a row on TV (`.vv-tile.tv-card`, 112 x 168): its backdrop cut as its hero cuts it, under the shade
 * at its foot with its logo there, or its poster with its name where it has no backdrop ([TileFoot]), in a `TvCard`
 * with the one TV focus. OK calls [onClick], hold OK [onLongClick]. The picture is decoded at the tile's size, cut to
 * its corners with the shade at its foot in it ([rememberCardArtwork]), into graphics memory; the focus light reads a
 * small copy of it ([rememberHaloArt]).
 */
@Composable
public fun TvPosterCard(
    title: MetaPreview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val width = CardKind.Poster.tvWidth
    val art = title.art
    val size = DpSize(width, width / CardKind.Poster.aspectRatio)
    val artwork = rememberCardArtwork(art.cover, size, HeroArtAlignment, TileShade)
    TvCard(
        artwork = artwork,
        contentDescription = title.name,
        onClick = onClick,
        modifier = modifier,
        kind = CardKind.Poster,
        onLongClick = onLongClick,
        halo = rememberHaloArt(art.cover),
    ) {
        TileFoot(art, width, Modifier.fillMaxSize(), shadedPicture = artwork)
    }
}

/** The title's page, which a card of it opens and whose hero its picture flies into. */
public val MetaPreview.flightKey: FlightKey
    get() = FlightKey(type.value, id)

private val Year = Regex("""\d{4}""")

/** What goes under a tile: its year and first genre ("2023 · Drama"), or as much as is known; null for neither. */
public val MetaPreview.posterLine: String?
    get() = listOfNotNull(year, genres.firstOrNull()).joinToString(" · ").ifEmpty { null }

/** The year the title came out ("2023"), from what the add-on says of its release; null when it says none. */
public val MetaPreview.year: String?
    get() = releaseInfo?.let { Year.find(it)?.value }
