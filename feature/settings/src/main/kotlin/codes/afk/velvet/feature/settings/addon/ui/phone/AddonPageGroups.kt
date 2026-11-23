package codes.afk.velvet.feature.settings.addon.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.phone.GroupCard
import codes.afk.velvet.core.designsystem.phone.GroupLabel
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addon.AddonPage
import codes.afk.velvet.feature.settings.addon.AddonPageActions
import kotlinx.coroutines.delay

/** `.group`: 22 dp above each group, 16 dp in. */
private val GroupTop = 22.dp
private val GroupSide = 16.dp

/** Remove waits this long for its second tap, then asks no more. */
private const val CONFIRM_MILLIS = 4_000L

/** This add-on: on or off, its link (only ever masked), and asking it now. */
@Composable
internal fun ThisAddon(page: AddonPage, actions: AddonPageActions, modifier: Modifier = Modifier) {
    Group(stringResource(R.string.addon_this_addon).uppercase(), modifier) {
        val press = remember { PressSource() }
        GroupRow(
            stringResource(R.string.addon_use, page.name),
            Modifier.testTag("addon:use"),
            icon = RemixIcon.Addons,
            onClick = { actions.onEnabled(!page.isEnabled) },
            press = press,
        ) {
            GroupSwitch(page.isEnabled, press = press)
        }
        GroupRow(
            stringResource(R.string.addon_link),
            Modifier.testTag("addon:link"),
            icon = RemixIcon.Link,
            detail = page.maskedLink,
            detailStyle = VelvetTheme.typography.maskedLink,
            ruled = true,
        )
        GroupRow(
            stringResource(if (page.isChecking) R.string.addon_checking else R.string.addon_check),
            Modifier.testTag("addon:check"),
            icon = RemixIcon.Refresh,
            ruled = true,
            onClick = actions::onCheck,
        )
    }
}

/** How it answered over the last seven days: how often, and how fast as a rule. */
@Composable
internal fun LastSevenDays(page: AddonPage, modifier: Modifier = Modifier) {
    val none = stringResource(R.string.addon_none_yet)
    Group(stringResource(R.string.addon_last_days).uppercase(), modifier) {
        GroupRow(
            stringResource(R.string.addon_answered),
            Modifier.testTag("addon:answered"),
            icon = RemixIcon.Bolt,
        ) {
            GroupValue(
                page.answeredPercent?.let { stringResource(R.string.addon_percent, it) } ?: none,
                chevron = false,
            )
        }
        GroupRow(
            stringResource(R.string.addon_usual_time),
            Modifier.testTag("addon:usual"),
            icon = RemixIcon.Clock,
            ruled = true,
        ) {
            GroupValue(page.usualAnswer?.let(::secondsLabel) ?: none, chevron = false)
        }
    }
}

/**
 * Remove, which takes a second tap: the first asks for it, in the row's own words, for four seconds. Velvet forgets the
 * link (an encrypted secret the viewer would have to find and paste again), so one stray tap must not do it.
 */
@Composable
internal fun RemoveAddon(page: AddonPage, actions: AddonPageActions, modifier: Modifier = Modifier) {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (asking) {
        LaunchedEffect(Unit) {
            delay(CONFIRM_MILLIS)
            asking = false
        }
    }
    Group(null, modifier) {
        GroupRow(
            stringResource(if (asking) R.string.addon_remove_again else R.string.addon_remove, page.name),
            Modifier.testTag("addon:remove"),
            icon = RemixIcon.Delete,
            detail = stringResource(R.string.addon_remove_detail),
            onClick = {
                if (asking) actions.onRemove()
                asking = !asking
            },
        ) {
            GroupValue(null)
        }
    }
}

@Composable
private fun Group(title: String?, modifier: Modifier = Modifier, rows: @Composable () -> Unit) {
    Column(modifier.padding(start = GroupSide, end = GroupSide, top = GroupTop)) {
        if (title != null) GroupLabel(title)
        GroupCard { rows() }
    }
}
