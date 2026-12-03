package codes.afk.velvet.feature.player.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import codes.afk.velvet.core.designsystem.tv.TvSidePanel
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.SourcesUi
import codes.afk.velvet.core.ui.sources.TvSourcesActions
import codes.afk.velvet.core.ui.sources.TvSourcesPanel
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ui.lastOf

/**
 * The sources in the TV's side panel, over the dimmed film, with the rows of the title page's. Focus is on the release
 * playing; Back closes it. From the first key pressed in it the list stays as it is.
 */
@Composable
internal fun TvSources(state: PlayerUiState, actions: PlayerActions) {
    val open = state.panel == PlayerPanel.Sources
    val entry = remember { FocusRequester() }
    val told =
        remember(actions) {
            val transport = actions.transport
            TvSourcesActions(transport::onSourceFilter, transport::onAskSourcesAgain, transport::onChooseSource)
        }
    val sources = lastOf(state.sources) ?: SourcesUi(state.title, SourcesContent.Searching)
    TvSidePanel(
        open = open,
        onClose = actions.controls::onClosePanel,
        backdrop = null,
        modifier =
            Modifier.onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) actions.transport.onSourcesTouched()
                false
            },
        entry = entry,
    ) {
        TvSourcesPanel(sources, open, entry, told)
    }
}
