package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R

// `.banner`: under the top row, 58 dp under the status bar (the mock's 92 under its 34 dp bar), a capsule of frost 36
// tall, 11 dp before a 17 dp glyph at 52 %, 7 dp between its parts, 14 dp after; "Retry" 4 dp after the words.
private val BannerTop = 58.dp
private val BannerHeight = 36.dp
private val BannerStart = 11.dp
private val BannerEnd = 14.dp
private val BannerGap = 7.dp
private val BannerGlyph = 17.dp
private val RetryGap = 4.dp

/**
 * Offline, with Home showing what it remembers (`m-offline2.html`): one quiet capsule of frost under the top row says
 * so, with Retry. It belongs to the hero, so it scrolls away with the top row, and its glass reads the hero's [stage].
 */
@Composable
internal fun OfflineBanner(actions: HomeActions, stage: Backdrop, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Row(
        modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = BannerTop)
            .height(BannerHeight)
            .frostGlass(stage)
            .padding(start = BannerStart, end = BannerEnd)
            .testTag("home:offline-banner"),
        horizontalArrangement = Arrangement.spacedBy(BannerGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Offline, null, Modifier.size(BannerGlyph), tint = VelvetColors.chrome2)
        BasicText(stringResource(R.string.home_offline_banner), style = typography.banner, maxLines = 1)
        Box(
            Modifier.fillMaxHeight().pressable(actions::onRetry).padding(start = RetryGap).testTag("home:retry"),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                stringResource(R.string.home_offline_retry),
                style = typography.inlineAction.copy(color = VelvetColors.fg),
            )
        }
    }
}
