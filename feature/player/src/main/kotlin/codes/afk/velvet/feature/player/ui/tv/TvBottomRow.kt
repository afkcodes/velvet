package codes.afk.velvet.feature.player.ui.tv

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.SeekBar
import codes.afk.velvet.core.designsystem.hanji.TimePill
import codes.afk.velvet.core.designsystem.hanji.TvCircleButton
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.hanji.waitRing
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.done
import codes.afk.velvet.feature.player.ui.rememberSeekReads
import codes.afk.velvet.feature.player.waiting
import kotlinx.collections.immutable.ImmutableList

// The mock's row: the transport 12 apart, its jumps and the chapters 44 across (glyph 22), Pause 52 (glyph 24); the
// pills that say what is on, 12 apart. The seek row: the times and the bar 16 apart.
private val ButtonGap = VelvetSpacing.s3
private val Jump = 44.dp
private val JumpGlyph = 22.dp
private val Pause = 52.dp
private val PauseGlyph = 24.dp
private val SeekGap = VelvetSpacing.s4

// `.vv-chip`: 12 to each side of its words, 4 above and below; the count 8 after the chapter.
private val ChipSide = 12.dp
private val ChipAbove = 4.dp
private val ChipGap = 8.dp

/**
 * The transport on the left, with the chapters' button after it for a file that has them; and on the right the pills
 * that say what is on and open it: the subtitles, the audio, the playback info and the sources. While the step down is
 * offered, Up from any of them goes to its button above. [hint] is told what the focused transport button does with the
 * chapters.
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
        Modifier.fillMaxWidth().focusProperties { if (offered) up = targets.stepDown },
        horizontalArrangement = Arrangement.spacedBy(ButtonGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Transport(state, actions, targets.play, hint)
        Spacer(Modifier.weight(1f))
        TvPillButton(
            state.subtitleLabel,
            { actions.controls.onOpenPanel(PlayerPanel.Subtitles) },
            Modifier.focusRequester(targets.tracks).testTag("player:open-subtitles"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Captions,
        )
        TvPillButton(
            state.audioLabel?.substringBefore(" · ") ?: stringResource(R.string.player_audio),
            { actions.controls.onOpenPanel(PlayerPanel.Audio) },
            Modifier.testTag("player:open-audio"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Audio,
        )
        TvPillButton(
            stringResource(R.string.player_info),
            actions.controls::onToggleStats,
            Modifier.testTag("player:info"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Info,
        )
        TvPillButton(
            stringResource(UiR.string.sources_title),
            actions::openSources,
            Modifier.focusRequester(targets.sources).testTag("player:open-sources"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Layers,
        )
    }
}

/**
 * Back 10 seconds, play or pause, forward 10 seconds, and in a file with chapters the button that lists them. There,
 * holding OK on a jump goes to the start of the previous or the next chapter instead (Left and Right are the remote's
 * seeks and its focus moves, so the hold is the jumps' second action), and the chapter's chip says so while it has
 * focus.
 */
