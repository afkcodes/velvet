package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.feature.home.CinemetaAdd
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.EmptyMessage
import codes.afk.velvet.feature.home.ui.Notices
import kotlinx.collections.immutable.persistentListOf

// The messages Home has under its top bar when there are no rows to show; focus starts on the way out.

@Composable
internal fun NoAddons(actions: HomeActions) {
    val add = remember { FocusRequester() }
    LaunchedEffect(Unit) { add.requestFocus() }
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_no_addons_title),
            body = stringResource(R.string.home_no_addons_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth),
        ) {
            TvPillButton(
                text = stringResource(R.string.home_add_addon),
                onClick = actions::onAddAddon,
                modifier = Modifier.focusRequester(add).testTag("home:add"),
                kind = ButtonKind.Primary,
            )
        }
    }
}

/** The add-ons give streams but no catalogs: says so, and offers the usual one. Settings stays in the top bar. */
@Composable
internal fun NoCatalogs(content: HomeContent.NoCatalogs, actions: HomeActions) {
    val add = remember { FocusRequester() }
    LaunchedEffect(Unit) { add.requestFocus() }
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_no_catalogs_title),
            body = stringResource(R.string.home_no_catalogs_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth).testTag("home:no-catalogs"),
        ) {
            TvPillButton(
                text =
                    stringResource(
                        if (content.add == CinemetaAdd.Adding) R.string.home_adding_cinemeta
                        else R.string.home_add_cinemeta
                    ),
                onClick = actions::onAddCinemeta,
                modifier = Modifier.focusRequester(add).testTag("home:add-cinemeta"),
                kind = ButtonKind.Primary,
            )
            if (content.add == CinemetaAdd.Failed) {
                Notices(persistentListOf(stringResource(R.string.home_add_cinemeta_failed)))
            }
        }
    }
}

@Composable
internal fun Offline(actions: HomeActions) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { retry.requestFocus() }
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_offline_title),
            body = stringResource(R.string.home_offline_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth),
        ) {
            TvPillButton(
                text = stringResource(R.string.home_retry),
                onClick = actions::onRetry,
                modifier = Modifier.focusRequester(retry).testTag("home:retry"),
                kind = ButtonKind.Primary,
            )
        }
    }
}

@Composable
internal fun EmptyHome(content: HomeContent.Empty) {
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_empty_title),
            body = stringResource(R.string.home_empty_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth),
        ) {
            Notices(content.notices)
        }
    }
}
