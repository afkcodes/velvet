package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.Poses
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ReleaseAboutUi
import codes.afk.velvet.feature.player.TuningUi
import java.util.Locale
import kotlin.math.roundToInt

// `.pop`: its foot 72 above the screen's, radius 20, padding 6; its label 8 / 12 / 6; at least 200 wide.
private val PopFoot = 72.dp
private val PopRadius = 20.dp
internal val PopPad = 6.dp
private val PopMinWidth = 200.dp
private val LabelTop = 8.dp
internal val LabelSide = 12.dp
private val LabelFoot = 6.dp

// `.mi`: 42 tall, 12 in, radius 14, 10 between its parts; its glyph 19, the tick 19. Kept at the mock's 42, not 48: a
// popover with a label and five rows at 48 rises over the top bar's circles in landscape.
internal val ItemHeight = 42.dp
private val ItemShape = RoundedCornerShape(14.dp)
private val ItemGap = 10.dp
internal val ItemGlyph = 19.dp
internal val FitWidth = 270.dp

/**
 * A label and five rows at 42 stand under the top row's circles in landscape, and a sixth would not: the most a popover
 * holds. A longer list scrolls in the five rows' room.
 */
internal const val MOST_ROWS = 5
internal val MostRowsHeight = ItemHeight * MOST_ROWS

/** What a popover shows, kept whole so it goes as it was; [key] is the button it rises over. */
@Immutable
internal sealed interface PopContent {
    val key: OptionKey
    val width: Dp?

    data class Speed(val speed: Float) : PopContent {
        override val key = OptionKey.Speed
        override val width: Dp? = null
    }

    data class Fit(val fit: PictureFit) : PopContent {
        override val key = OptionKey.Fit
        override val width: Dp? = FitWidth
    }

    data class More(
        val tuning: TuningUi,
        val statsOn: Boolean,
        val about: Boolean,
        val chapters: ChaptersUi = ChaptersUi(),
    ) : PopContent {
        override val key = OptionKey.More
        override val width: Dp? = MoreWidth
    }

    data class Sleep(val tuning: TuningUi) : PopContent {
        override val key = OptionKey.More
        override val width: Dp? = FitWidth
    }

    /** As wide as About: a chapter's name and its start time, "Previously on Severance" and all. */
    data class Chapters(val chapters: ChaptersUi) : PopContent {
        override val key = OptionKey.More
        override val width: Dp? = AboutWidth
    }

    data class Delay(val audio: Boolean, val delayMs: Int) : PopContent {
        override val key = if (audio) OptionKey.Audio else OptionKey.Subtitles
        override val width: Dp? = MoreWidth
    }

    data class About(val about: ReleaseAboutUi) : PopContent {
        override val key = OptionKey.More
        override val width: Dp? = AboutWidth
    }
}

internal fun popContentOf(state: PlayerUiState): PopContent? =
    when (state.panel) {
        PlayerPanel.Speed -> PopContent.Speed(state.tuning.speed)
        PlayerPanel.Fit -> PopContent.Fit(state.tuning.fit)
        PlayerPanel.Menu -> PopContent.More(state.tuning, state.stats != null, state.about != null, state.chapters)
        PlayerPanel.Sleep -> PopContent.Sleep(state.tuning)
        PlayerPanel.Chapters -> state.chapters.takeIf { it.list.isNotEmpty() }?.let(PopContent::Chapters)
        PlayerPanel.AudioDelay -> PopContent.Delay(audio = true, state.tuning.audioDelayMs)
        PlayerPanel.SubtitleDelay -> PopContent.Delay(audio = false, state.tuning.subtitleDelayMs)
        PlayerPanel.About -> state.about?.let(PopContent::About)
        else -> null
    }

/**
 * The popovers (`.pop`): a small card of glass over the button that opened it, kept 44 from the screen's edges, rising
 * 16 dp as it comes on Uta's `Snap` (the rise of a page's parts). A tap beside it closes it. Its glass reads [stage].
 */
@Composable
internal fun BoxScope.Popovers(state: PlayerUiState, actions: PlayerActions, stage: Backdrop?, anchors: OptionAnchors) {
    Appearing(popContentOf(state), Feels.Snap) { pop, shown ->
        Box(
            Modifier.matchParentSize()
                .pointerInput(actions) { detectTapGestures { actions.controls.onClosePanel() } }
                .testTag("player:popover-scrim")
        )
        Column(
            Modifier.align(Alignment.BottomStart)
                .padding(bottom = PopFoot)
                .over(anchors, pop.key)
                .then(pop.width?.let { Modifier.width(it) } ?: Modifier.defaultMinSize(minWidth = PopMinWidth))
                .graphicsLayer {
                    alpha = shown()
                    translationY = (1f - shown()) * Poses.PartRise.toPx()
                }
                .frostGlass(stage, radius = PopRadius, tracks = { shown() })
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(PopPad)
                .testTag("player:popover")
        ) {
            PopBody(pop, actions)
        }
    }
}

