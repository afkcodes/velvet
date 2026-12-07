package codes.afk.velvet.feature.player.ui.tv

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvCircleIconButton
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS

/**
 * The transport on the left, with the chapters' button after it for a file that has them; and the buttons that open the
 * subtitles, the audio, the info and the stream list. While the step down is offered, Up from any of them goes to its
 * button above. [hint] is told what the focused transport button does with the chapters.
 */
@Composable
internal fun TvBottomRow(
    state: PlayerUiState,
    actions: PlayerActions,
    targets: FocusTargets,
    hint: ChapterHint,
) {
    val offered = state.stepDown?.offered == true
    Row(
        Modifier.focusProperties { if (offered) up = targets.stepDown },
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Transport(state, actions, targets.play, hint)
        Spacer(Modifier.weight(1f))
        TvButton(
            state.subtitleLabel,
            { actions.controls.onOpenPanel(PlayerPanel.Subtitles) },
            Modifier.focusRequester(targets.tracks).testTag("player:open-subtitles"),
            style = ButtonStyle.OverVideo,
            icon = VelvetGlyph.Captions,
        )
        TvButton(
            state.audioLabel?.substringBefore(" · ") ?: stringResource(R.string.player_audio),
            { actions.controls.onOpenPanel(PlayerPanel.Audio) },
            Modifier.testTag("player:open-audio"),
            style = ButtonStyle.OverVideo,
            icon = VelvetGlyph.Audio,
        )
        TvButton(
            stringResource(R.string.player_info),
            actions.controls::onToggleStats,
            Modifier.testTag("player:info"),
            style = ButtonStyle.OverVideo,
            icon = VelvetGlyph.Info,
        )
        TvButton(
            stringResource(UiR.string.sources_title),
            actions::openSources,
            Modifier.focusRequester(targets.sources).testTag("player:open-sources"),
            style = ButtonStyle.OverVideo,
            icon = VelvetGlyph.Layers,
        )
    }
}

/**
 * Back 10 seconds, play or pause, forward 10 seconds, and in a file with chapters the button that lists them. There,
 * holding OK on a jump goes to the start of the previous or the next chapter instead (Left and Right are the remote's
 * seeks and its focus moves, so the hold is the jumps' second action), and the chapter line says so while it has focus.
 */
@Composable
private fun RowScope.Transport(
    state: PlayerUiState,
    actions: PlayerActions,
    play: FocusRequester,
    hint: ChapterHint,
) {
    val chapters = state.chapters.list.isNotEmpty()
    TvCircleIconButton(
        VelvetGlyph.Replay10,
        stringResource(R.string.player_seek_back),
        { actions.transport.onSeekBy(-SEEK_STEP_MS) },
        Modifier.hint(R.string.player_hold_previous_chapter, hint).testTag("player:seek-back"),
        ButtonStyle.OverVideo,
        onLongClick = if (chapters) ({ actions.transport.onChapter(ChapterJump.Previous) }) else null,
    )
    val label = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play)
    TvCircleIconButton(
        if (state.isPlaying) VelvetGlyph.Pause else VelvetGlyph.Play,
        label,
        actions.transport::onTogglePlayPause,
        Modifier.focusRequester(play).testTag("player:play-pause"),
        ButtonStyle.Primary,
    )
    TvCircleIconButton(
        VelvetGlyph.Forward10,
        stringResource(R.string.player_seek_forward),
        { actions.transport.onSeekBy(SEEK_STEP_MS) },
        Modifier.hint(R.string.player_hold_next_chapter, hint).testTag("player:seek-forward"),
        ButtonStyle.OverVideo,
        onLongClick = if (chapters) ({ actions.transport.onChapter(ChapterJump.Next) }) else null,
    )
    if (chapters) {
        TvCircleIconButton(
            VelvetGlyph.Chapters,
            stringResource(R.string.player_chapters),
            { actions.controls.onOpenPanel(PlayerPanel.Chapters) },
            Modifier.hint(R.string.player_chapters, hint).testTag("player:open-chapters"),
            ButtonStyle.OverVideo,
        )
    }
}

/** Makes [text] the [hint] while this has focus, and takes it away when focus leaves. */
private fun Modifier.hint(@StringRes text: Int, hint: ChapterHint): Modifier = onFocusChanged { focus ->
    if (focus.isFocused) hint.text = text else if (hint.text == text) hint.text = null
}

/**
 * The line over the seek bar of a file with chapters: what the focused chapter button does ("Hold OK for the next
 * chapter", "Chapters"), else the name of the chapter playing, when the file names it. Its place is kept while it says
 * nothing, so the bar never moves.
 */
@Composable
internal fun TvChapterLine(chapters: ChaptersUi, hint: ChapterHint) {
    val text = hint.text?.let { stringResource(it) } ?: chapters.current?.let { chapters.list.getOrNull(it)?.title }
    BasicText(
        text.orEmpty(),
        Modifier.fillMaxWidth().testTag("player:chapter-line"),
        style = VelvetTheme.typography.meta.copy(color = VelvetColors.fg2),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
