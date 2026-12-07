package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R

// `.ph-bar`: 44 tall, 4 dp under the status bar (the mock's 36 under its 32 dp bar), 20 dp in at the left and 16 at the
// right; Settings a circle of 40 with a 22 dp glyph, in a 48 dp target for the thumb (4 dp round the circle, so the row
// ends 12 dp in for the circle to stand 16 in).
private val BarGap = 4.dp
private val BarHeight = 44.dp
private val SettingsSize = 40.dp
private val BarEnd = 16.dp - (MinimumTouchTarget - SettingsSize) / 2
private val SettingsGlyph = 22.dp

/** While Home waits, the wordmark stands at half strength where the loaded Home puts it, so nothing moves. */
private const val WORDMARK_WAITING = .5f

/**
 * The Velvet wordmark at the left and Settings at the right (`.ph-bar`): Home's way into Settings, the same in every
 * state (the hero, the waiting blocks, the messages). Over the hero ([onPicture]) Settings carries its own dark and the
 * wordmark is the scrim's ink; on the page they are the paper's. [waiting] dims the wordmark while Home loads.
 */
@Composable
internal fun PhoneTopRow(
    actions: HomeActions,
    modifier: Modifier = Modifier,
    onPicture: Boolean = true,
    waiting: Boolean = false,
) {
    val colors = VelvetTheme.colors
    val ink = if (onPicture) colors.onScrim else colors.fg
    val brand = stringResource(R.string.home_brand)
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = BarGap, start = VelvetSpacing.gutter, end = BarEnd)
            .height(BarHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shown = if (waiting) ink.copy(alpha = WORDMARK_WAITING) else ink
        BasicText(
            brand,
            if (waiting) Modifier else Modifier.semantics { contentDescription = brand }.testTag("home:mark"),
            style = VelvetTheme.type.brand,
            color = { shown },
        )
        Box(
            // The waiting blocks lie under the page as it fades in: only the page's own Settings has the page's tag.
            Modifier.requiredSize(MinimumTouchTarget)
                .testTag(if (waiting) "home:settings-waiting" else "home:settings"),
            contentAlignment = Alignment.Center,
        ) {
            CircleButton(
                VelvetGlyph.Settings,
                stringResource(R.string.home_settings),
                actions::onOpenSettings,
                kind = if (onPicture) ButtonKind.Over else ButtonKind.Secondary,
                diameter = SettingsSize,
                glyph = SettingsGlyph,
            )
        }
    }
}
