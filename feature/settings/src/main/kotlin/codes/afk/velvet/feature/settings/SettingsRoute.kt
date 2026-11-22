package codes.afk.velvet.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** Settings on the phone. */
@Composable
public fun SettingsPhoneRoute(navigation: SettingsNavigation, modifier: Modifier = Modifier) {
    SettingsScreenHost(navigation, modifier)
}

/** Settings on TV. */
@Composable
public fun SettingsTvRoute(navigation: SettingsNavigation, modifier: Modifier = Modifier) {
    SettingsScreenHost(navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of this.
/**
 * Plain rows that change each choice when pressed, so settings can be used and checked on a device before the Marquee
 * screens (MQ4 phase 2) replace them.
 */
@Composable
internal fun SettingsScreenHost(
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val playback = state.playback
    Column(
        modifier.fillMaxSize().background(VelvetColors.ground).verticalScroll(rememberScrollState()).padding(24.dp)
    ) {
        BasicText(stringResource(R.string.settings_title), color = { VelvetColors.fg })
        state.addons.forEach { addon ->
            PlainRow("${addon.name} - ${addon.status.name}", "settings:addon") { viewModel.onRemoveAddon(addon.key) }
        }
        PlainRow("Add an add-on", "settings:add", navigation.onAddAddon)
        PlainRow("Quality: ${playback.quality}", "settings:quality") {
            viewModel.onPlayback { it.copy(quality = it.quality.next()) }
        }
        PlainRow("Audio: ${playback.audioLanguage ?: "device"}", "settings:audio") {
            viewModel.onPlayback { it.copy(audioLanguage = it.audioLanguage.nextLanguage()) }
        }
        PlainRow("Subtitles: ${playback.subtitles} in ${playback.subtitleLanguage ?: "device"}", "settings:subtitles") {
            viewModel.onPlayback { it.copy(subtitles = it.subtitles.next()) }
        }
        PlainRow("Match frame rate: ${playback.matchFrameRate}", "settings:framerate") {
            viewModel.onPlayback { it.copy(matchFrameRate = !it.matchFrameRate) }
        }
        PlainRow("Resume: ${playback.resume}", "settings:resume") {
            viewModel.onPlayback { it.copy(resume = !it.resume) }
        }
        PlainRow("Focus: ${state.focusStyle}", "settings:focus") { viewModel.onFocusStyle(state.focusStyle.next()) }
        PlainRow("Version ${state.version}", "settings:version") {}
    }
}

@Composable
private fun PlainRow(text: String, tag: String, onClick: () -> Unit) {
    BasicText(
        text,
        Modifier.padding(vertical = 10.dp).testTag(tag).clickable(onClick = onClick),
        color = { VelvetColors.fg },
    )
}

private inline fun <reified E : Enum<E>> E.next(): E = enumValues<E>().let { it[(ordinal + 1) % it.size] }

/** The language after [this] in the picker's order; after the last one, the device's language (null). */
private fun String?.nextLanguage(): String? =
    if (this == null) LanguageTags.first() else LanguageTags.getOrNull(LanguageTags.indexOf(this) + 1)