@Composable
private fun RowScope.Transport(state: PlayerUiState, actions: PlayerActions, play: FocusRequester, hint: ChapterHint) {
    val chapters = state.chapters.list.isNotEmpty()
    TvCircleButton(
        VelvetGlyph.Replay10,
        stringResource(R.string.player_seek_back),
        { actions.transport.onSeekBy(-SEEK_STEP_MS) },
        Modifier.hint(R.string.player_hold_previous_chapter, hint).testTag("player:seek-back"),
        diameter = Jump,
        glyph = JumpGlyph,
        onLongClick = if (chapters) ({ actions.transport.onChapter(ChapterJump.Previous) }) else null,
    )
    // While the film waits, Play wears the ring that says it: its fill is read while drawing, so the buffer's ticks
    // compose nothing of it.
    val waiting = state.waiting
    val done = rememberUpdatedState(waiting?.done)
    val colors = VelvetTheme.colors
    Box(if (waiting == null) Modifier else Modifier.waitRing(colors) { done.value }.testTag("player:waiting")) {
        TvCircleButton(
            if (state.isPlaying) VelvetGlyph.Pause else VelvetGlyph.Play,
            stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
            actions.transport::onTogglePlayPause,
            Modifier.focusRequester(play).testTag("player:play-pause"),
            diameter = Pause,
            glyph = PauseGlyph,
        )
    }
    TvCircleButton(
        VelvetGlyph.Forward10,
        stringResource(R.string.player_seek_forward),
        { actions.transport.onSeekBy(SEEK_STEP_MS) },
        Modifier.hint(R.string.player_hold_next_chapter, hint).testTag("player:seek-forward"),
        diameter = Jump,
        glyph = JumpGlyph,
        onLongClick = if (chapters) ({ actions.transport.onChapter(ChapterJump.Next) }) else null,
    )
    if (chapters) {
        TvCircleButton(
            VelvetGlyph.Chapters,
            stringResource(R.string.player_chapters),
            { actions.controls.onOpenPanel(PlayerPanel.Chapters) },
            Modifier.hint(R.string.player_chapters, hint).testTag("player:open-chapters"),
            diameter = Jump,
            glyph = JumpGlyph,
        )
    }
}

/** Makes [text] the [hint] while this has focus, and takes it away when focus leaves. */
private fun Modifier.hint(@StringRes text: Int, hint: ChapterHint): Modifier = onFocusChanged { focus ->
    if (focus.isFocused) hint.text = text else if (hint.text == text) hint.text = null
}

/**
 * The time played, the seek bar cut where each of the video's [chapters] starts, and the time left, each time in its
 * own dark pill. The position arrives a few times a second and is read only where it is drawn: the bar and the two
 * times draw again in layers of their own, and nothing composes with it.
 */
@Composable
internal fun TvSeekRow(live: PlayerLive, chapters: ImmutableList<ChapterUi>, modifier: Modifier = Modifier) {
    val reads = rememberSeekReads(live, chapters)
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SeekGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimePill(reads::elapsed, reads.elapsedShape, Modifier.graphicsLayer().testTag("player:elapsed"))
        SeekBar(
            reads::played,
            reads::buffered,
            Modifier.weight(1f).graphicsLayer().testTag("player:scrub"),
            chapters = reads.cuts,
        )
        TimePill(reads::left, reads.leftShape, Modifier.graphicsLayer().testTag("player:remaining"), end = true)
    }
}

/**
 * The chip over the seek bar of a file with chapters (`.vv-chip`): what the focused chapter button does ("Hold OK for
 * the next chapter", "Chapters"); else the chapter playing, by its name or its place ("Chapter 6"), and how many there
 * are ("of 12"). Before the first chapter it says nothing but keeps its place, so the bar never moves.
 */
@Composable
internal fun TvChapterChip(chapters: ChaptersUi, hint: ChapterHint) {
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.onScrim
    val held = hint.text?.let { stringResource(it) }
    val current = chapters.current?.takeIf { held == null }
    val named = current?.let { chapters.list.getOrNull(it)?.title }
    val words = held ?: named ?: current?.let { stringResource(R.string.player_chapter_number, it + 1) }
    val count = current?.let {
        if (named != null) stringResource(R.string.player_chapter_of, it + 1, chapters.list.size)
        else stringResource(R.string.player_chapter_count, chapters.list.size)
    }
    Row(
        Modifier.then(if (words != null) Modifier.overFill() else Modifier)
            .padding(horizontal = ChipSide, vertical = ChipAbove),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
    ) {
        BasicText(
            words.orEmpty(),
            Modifier.alignByBaseline().testTag("player:chapter-line"),
            style = type.chapter,
            color = { ink },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        count?.let {
            BasicText(it, Modifier.alignByBaseline(), style = type.chapterCount, color = { ink }, maxLines = 1)
        }
    }
}
