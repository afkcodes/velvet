package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.cast.CastKeyUi
import kotlinx.collections.immutable.persistentListOf

// All the rows in one frame took 59 ms on the POCO (traced 2026-12-03), so the page stuttered as it opened. A few a
// frame fit in a frame at 120 Hz, and the parts they are in are still fading in.
private const val FIRST_ROWS = 3
private const val ROWS_A_FRAME = 2

/**
 * How many of the page's [total] rows are built by now: the first few with the page, then a few more each frame. All of
 * them [atOnce] for a page that comes back scrolled, which needs its full height to stand where it was.
 */
@Composable
internal fun rememberRowsBuilt(total: Int, atOnce: () -> Boolean): Int {
    // Asked once: whether the page is scrolled later changes nothing.
    var built by remember {
        mutableIntStateOf(if (Snapshot.withoutReadObservation(atOnce)) Int.MAX_VALUE else FIRST_ROWS)
    }
    LaunchedEffect(total) {
        while (built < total) {
            withFrameNanos {}
            built += ROWS_A_FRAME
        }
    }
    return built
}

/**
 * This state without what changes as the add-ons are asked again, which the page does as it opens. Every group but the
 * add-ons' is made from it, so only that group is made again then.
 */
internal fun SettingsUiState.withoutAddons(): SettingsUiState =
    copy(addons = persistentListOf(), isRefreshing = false, castKey = CastKeyUi(), problem = null)
