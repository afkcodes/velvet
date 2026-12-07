package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R

/** Under the top row: 4 dp under the status bar, its 44, and 10 more. */
private val BannerTop = 58.dp

/**
 * Offline, with Home showing what it remembers: one small pill under the top row says so, with Retry after it, which
 * it answers. It is on the hero's picture, so it carries its own dark as every control there does, and scrolls away
 * with the top row.
 */
@Composable
internal fun OfflineBanner(actions: HomeActions, modifier: Modifier = Modifier) {
    Box(
        modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = BannerTop)
            .testTag("home:offline-banner")
    ) {
    PillButton(
        text = stringResource(R.string.home_offline_banner),
        onClick = actions::onRetry,
        modifier = Modifier.testTag("home:retry"),
        kind = ButtonKind.Over,
        size = ButtonSize.Small,
        icon = VelvetGlyph.Offline,
        value = stringResource(R.string.home_offline_retry),
    )
    }
}
