package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetBack
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.sources.SourcesBody
import codes.afk.velvet.core.ui.sources.SourcesPlace
import codes.afk.velvet.core.ui.sources.SourcesUi
import codes.afk.velvet.core.ui.sources.sourcesLine
import codes.afk.velvet.feature.player.SourcesActions

/** The filters stand right under the head, whose own foot is the room between them. */
private val FiltersTop = 0.dp

/** The head of Sources: its name, over what they are sources of and how many were found. */
@Composable
internal fun SourcesHead(sources: SourcesUi, back: SheetBack?) {
    SheetTitle(stringResource(UiR.string.sources_title), line = sourcesLine(sources), back = back)
}

/**
 * The releases of what plays, as the title page lists them, the one playing in its card at the top. Choosing one goes
 * on in it at the same second. From the moment a finger is on them they stay where they are.
 */
@Composable
internal fun SourcesList(sources: SourcesUi, actions: SourcesActions) {
    SourcesBody(
        sources.content,
        SourcesPlace(FiltersTop, sheetFoot(), fades = true),
        actions::onSourceFilter,
        actions::onAskSourcesAgain,
        actions::onChooseSource,
        Modifier.onFingerDown(actions::onSourcesTouched),
    )
}

/** Tells of a finger coming down here, before what is under it hears of it. */
private fun Modifier.onFingerDown(onDown: () -> Unit): Modifier =
    pointerInput(onDown) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onDown()
        }
    }
