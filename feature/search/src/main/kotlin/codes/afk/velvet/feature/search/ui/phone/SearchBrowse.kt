package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.component.SectionHeadingLine
import codes.afk.velvet.core.designsystem.phone.ArtTile
import codes.afk.velvet.core.designsystem.phone.ArtTileHeight
import codes.afk.velvet.core.designsystem.theme.mockHeight
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.search.BrowseTile
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import kotlinx.collections.immutable.ImmutableList

// `.sec`: 32 dp above the heading; `.tiles`: 14 dp under it, two columns 16 dp in and 12 dp apart each way.
private val SectionTop = 32.dp
private val TilesTop = 14.dp
private val TileGap = 12.dp
private const val COLUMNS = 2

/** What a tile's picture is decoded at: half the POCO's width less its gutters, by the tile's height. */
private val TileWidth = 176.dp

/**
 * "Browse", `search.html`'s `.sec` and `.tiles`: a genre's tile, two a line, on the backdrop of the first title its
 * catalog lists in it. A tap opens that catalog on the genre. At most eight, so a plain grid, not a lazy one.
 */
@Composable
internal fun BrowseGenres(tiles: ImmutableList<BrowseTile>, actions: SearchActions, modifier: Modifier = Modifier) {
    Column(modifier.testTag("search:browse")) {
        Box(Modifier.mockHeight(SectionTop + SectionHeadingLine + TilesTop)) {
            SectionHeader(
                stringResource(R.string.search_browse),
                Modifier.padding(start = Gutter, end = Gutter, top = SectionTop),
            )
        }
        Column(
            Modifier.padding(start = Gutter, end = Gutter),
            verticalArrangement = Arrangement.spacedBy(TileGap),
        ) {
            remember(tiles) { tiles.chunked(COLUMNS) }
                .forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                        line.forEach { tile -> GenreTile(tile, actions, Modifier.weight(1f)) }
                        // An odd last tile keeps a column's width.
                        if (line.size < COLUMNS) Spacer(Modifier.weight(1f))
                    }
                }
        }
    }
}

@Composable
private fun GenreTile(tile: BrowseTile, actions: SearchActions, modifier: Modifier = Modifier) {
    ArtTile(
        art = tile.art?.let { rememberArtwork(it, TileWidth, ArtTileHeight, arrives = true) },
        label = tile.genre,
        onClick = { actions.onBrowse(tile) },
        modifier = modifier.testTag("search:browse:${tile.genre}"),
    )
}
