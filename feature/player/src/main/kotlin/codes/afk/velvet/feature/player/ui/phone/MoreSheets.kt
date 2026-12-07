package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetActionGroup
import codes.afk.velvet.core.designsystem.component.SheetInk
import codes.afk.velvet.core.designsystem.component.scrollFade
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.hanji.QualityTag
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ReleaseAboutUi
import codes.afk.velvet.feature.player.delayLabel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Between two groups of a sheet, and between the last and what a sheet says under it. */
internal val GroupGap = 12.dp

/** A sheet's own words (a release's facts, its rows) stand where its title does, 20 in. */
internal val SheetWordsSide = 20.dp

// The delay's stepper: two round buttons 40 across, the chrome's 10 %, either side of the value, their edges as far in
// as the sheet's words.
private val StepSize = 40.dp
private val StepGlyph = 20.dp

// The steppers answer in 48 dp: 4 dp more each side, which the stepper's side padding gives up.
private val StepBleed = (MinimumTouchTarget - StepSize) / 2

// About this release: its facts as the stats lay theirs out, names 64 wide, 10 before their values, 4 apart.
private val FactName = 64.dp
private val FactGap = 10.dp
private val FactRowGap = 4.dp
private val BadgeGap = 6.dp

/** Ten steps of a delay at once, for a long press. */
private const val BIG_STEP = 10

/**
 * More (the mock's `pl-more`): the rest of the player one tap away, each with what it is set to: the chapters when the
 * file has them ("4 of 12"), the cast when it can be asked for, the picture's fit, the sleep timer, the two delays, the
 * stats, and what the release playing is. A row opens its sheet in this one's place; the stats put the sheet away.
 * Taller than the room under its name, it scrolls.
 */
@Composable
internal fun MoreActions(state: PlayerUiState, actions: PlayerActions) {
    val tuning = state.tuning
    val open = actions.controls::onOpenPanel
    val rows =
        listOfNotNull(
            chaptersAction(state.chapters, open),
            castAction(state.cast, open),
            SheetAction(
                VelvetGlyph.PictureFit,
                stringResource(R.string.player_picture),
                { open(PlayerPanel.Fit) },
                value = fitName(tuning.fit),
            ),
            SheetAction(
                VelvetGlyph.Timer,
                stringResource(R.string.player_sleep),
                { open(PlayerPanel.Sleep) },
                value =
                    tuning.sleepMinutesLeft?.let { stringResource(R.string.player_sleep_left, it) }
                        ?: sleepName(tuning.sleep),
            ),
            SheetAction(
                VelvetGlyph.Clock,
                stringResource(R.string.player_audio_delay),
                { open(PlayerPanel.AudioDelay) },
                value = delayLabel(tuning.audioDelayMs),
            ),
            SheetAction(
                VelvetGlyph.Captions,
                stringResource(R.string.player_subtitle_delay),
                { open(PlayerPanel.SubtitleDelay) },
                value = delayLabel(tuning.subtitleDelayMs),
            ),
            SheetAction(
                VelvetGlyph.Stats,
                stringResource(R.string.player_stats),
                // The stats stand where the transport does (the mock's `stats` state has the controls hidden): choosing
                // them puts the sheet and the controls away, so they show at once.
                {
                    actions.controls.onToggleStats()
                    actions.controls.onToggleControls()
                },
                value = stringResource(R.string.player_info_on).takeIf { state.stats != null },
            ),
            state.about?.let {
                SheetAction(VelvetGlyph.Info, stringResource(R.string.player_about), { open(PlayerPanel.About) })
            },
        )
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().scrollFade(scroll).verticalScroll(scroll).testTag("player:more")) {
        SheetActionGroup(rows.toImmutableList())
        Spacer(Modifier.height(sheetFoot()))
    }
}

/** The chapters' row, with where the playhead is among them ("3 of 12"): only for a file with chapters. */
@Composable
private fun chaptersAction(chapters: ChaptersUi, open: (PlayerPanel) -> Unit): SheetAction? {
    if (chapters.list.isEmpty()) return null
    val count = chapters.list.size
    return SheetAction(
        VelvetGlyph.Chapters,
        stringResource(R.string.player_chapters),
        { open(PlayerPanel.Chapters) },
        value = chapters.current?.let { stringResource(R.string.player_chapter_of, it + 1, count) } ?: count.toString(),
    )
}

/** The audio or the subtitle delay: earlier and later either side of the value, 10 ms a tap and 100 ms a long press. */
@Composable
internal fun DelayStepper(audio: Boolean, delayMs: Int, actions: PlayerActions) {
    val nudge: (Int) -> Unit = if (audio) actions.tuning::onNudgeAudioDelay else actions.tuning::onNudgeSubtitleDelay
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SheetWordsSide - StepBleed),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Step(VelvetGlyph.Minus, stringResource(R.string.player_earlier), { nudge(-1) }, { nudge(-BIG_STEP) })
            BasicText(
                delayLabel(delayMs),
                Modifier.weight(1f).testTag("player:delay"),
                style = VelvetTheme.typography.sheetHeadTitle.copy(textAlign = TextAlign.Center),
            )
            Step(VelvetGlyph.Plus, stringResource(R.string.player_later), { nudge(1) }, { nudge(BIG_STEP) })
        }
        Spacer(Modifier.height(sheetFoot()))
    }
}

@Composable
private fun Step(icon: VelvetGlyph, description: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    Box(
        Modifier.pressable(onClick, onLongClick = onLongClick, contentDescription = description)
            .padding(StepBleed)
            .size(StepSize)
            .background(VelvetColors.chromeOn, VelvetShapes.circle)
            .testTag("player:delay-$description"),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(icon, null, Modifier.size(StepGlyph), tint = VelvetColors.chrome)
    }
}

/**
 * About this release: what plays, as the viewer would describe it (its badges, file, size, service and add-on), never
 * its link; and the way to another release. Nothing while the release is not known.
 */
@Composable
internal fun AboutRelease(about: ReleaseAboutUi?, actions: PlayerActions) {
    if (about == null) return
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().scrollFade(scroll).verticalScroll(scroll)) {
        Column(
            Modifier.padding(horizontal = SheetWordsSide).testTag("player:about"),
            verticalArrangement = Arrangement.spacedBy(FactRowGap),
        ) {
            if (about.badges.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(BadgeGap)) {
                    about.badges.forEach { QualityTag(it) }
                }
            }
            about.fileName?.let { Fact(stringResource(R.string.player_file), it) }
            about.size?.let { Fact(stringResource(R.string.player_size), "${it.value} ${it.unit}") }
            about.service?.let { Fact(stringResource(R.string.player_service), it) }
            about.addon?.let { Fact(stringResource(R.string.player_addon), it) }
        }
        SheetActionGroup(
            persistentListOf(
                SheetAction(VelvetGlyph.Layers, stringResource(R.string.player_streams), actions::openSources)
            ),
            Modifier.padding(top = GroupGap),
        )
        Spacer(Modifier.height(sheetFoot()))
    }
}

@Composable
private fun Fact(name: String, value: String) {
    val type = VelvetTheme.type
    val quiet = SheetInk.quiet
    Row(horizontalArrangement = Arrangement.spacedBy(FactGap)) {
        BasicText(name, Modifier.width(FactName), style = type.sub, color = { quiet })
        BasicText(value, style = type.fileName, color = { VelvetColors.fg })
    }
}
