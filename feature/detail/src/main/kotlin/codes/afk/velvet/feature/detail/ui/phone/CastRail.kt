package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.ui.PhoneCastPlaceholder
import codes.afk.velvet.core.ui.PhoneCastTile
import codes.afk.velvet.feature.detail.CastUi
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.R

private val TilesTop = 14.dp
private val TileGap = 4.dp

/** A tile is wider than its picture, so the first picture stands at the section's edge. */
private val TileBleed = 8.dp
private const val PLACEHOLDERS = 5

/** "Cast": who is in the title, in a row that scrolls sideways. A tap opens the person's page. */
@Composable
internal fun CastRail(cast: CastUi, actions: DetailActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(
            stringResource(R.string.detail_cast),
            Modifier.padding(start = SectionSide, end = SectionSide, top = SectionTop),
        )
        LazyRow(
            Modifier.padding(top = TilesTop).testTag("detail:cast"),
            contentPadding = PaddingValues(horizontal = SectionSide - TileBleed),
            horizontalArrangement = Arrangement.spacedBy(TileGap),
            userScrollEnabled = cast is CastUi.People,
        ) {
            when (cast) {
                CastUi.Loading ->
                    items(PLACEHOLDERS, key = { "placeholder$it" }, contentType = { "placeholder" }) {
                        PhoneCastPlaceholder()
                    }
                is CastUi.People ->
                    items(cast.members, key = { it.personId }, contentType = { "person" }) { member ->
                        PhoneCastTile(
                            member,
                            { actions.onOpenPerson(member) },
                            Modifier.testTag("cast:${member.personId}"),
                        )
                    }
            }
        }
    }
}
