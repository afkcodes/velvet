package codes.afk.velvet.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.R
import kotlinx.collections.immutable.ImmutableList

private const val SKELETON_CARDS = 8
private val HeadingBar = VelvetSpacing.s6 * 5
private val NoticeDot = VelvetSpacing.s2 - VelvetSpacing.s1 / 2

/**
 * Placeholders where a row will be while nothing has arrived: a heading bar (unless the row's own heading is shown,
 * [withHeading] false) and cards of [kind] in the art's ground, starting [edge] from the left. It says "loading" to a
 * screen reader once, and shows nothing that moves (a shimmer would redraw the screen all the time on a Fire TV Stick).
 */
@Composable
internal fun SkeletonRow(
    kind: CardKind,
    cardWidth: Dp,
    edge: Dp,
    modifier: Modifier = Modifier,
    withHeading: Boolean = true,
) {
    val loading = stringResource(R.string.home_loading)
    val ground = VelvetTheme.colors.surface2
    Column(
        modifier.padding(start = edge).semantics { contentDescription = loading },
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s4),
    ) {
        if (withHeading) {
            Spacer(Modifier.size(HeadingBar, VelvetSpacing.s4).drawBehind { drawPill(ground) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.s3)) {
            repeat(SKELETON_CARDS) {
                Spacer(
                    Modifier.width(cardWidth).height(cardWidth / kind.aspectRatio).drawBehind {
                        drawRoundRect(ground, cornerRadius = CornerRadius(VelvetRadius.sm.toPx()))
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawPill(color: Color) =
    drawRoundRect(color, cornerRadius = CornerRadius(size.height / 2f))

/** The catalogs that did not answer, one line each, each with a small dot in the warning's colour. */
@Composable
internal fun Notices(lines: ImmutableList<String>, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s2)) {
        lines.forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(NoticeDot).drawBehind { drawCircle(colors.warning) })
                BasicText(line, style = VelvetTheme.type.sub, color = { colors.fgDim })
            }
        }
    }
}

/** What to say when there is nothing to show, and (below it, supplied by the caller) what to do about it. */
@Composable
internal fun EmptyMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s3)) {
        BasicText(title, style = type.title, color = { colors.fg })
        BasicText(body, style = type.story, color = { colors.fgDim })
        action()
    }
}

/** The hero's eyebrow; a title you are resuming says so ("Continue watching") when it has none of its own. */
@Composable
internal fun HeroUi.eyebrowOrResume(): String? =
    eyebrow ?: if (resumeVideoId != null) stringResource(R.string.home_continue_watching) else null
