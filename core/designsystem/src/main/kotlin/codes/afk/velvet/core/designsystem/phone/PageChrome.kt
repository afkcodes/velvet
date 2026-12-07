package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.roundToInt

// `.pa-bar`: a 40 dp circle 8 dp under the status bar and a gutter in (20 dp). A circle answers in 48 dp, so the bar's
// padding is the mock's less the 4 dp it adds each side: the drawing is where the mock has it.
private val BackCircle = 40.dp
private val BackGlyph = 22.dp
private val BackBleed = (MinimumTouchTarget - BackCircle) / 2
private val BarTop = 8.dp - BackBleed
private val BarBottom = 8.dp - BackBleed
private val BarSide = VelvetSpacing.gutter - BackBleed

/** Where a page's large title stands under a [PageTopBar]: 58 dp under the status bar (`.pa h1`, 84 + 6 - 32). */
public val TitleUnderTopBar: Dp = 58.dp

/**
 * The top row of a page opened over another (`.pa-bar`): Back, Hanji's secondary circle (the ink at 8 %), at the left,
 * and what [end] puts at the right. [backLabel] is what a screen reader calls Back. It stays where it is while the page
 * scrolls under it, on the paper (Hanji's top bar), so the page never shows through the clock or the circle; once the
 * page has [scrolled] (read while drawing) a hairline marks its foot.
 */
@Composable
public fun PageTopBar(
    backLabel: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    scrolled: () -> Boolean = { false },
    end: @Composable () -> Unit = {},
) {
    val colors = VelvetTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(colors.bg)
                if (scrolled()) {
                    val line = Hairline.toPx()
                    drawRect(colors.line, Offset(0f, size.height - line), Size(size.width, line))
                }
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = BarTop, bottom = BarBottom, start = BarSide, end = BarSide),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleButton(
            VelvetGlyph.ChevronLeft,
            backLabel,
            onBack,
            kind = ButtonKind.Secondary,
            diameter = BackCircle,
            glyph = BackGlyph,
        )
        end()
    }
}

/**
 * The paper behind the status bar, over a page with no [PageTopBar] (a tab's root): what scrolls under the clock never
 * shows through it.
 */
@Composable
public fun StatusBarGround(modifier: Modifier = Modifier) {
    val bg = VelvetTheme.colors.bg
    Spacer(modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).drawBehind { drawRect(bg) })
}

// Hanji's empty state (`.hj-empty`): 28 dp from the sides, its middle a little above the page's; a 56 dp medallion of
// the second surface with a hairline and a 24 dp glyph, 16 dp over the title, 6 dp from the title to the sentence (at
// most 290 wide), 18 dp from the sentence to the one way on.
private val MessageSide = 28.dp
private const val MESSAGE_RAISE = .58f
private val Medallion = 56.dp
private val MedallionGlyph = 24.dp
private val MedallionGap = 16.dp
private val SentenceTop = 6.dp
private val SentenceWidth = 290.dp
private val ActionTop = 18.dp
private val Hairline = 1.dp

/**
 * A page that has one thing to say (Hanji's empty state): a medallion of [icon], the [title], one calm sentence
 * ([body]) and the one way on ([action], a pill button), centred a little above the page's middle. It names the cause,
 * says what still works and offers exactly one next step. Put it in a box as big as the page.
 */
@Composable
public fun EmptyState(
    icon: VelvetGlyph,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val centred = remember(type) { type.messageTitle.copy(textAlign = TextAlign.Center) }
    val sentence = remember(type) { type.message.copy(textAlign = TextAlign.Center) }
    Column(
        modifier
            .layout { measurable, constraints ->
                val side = MessageSide.roundToPx()
                val inner = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = constraints.maxWidth - side * 2)
                val message = measurable.measure(inner)
                val height = constraints.maxHeight
                layout(constraints.maxWidth, height) {
                    message.place(side, (height / 2f - message.height * MESSAGE_RAISE).roundToInt())
                }
            }
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Medallion(icon)
        Spacer(Modifier.size(MedallionGap))
        BasicText(title, style = centred, color = { colors.fg })
        BasicText(
            body,
            Modifier.padding(top = SentenceTop).widthIn(max = SentenceWidth),
            style = sentence,
            color = { colors.fgDim },
        )
        if (action != null) {
            Box(Modifier.padding(top = ActionTop)) { action() }
        }
    }
}

/** The empty state's medallion: a circle of the second surface under a hairline, its glyph in the dim ink. */
@Composable
private fun Medallion(icon: VelvetGlyph) {
    val colors = VelvetTheme.colors
    Box(
        Modifier.size(Medallion).drawBehind {
            val stroke = Hairline.toPx()
            drawCircle(colors.surface2)
            drawCircle(colors.line, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        },
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(icon, null, Modifier.size(MedallionGlyph), tint = colors.fgDim)
    }
}

/**
 * A still block of the second surface where something will land (Hanji's skeleton, with no sweep: Velvet's waiting
 * stands still). What arrives fades in over it. Size it with [modifier]; give it the [shape] of what it stands for.
 */
@Composable
public fun Placeholder(modifier: Modifier = Modifier, shape: Shape = VelvetShapes.xs) {
    val fill = VelvetTheme.colors.surface2
    Spacer(
        modifier
            .clearAndSetSemantics {}
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawBehind { drawOutline(outline, fill) }
            }
    )
}