@Composable
private fun ColumnScope.PopBody(pop: PopContent, actions: PlayerActions) {
    when (pop) {
        is PopContent.Speed -> SpeedChoices(pop.speed, actions)
        is PopContent.Fit -> FitChoices(pop.fit, actions)
        is PopContent.More -> MoreMenu(pop, actions)
        is PopContent.Sleep -> SleepChoices(pop.tuning, actions)
        is PopContent.Chapters -> ChapterChoices(pop.chapters, actions)
        is PopContent.Delay -> DelayStepper(pop, actions)
        is PopContent.About -> AboutRelease(pop.about, actions)
    }
}

/**
 * Placed with its middle over the button's, held 44 from both edges of the screen. It takes the whole width it is
 * given, so what it places stays inside its bounds and answers touches there.
 */
private fun Modifier.over(anchors: OptionAnchors, key: OptionKey): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    layout(constraints.maxWidth, placeable.height) {
        val edge = EdgeStart.roundToPx()
        val most = (constraints.maxWidth - edge - placeable.width).coerceAtLeast(edge)
        val centre = anchors.centerOf(key) ?: (constraints.maxWidth / 2f)
        placeable.place((centre - placeable.width / 2f).roundToInt().coerceIn(edge, most), 0)
    }
}

/** A popover's label (`.pop h4`): 10.5 semibold, uppercase, tertiary. */
@Composable
internal fun PopLabel(text: String) {
    BasicText(
        text.uppercase(Locale.ROOT),
        Modifier.padding(start = LabelSide, end = LabelSide, top = LabelTop, bottom = LabelFoot),
        style = VelvetTheme.typography.player.label,
    )
}

/**
 * A row of a popover (`.mi`): an optional [icon] (the chrome's quieter ink), its [name], and on its right what it is
 * set to ([value]); the one [on] is lit and ticked, the tick at its end and the value between. In a list whose values
 * line up ([tickColumn]: the chapters' start times) every row keeps the tick's room at its end, its value just before
 * it, and a long name gives way to them, ending in an ellipsis.
 */
@Composable
internal fun MenuItem(
    name: String,
    value: String?,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: RemixIcon? = null,
    tickColumn: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .rowPress(onClick, contentDescription = name, contentInset = LabelSide)
            .height(ItemHeight)
            .then(if (on) Modifier.background(VelvetColors.chromeOn, ItemShape) else Modifier)
            .padding(horizontal = LabelSide)
            .semantics { selected = on },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let {
            VelvetIcon(it, null, Modifier.size(ItemGlyph), active = on, tint = VelvetColors.chrome2)
            Spacer(Modifier.width(ItemGap))
        }
        if (tickColumn) ColumnEnd(name, value, on) else PushedEnd(name, value, on)
    }
}

/** The mock's row: the name, then the value and the tick each pushed along the row (`margin-left: auto`). */
@Composable
private fun RowScope.PushedEnd(name: String, value: String?, on: Boolean) {
    val typography = VelvetTheme.typography.player
    BasicText(name, style = if (on) typography.menuRowOn else typography.menuRow, maxLines = 1)
    value?.let {
        Pushed()
        BasicText(it, style = typography.menuValue, maxLines = 1)
    }
    if (on) {
        Pushed()
        Tick()
    }
}

/** A row of a list whose values line up: the name takes what the value and the tick's room leave it. */
@Composable
private fun RowScope.ColumnEnd(name: String, value: String?, on: Boolean) {
    val typography = VelvetTheme.typography.player
    BasicText(
        name,
        Modifier.weight(1f),
        style = if (on) typography.menuRowOn else typography.menuRow,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    value?.let {
        Spacer(Modifier.width(ItemGap))
        BasicText(it, style = typography.menuValue, maxLines = 1)
    }
    Spacer(Modifier.width(ItemGap))
    if (on) Tick() else Spacer(Modifier.width(ItemGlyph))
}

@Composable
private fun Tick() {
    VelvetIcon(RemixIcon.Check, null, Modifier.size(ItemGlyph), active = true, tint = VelvetColors.fg)
}

/** `gap: 10px` and `margin-left: auto`: the gap, then a share of what is left of the row. */
@Composable
private fun RowScope.Pushed() {
    Spacer(Modifier.width(ItemGap))
    Spacer(Modifier.weight(1f))
}
