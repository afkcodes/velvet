package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.phone.FrostPill
import codes.afk.velvet.core.designsystem.phone.LightPill
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.AlternativeUi
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.FailureUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SoundNoticeUi
import codes.afk.velvet.feature.player.failureMessage

// `.alt`: 14 below the words, as wide as the card, radius 16, padding 12 by 14, 10 between the words and the size.
private val AltAbove = 14.dp
private val AltRadius = 16.dp
private val AltPadV = 12.dp
private val AltPadH = 14.dp
private val AltGap = 10.dp
private val BadgeGap = 6.dp
private val FileAbove = 6.dp
private val UnitGap = 2.dp
private val NoteAbove = 12.dp

/**
 * A release that did not play (the mock's `pl-error`): why, in one sentence; the next best release, already chosen,
 * with its badges, file name and size; Play this one (from where it stopped) or Choose another. With no other release
 * on offer it offers to try again where that may help, and always the stream list.
 */
@Composable
internal fun FailureCard(
    kind: FailureKind,
    failure: FailureUi?,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val next = failure?.next
    ChoiceCard(modifier.testTag("player:error")) {
        WarningGlyph()
        Spacer(Modifier.height(HeadingAbove))
        Heading(
            stringResource(R.string.player_failed),
            failure?.message ?: failureMessage(kind, source = null, hasNext = false),
        )
        when {
            next != null -> {
                Spacer(Modifier.height(AltAbove))
                Alternative(next, picture)
            }
            failure?.searching == true -> {
                Spacer(Modifier.height(AltAbove))
                BasicText(stringResource(R.string.player_looking), style = VelvetTheme.typography.player.momentNote)
            }
        }
        FailurePills(kind, next != null, actions, picture)
        val resumeAt = failure?.resumeAt
        if (resumeAt != null && (next != null || kind.canRetry)) {
            Spacer(Modifier.height(NoteAbove))
            BasicText(
                stringResource(R.string.player_picks_up, resumeAt),
                style = VelvetTheme.typography.player.momentNote,
            )
        }
    }
}

/**
 * A release whose sound can't play here (no decoder takes its audio): the film plays on silent under the card. Why, in
 * one sentence under "No sound"; Choose another (the title's sources) or Keep watching, which puts the card away for
 * this video.
 */
@Composable
internal fun SoundNoticeCard(
    notice: SoundNoticeUi,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    ChoiceCard(modifier.testTag("player:no-sound")) {
        WarningGlyph()
        Spacer(Modifier.height(HeadingAbove))
        Heading(stringResource(R.string.player_no_sound), notice.message)
        Pills {
            LightPill(
                stringResource(R.string.player_choose_another),
                actions.leave::onChooseAnother,
                Modifier.testTag("player:another"),
                RemixIcon.Layers,
            )
            FrostPill(
                stringResource(R.string.player_keep_watching),
                actions.moments::onKeepWatchingSilent,
                picture,
                Modifier.testTag("player:keep-silent"),
            )
        }
    }
}

@Composable
private fun FailurePills(kind: FailureKind, hasNext: Boolean, actions: PlayerActions, picture: Backdrop?) {
    val another = stringResource(R.string.player_choose_another)
    Pills {
        when {
            hasNext -> {
                LightPill(
                    stringResource(R.string.player_play_this_one),
                    actions.moments::onPlayAlternative,
                    Modifier.testTag("player:play-alternative"),
                    icon = RemixIcon.Play,
                )
                FrostPill(
                    another,
                    actions.leave::onChooseAnother,
                    picture,
                    Modifier.testTag("player:another"),
                    RemixIcon.Layers,
                )
            }
            kind.canRetry -> {
                LightPill(
                    stringResource(R.string.player_retry),
                    actions.transport::onRetry,
                    Modifier.testTag("player:retry"),
                )
                FrostPill(
                    another,
                    actions.leave::onChooseAnother,
                    picture,
                    Modifier.testTag("player:another"),
                    RemixIcon.Layers,
                )
            }
            else ->
                LightPill(another, actions.leave::onChooseAnother, Modifier.testTag("player:another"), RemixIcon.Layers)
        }
    }
}

/** The next best release in a card of glass: its badges, its file name in DM Mono, its size. Never its link. */
@Composable
private fun Alternative(next: AlternativeUi, picture: Backdrop?) {
    val typography = VelvetTheme.typography.player
    Row(
        Modifier.fillMaxWidth()
            .frostGlass(picture, radius = AltRadius)
            .padding(horizontal = AltPadH, vertical = AltPadV)
            .testTag("player:alternative"),
        horizontalArrangement = Arrangement.spacedBy(AltGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(BadgeGap)) {
                next.release.badges.forEach { QualityBadge(it) }
            }
            next.fileName?.let {
                Spacer(Modifier.height(FileAbove))
                BasicText(it, style = typography.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        next.size?.let { size ->
            Row {
                BasicText(size.value, Modifier.alignByBaseline(), style = typography.size)
                Spacer(Modifier.width(UnitGap))
                BasicText(size.unit, Modifier.alignByBaseline(), style = typography.sizeUnit)
            }
        }
    }
}
