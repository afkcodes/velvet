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
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupPlace
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addon.AddonPage
import codes.afk.velvet.feature.settings.addon.AddonPageActions
import kotlinx.coroutines.delay

/** Remove waits this long for its second tap, then asks no more. */
private const val CONFIRM_MILLIS = 4_000L

/** This add-on: on or off, its link (only ever masked, in DM Mono), and asking it now. */
@Composable
internal fun ThisAddon(page: AddonPage, actions: AddonPageActions, modifier: Modifier = Modifier) {
    Group(stringResource(R.string.addon_this_addon), modifier) {
        val press = remember { PressSource() }
        GroupRow(
            stringResource(R.string.addon_use, page.name),
            GroupPlace.First,
            Modifier.testTag("addon:use"),
            onClick = { actions.onEnabled(!page.isEnabled) },
            press = press,
        ) {
            GroupSwitch(page.isEnabled, press = press)
        }
        GroupRow(
            stringResource(R.string.addon_link),
            GroupPlace.Middle,
            Modifier.testTag("addon:link"),
            detail = page.maskedLink,
            detailStyle = VelvetTheme.type.fileName,
        )
        GroupRow(
            stringResource(if (page.isChecking) R.string.addon_checking else R.string.addon_check),
            GroupPlace.Last,
            Modifier.testTag("addon:check"),
            onClick = actions::onCheck,
        )
    }
}

/** How it answered over the last seven days: how often, and how fast as a rule. */
@Composable
internal fun LastSevenDays(page: AddonPage, modifier: Modifier = Modifier) {
    val none = stringResource(R.string.addon_none_yet)
    Group(stringResource(R.string.addon_last_days), modifier) {
        GroupRow(stringResource(R.string.addon_answered), GroupPlace.First, Modifier.testTag("addon:answered")) {
            GroupValue(
                page.answeredPercent?.let { stringResource(R.string.addon_percent, it) } ?: none,
                chevron = false,
            )
        }
        GroupRow(stringResource(R.string.addon_usual_time), GroupPlace.Last, Modifier.testTag("addon:usual")) {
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
            GroupPlace.Alone,
            Modifier.testTag("addon:remove"),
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

/** A group of the page: its label ([title], as the resources have it) over its card of rows, a gutter in. */
@Composable
private fun Group(title: String?, modifier: Modifier = Modifier, rows: @Composable () -> Unit) {
    val label = remember(title) { title?.uppercase() }
    Column(modifier.padding(horizontal = VelvetSpacing.gutter)) {
        GroupHead(label)
        rows()
    }
}
