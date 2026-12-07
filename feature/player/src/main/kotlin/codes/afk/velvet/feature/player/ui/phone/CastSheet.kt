package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetInk
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.component.scrollFade
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.ui.PersonPhoto
import codes.afk.velvet.feature.player.PlayerCastUi
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.R
import kotlinx.collections.immutable.ImmutableList

// The episodes' own list: rows 4 apart, 7 by 8 of padding, 12 between the picture and the words.
private val RowGap = 4.dp
private val RowPadV = 7.dp
private val RowPadH = 8.dp
private val RowGapInside = 12.dp
private val PhotoSize = 48.dp
private val MessageTop = 4.dp

/** More's row of the cast, while there is a cast to ask for. */
@Composable
internal fun castAction(cast: PlayerCastUi?, open: (PlayerPanel) -> Unit): SheetAction? {
    if (cast == null) return null
    return SheetAction(VelvetGlyph.Cast, stringResource(R.string.player_cast), { open(PlayerPanel.Cast) })
}

/**
 * Cast: who is in this film or this episode, with who they play. A list to read: a person's page would open over the
 * player, which has to be the page on top (ADR 0019).
 */
@Composable
internal fun CastList(cast: PlayerCastUi?) {
    when (cast) {
        null,
        PlayerCastUi.Looking -> Message { Spinner(Modifier.testTag("player:cast-looking")) }
        PlayerCastUi.Nobody -> Message { Words(stringResource(R.string.player_cast_nobody)) }
        PlayerCastUi.Failed -> Message { Words(stringResource(R.string.player_cast_failed)) }
        is PlayerCastUi.People -> People(cast.members)
    }
}

@Composable
private fun People(members: ImmutableList<CastMember>) {
    val list = rememberLazyListState()
    LazyColumn(
        Modifier.fillMaxWidth().scrollFade(list).testTag("player:cast"),
        list,
        contentPadding = PaddingValues(start = RowPadH, end = RowPadH, bottom = sheetFoot()),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        items(members, key = { it.personId }, contentType = { "person" }) { PersonRow(it) }
    }
}

@Composable
private fun PersonRow(member: CastMember) {
    val typography = VelvetTheme.typography.player
    Row(
        Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = SheetWordsSide - RowPadH, vertical = RowPadV)
            .testTag("player:cast-${member.personId}"),
        horizontalArrangement = Arrangement.spacedBy(RowGapInside),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonPhoto(member.photo, PhotoSize, arrives = true)
        Column(Modifier.weight(1f)) {
            BasicText(
                member.name,
                style = typography.episodeTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            member.character?.let {
                BasicText(
                    it,
                    style = typography.episodeMeta.copy(color = SheetInk.quiet),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Message(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = SheetWordsSide, end = SheetWordsSide, top = MessageTop)) {
        content()
        Spacer(Modifier.height(sheetFoot()))
    }
}

@Composable
private fun Words(text: String) {
    BasicText(
        text,
        Modifier.testTag("player:cast-message"),
        style = VelvetTheme.typography.sheetExplainer.copy(color = SheetInk.quiet),
    )
}
