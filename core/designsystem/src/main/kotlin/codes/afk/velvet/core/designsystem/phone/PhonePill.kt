package codes.afk.velvet.core.designsystem.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val PillHeight = 34.dp
private val PillPadding = 15.dp
private val PillGap = 6.dp
private const val COUNT_ALPHA = 0.6f

/** Uta's pill: its fill comes in over 220 ms and its ink turns over 250 ms. */
private const val FILL_MS = 220
private const val INK_MS = 250

/** The pill a row's fill stands on, shared by the pills of one row so the fill can slide from one to the next. */
@Stable
public class PillFill {
    internal var standsOn: LayoutCoordinates? = null
}

/** A [PillFill] for one row of pills. */
@Composable public fun rememberPillFill(): PillFill = remember { PillFill() }

/**
 * A filter pill on the phone (Watchlist, Season 2): white 10 %, or white with page-coloured text when [selected]. An
 * optional [count] follows the label at 60 %. It moves as Uta's pills do: the chosen pill's fill slides over from the
 * pill it left on `Feels.Snap` (with a [fill] shared by the row), fading in over 220 ms while its ink turns over 250
 * ms, all read in the draw phase. It goes down to 90 % when pressed.
 */
@Composable
public fun PhonePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: String? = null,
    fill: PillFill? = null,
) {
    val slide = remember { PillSlide() }
    val fillAlpha = rememberEased(if (selected) 1f else 0f, FILL_MS, Css.Ease)
    val ink = rememberEased(if (selected) 1f else 0f, INK_MS, Css.Ease)
    LaunchedEffect(selected) { if (selected) slide.arrive(fill) }
    Row(
        modifier
            .pressable(onClick, role = Role.Tab)
            .semantics { this.selected = selected }
            .onPlaced { slide.own = it }
            .drawBehind {
                val radius = CornerRadius(size.height / 2f)
                // The quiet ground goes at once, and the fill comes over where it was.
                if (!selected) drawRoundRect(VelvetColors.pill, cornerRadius = radius)
                val alpha = fillAlpha.value
                if (alpha > 0f) {
                    val t = slide.value
                    drawRoundRect(
                        VelvetColors.action,
                        topLeft = Offset(slide.fromX * (1f - t), 0f),
                        size = Size(size.width * (slide.fromWidth + (1f - slide.fromWidth) * t), size.height),
                        cornerRadius = radius,
                        alpha = alpha,
                    )
                }
            }
            .height(PillHeight)
            .padding(horizontal = PillPadding),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text, style = VelvetTheme.typography.pill, color = { pillInk(ink.value) })
        if (count != null) {
            BasicText(count, style = VelvetTheme.typography.pill, color = { pillInk(ink.value).copy(COUNT_ALPHA) })
        }
    }
}

private fun pillInk(t: Float): Color = lerp(VelvetColors.fg2, VelvetColors.onAction, t)

/** Where a chosen pill's fill sets out from, relative to the pill. */
@Stable
internal class PillSlide {
    private val progress = Animatable(1f)
    var own: LayoutCoordinates? = null
    var fromX = 0f
        private set

    var fromWidth = 1f
        private set

    val value: Float
        get() = progress.value

    /** This pill was chosen: the fill slides over from where it stood, if it stood anywhere. */
    suspend fun arrive(fill: PillFill?) {
        val mine = own ?: return
        val old = fill?.standsOn
        fill?.standsOn = mine
        // The first pill chosen in a row has nothing to slide from, nor has one whose old pill has gone.
        if (old == null || !slides(old, mine)) return
        fromX = mine.localPositionOf(old, Offset.Zero).x
        fromWidth = old.size.width.toFloat() / mine.size.width.coerceAtLeast(1)
        progress.snapTo(0f)
        progress.animateTo(1f, Feels.Snap.progress())
    }
}

/** A fill can slide from [old] to [mine]: another pill, both still on screen. */
private fun slides(old: LayoutCoordinates, mine: LayoutCoordinates): Boolean =
    old !== mine && old.isAttached && mine.isAttached
