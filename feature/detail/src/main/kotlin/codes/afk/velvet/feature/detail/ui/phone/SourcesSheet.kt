package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourcesBody
import codes.afk.velvet.core.ui.sources.SourcesPlace
import codes.afk.velvet.core.ui.sources.SourcesUi
import codes.afk.velvet.core.ui.sources.sourcesLine
import codes.afk.velvet.feature.detail.DetailActions

/** What the sheet is about, so the page and its tests can tell whether it is up. */
internal const val SOURCES_SHEET = "sources"

/** The filters stand right under the sheet's title, whose own foot is the room between them (`.sh-seg`). */
private val FiltersTop = 0.dp

/**
 * How the page raises its sources: a function that shows the sheet (the phone mock's Sources sheet: "Sources", what
 * they are for and how many, the resolutions, the releases) over everything, listing what [sources] holds as it changes
 * (the add-ons keep answering while it is up, and the sheet grows with its list). A row starts its release and lowers
 * the sheet; the scrim, Back or a pull down lower it too.
 */
@Composable
internal fun rememberShowSources(sources: SourcesUi, actions: DetailActions): () -> Unit {
    val sheet = LocalSheet.current
    val current = rememberUpdatedState(sources)
    return remember(sheet, actions) {
        {
            // A list opens on All: what was chosen the last time it was up is not carried into this one.
            actions.onSourceFilter(SourceFilter.All)
            sheet?.show(
                SheetContent(
                    head = { SheetTitle(stringResource(UiR.string.sources_title), line = sourcesLine(current.value)) },
                    body = {
                        SourcesBody(
                            current.value.content,
                            SourcesPlace(FiltersTop, sheetFoot()),
                            actions::onSourceFilter,
                            actions::onRetry,
                            onChoose = { key ->
                                // The release is taken before the sheet goes: closing it hands the list back to Play.
                                actions.onChooseSource(key)
                                sheet.dismiss()
                            },
                        )
                    },
                    tag = SOURCES_SHEET,
                    onDismissed = { actions.onSourcesOf(null) },
                )
            )
        }
    }
}
