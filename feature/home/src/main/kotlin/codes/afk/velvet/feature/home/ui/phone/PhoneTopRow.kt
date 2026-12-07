package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetMark
import codes.afk.velvet.core.designsystem.phone.GlassCapsuleButton
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R

// The top row (`.top`) is 46 dp tall, 4 dp under the status bar (the mock's 38 under its 34 dp bar), 16 dp in. It is
// laid out 1 dp taller each way, so Settings has its 48 dp target, about the same middle.
private val TopRowGap = 3.dp
private val TopRowHeight = 48.dp
private val TopRowSide = 16.dp

/** Settings is laid out 48 dp for the thumb, its 44 dp capsule centred: 2 dp less margin puts the capsule at 16. */
private val TopRowEnd = 14.dp

/** While Home waits, the mark stands at half strength where the loaded Home puts it, so nothing moves as it arrives. */
private const val MARK_WAITING = .5f

/**
 * The Velvet mark at the left and Settings, a small capsule of frost, at the right: Home's way into Settings, the same
 * in every state (the hero, the waiting blocks, the messages). [stage] is what the capsule's glass reads; [waiting]
 * dims the mark while Home loads.
 */
@Composable
internal fun PhoneTopRow(
    actions: HomeActions,
    stage: Backdrop?,
    modifier: Modifier = Modifier,
    waiting: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = TopRowGap, start = TopRowSide, end = TopRowEnd)
            .height(TopRowHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (waiting) {
            VelvetMark(null, tint = VelvetColors.fg.copy(alpha = MARK_WAITING))
        } else {
            VelvetMark(stringResource(R.string.home_brand), Modifier.testTag("home:mark"))
        }
        GlassCapsuleButton(
            VelvetGlyph.Settings,
            stringResource(R.string.home_settings),
            actions::onOpenSettings,
            stage,
            // The waiting blocks lie under the page as it fades in: only the page's own Settings has the page's tag.
            Modifier.testTag(if (waiting) "home:settings-waiting" else "home:settings"),
        )
    }
}
