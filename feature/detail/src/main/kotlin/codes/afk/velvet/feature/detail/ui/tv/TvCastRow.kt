package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.ui.TvCastTile
import codes.afk.velvet.feature.detail.R
import kotlinx.collections.immutable.ImmutableList

/** Room inside the row for a focused circle's growth and its shadow, which the row would cut at its edge. */
private val FocusRoom = 16.dp
private val TileGap = 14.dp

/**
 * "Cast" on TV: the people in a row of circles that take focus. OK opens the person's page ([onOpen]); [focus] is put
 * on the one whose page was [opened].
 */
@Composable
internal fun TvCastRow(
    people: ImmutableList<CastMember>,
    onOpen: (CastMember) -> Unit,
    opened: Int?,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(stringResource(R.string.detail_cast), Modifier.padding(horizontal = VelvetSpacing.tvEdge))
        LazyRow(
            Modifier.focusRestorer().testTag("row:cast"),
            contentPadding = PaddingValues(horizontal = VelvetSpacing.tvEdge, vertical = FocusRoom),
            horizontalArrangement = Arrangement.spacedBy(TileGap),
        ) {
            items(people, key = { it.personId }, contentType = { "person" }) { member ->
                val returned = if (member.personId == opened) Modifier.focusRequester(focus) else Modifier
                TvCastTile(member, { onOpen(member) }, Modifier.testTag("cast:${member.personId}").then(returned))
            }
        }
    }
}
