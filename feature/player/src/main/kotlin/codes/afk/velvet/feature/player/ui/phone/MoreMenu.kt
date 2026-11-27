package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ReleaseAboutUi
import codes.afk.velvet.feature.player.delayLabel

/** The More popover is 280 wide (`.pop` in `pl-more`), and so are the delays it opens. */
internal val MoreWidth = 280.dp

/** About this release has a file name to show: a little wider. */
internal val AboutWidth = 330.dp

// The delay's stepper: two round buttons 40 across, the chrome's 10 %, either side of the value.
private val StepSize = 40.dp
private val StepGlyph = 20.dp
private val StepperPad = 6.dp

// The steppers answer in 48 dp: 4 dp more each side, which the stepper row's 6 dp padding gives up.
private val StepBleed = (MinimumTouchTarget - StepSize) / 2

// About this release: its facts as the stats lay theirs out, names 64 wide, 10 before their values, 4 apart.
private val FactName = 64.dp
private val FactGap = 10.dp
private val FactRowGap = 4.dp
private val BadgeGap = 6.dp
private val FactsFoot = 8.dp

/** Ten steps of a delay at once, for a long press. */
private const val BIG_STEP = 10

/**
 * More (the mock's `pl-more`): the rest of the player one tap away, each with what it is set to: the chapters when the
 * file has them (which open on the app's sheet), the sleep timer, the two delays, the stats, and what the release
 * playing is.
 */
@Composable
internal fun ColumnScope.MoreMenu(more: PopContent.More, actions: PlayerActions) {
    val tuning = more.tuning
    val sleep =
        tuning.sleepMinutesLeft?.let { stringResource(R.string.player_sleep_left, it) } ?: sleepName(tuning.sleep)
    ChaptersItem(more, actions)
    MenuItem(
        stringResource(R.string.player_sleep),
        sleep,
        on = false,
        onClick = { actions.controls.onOpenPanel(PlayerPanel.Sleep) },
        modifier = Modifier.testTag("player:more-sleep"),
        icon = RemixIcon.Timer,
    )
    MenuItem(
        stringResource(R.string.player_audio_delay),
        delayLabel(tuning.audioDelayMs),
        on = false,
        onClick = { actions.controls.onOpenPanel(PlayerPanel.AudioDelay) },
        modifier = Modifier.testTag("player:more-audio-delay"),
        icon = RemixIcon.Clock,
    )
    MenuItem(
        stringResource(R.string.player_subtitle_delay),
        delayLabel(tuning.subtitleDelayMs),
        on = false,
        onClick = { actions.controls.onOpenPanel(PlayerPanel.SubtitleDelay) },
        modifier = Modifier.testTag("player:more-subtitle-delay"),
        icon = RemixIcon.Captions,
    )
    MenuItem(
        stringResource(R.string.player_stats),
        stringResource(R.string.player_info_on).takeIf { more.statsOn },
        on = false,
        // The stats stand where the transport does (the mock's `stats` state has the controls hidden): choosing them
        // puts the controls away, so they show at once.
        onClick = {
            actions.controls.onToggleStats()
            actions.controls.onToggleControls()
        },
        modifier = Modifier.testTag("player:more-stats"),
        icon = RemixIcon.Stats,
    )
    if (more.about) {
        MenuItem(
            stringResource(R.string.player_about),
            null,
            on = false,
            onClick = { actions.controls.onOpenPanel(PlayerPanel.About) },
            modifier = Modifier.testTag("player:more-about"),
            icon = RemixIcon.Info,
        )
    }
}

/**
 * The chapters' row, with where the playhead is among them ("3 of 12"): the popover goes and the chapters rise on the
 * app's sheet. Only for a file with chapters, and only where there is a sheet.
 */
@Composable
private fun ChaptersItem(more: PopContent.More, actions: PlayerActions) {
    val chapters = more.chapters
    if (chapters.list.isEmpty()) return
    val show = rememberShowChapters(chapters) { actions.transport.onChapter(ChapterJump.To(it)) } ?: return
    val count = chapters.list.size
    MenuItem(
        stringResource(R.string.player_chapters),
        chapters.current?.let { stringResource(R.string.player_chapter_of, it + 1, count) } ?: count.toString(),
        on = false,
        onClick = {
            actions.controls.onClosePanel()
            show()
        },
        modifier = Modifier.testTag("player:more-chapters"),
        icon = RemixIcon.Chapters,
    )
}

/** The audio or the subtitle delay: earlier and later either side of the value, 10 ms a tap and 100 ms a long press. */
@Composable
internal fun ColumnScope.DelayStepper(delay: PopContent.Delay, actions: PlayerActions) {
    val nudge: (Int) -> Unit =
        if (delay.audio) actions.tuning::onNudgeAudioDelay else actions.tuning::onNudgeSubtitleDelay
    PopLabel(stringResource(if (delay.audio) R.string.player_audio_delay else R.string.player_subtitle_delay))
    Row(
        Modifier.fillMaxWidth().padding(StepperPad - StepBleed),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Step(RemixIcon.Minus, stringResource(R.string.player_earlier), { nudge(-1) }, { nudge(-BIG_STEP) })
        BasicText(
            delayLabel(delay.delayMs),
            Modifier.weight(1f).testTag("player:delay"),
            style = VelvetTheme.typography.player.menuRowOn.copy(textAlign = TextAlign.Center),
        )
        Step(RemixIcon.Plus, stringResource(R.string.player_later), { nudge(1) }, { nudge(BIG_STEP) })
    }
}

@Composable
private fun Step(icon: RemixIcon, description: String, onClick: () -> Unit, onLongClick: () -> Unit) {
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
 * its link; and the way to another release.
 */
@Composable
internal fun ColumnScope.AboutRelease(about: ReleaseAboutUi, actions: PlayerActions) {
    PopLabel(stringResource(R.string.player_about))
    Column(
        Modifier.padding(start = LabelSide, end = LabelSide, bottom = FactsFoot).testTag("player:about"),
        verticalArrangement = Arrangement.spacedBy(FactRowGap),
    ) {
        if (about.badges.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(BadgeGap)) { about.badges.forEach { QualityBadge(it) } }
        }
        about.fileName?.let { Fact(stringResource(R.string.player_file), it) }
        about.size?.let { Fact(stringResource(R.string.player_size), "${it.value} ${it.unit}") }
        about.service?.let { Fact(stringResource(R.string.player_service), it) }
        about.addon?.let { Fact(stringResource(R.string.player_addon), it) }
    }
    MenuItem(
        stringResource(R.string.player_streams),
        null,
        on = false,
        onClick = actions.leave::onChooseAnother,
        modifier = Modifier.testTag("player:another"),
        icon = RemixIcon.Layers,
    )
}

@Composable
private fun Fact(name: String, value: String) {
    val typography = VelvetTheme.typography.player
    Row(horizontalArrangement = Arrangement.spacedBy(FactGap)) {
        BasicText(name, Modifier.width(FactName), style = typography.statName)
        BasicText(value, style = typography.statValue)
    }
}
