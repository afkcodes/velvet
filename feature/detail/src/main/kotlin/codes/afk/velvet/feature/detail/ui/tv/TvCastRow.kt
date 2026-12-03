package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.ui.TvCastTile
import codes.afk.velvet.feature.detail.CastUi
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.R

/** Room inside the row for a focused circle's growth and its shadow, which the row would cut at its edge. */
private val FocusRoom = 16.dp
private val TileGap = 14.dp

/**
 * "Cast" on TV, once the people are known: a row of circles that take focus. OK opens the person's page, and Back from
 * it returns to them.
 */
@Composable
internal fun TvCastRow(cast: CastUi?, actions: DetailActions, modifier: Modifier = Modifier) {
    if (cast !is CastUi.People) return
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    val back = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (opened == null) return@LaunchedEffect
        // Play takes focus a frame after the page comes; the person has it a frame after that.
        withFrameNanos {}
        withFrameNanos {}
        back.requestFocus()
        opened = null
    }
    Column(modifier) {
        SectionHeader(stringResource(R.string.detail_cast), Modifier.padding(horizontal = VelvetSpacing.tvEdge))
        LazyRow(
            Modifier.focusRestorer().testTag("row:cast"),
            contentPadding = PaddingValues(horizontal = VelvetSpacing.tvEdge, vertical = FocusRoom),
            horizontalArrangement = Arrangement.spacedBy(TileGap),
        ) {
            items(cast.members, key = { it.personId }, contentType = { "person" }) { member ->
                TvCastTile(
                    member,
                    {
                        opened = member.personId
                        actions.onOpenPerson(member)
                    },
                    Modifier.testTag("cast:${member.personId}")
                        .then(if (member.personId == opened) Modifier.focusRequester(back) else Modifier),
                )
            }
        }
    }
}
