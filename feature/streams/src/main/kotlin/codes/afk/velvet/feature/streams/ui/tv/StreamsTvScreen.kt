package codes.afk.velvet.feature.streams.ui.tv

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.core.designsystem.tv.TvPillButton
import codes.afk.velvet.feature.streams.R
import codes.afk.velvet.feature.streams.StreamRowUi
import codes.afk.velvet.feature.streams.StreamSection
import codes.afk.velvet.feature.streams.StreamsActions
import codes.afk.velvet.feature.streams.StreamsContent
import codes.afk.velvet.feature.streams.StreamsUiState
import codes.afk.velvet.feature.streams.ui.Notices
import codes.afk.velvet.feature.streams.ui.ReleaseText
import codes.afk.velvet.feature.streams.ui.SizeLabel
import codes.afk.velvet.feature.streams.ui.SkeletonRows
import codes.afk.velvet.feature.streams.ui.StateMessage
import kotlinx.collections.immutable.ImmutableList

private val SidePanelWidth = 260.dp
private val SkeletonHeight = 56.dp
private const val SKELETONS = 6

/**
 * The stream list on TV: the title on the left, the releases of every add-on that has answered on the right, in one
 * list the D-pad walks. Focus starts on the first release (or on Try again when there is none), a focused release is
 * lit from the left in the title's tint, and Back leaves the list.
 */
@Composable
internal fun StreamsTvScreen(state: StreamsUiState, actions: StreamsActions, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxSize()
            .background(VelvetColors.ground)
            .padding(horizontal = VelvetSpacing.tvEdge, vertical = 24.dp)
            .testTag("screen:streams"),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xxl),
    ) {
        TitlePanel(state, Modifier.width(SidePanelWidth))
        Box(Modifier.weight(1f).fillMaxHeight()) { Body(state.content, actions) }
    }
}

@Composable
private fun TitlePanel(state: StreamsUiState, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier.padding(top = VelvetSpacing.xxl), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        BasicText(stringResource(R.string.streams_eyebrow).uppercase(), style = typography.label)
        BasicText(state.title, style = typography.displaySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
        state.episode?.let { BasicText(it, style = typography.titleMedium.copy(color = VelvetColors.fg2)) }
        Row(
            Modifier.padding(top = VelvetSpacing.xl),
            horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyHint(stringResource(R.string.streams_key_ok), stringResource(R.string.streams_key_play))
            KeyHint(stringResource(R.string.streams_key_back), null)
        }
    }
}

@Composable
private fun KeyHint(key: String, action: String?) {
    val typography = VelvetTheme.typography
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(key, style = typography.label)
        action?.let { BasicText(it, style = typography.bodySmall) }
    }
}

@Composable
private fun Body(content: StreamsContent, actions: StreamsActions) {
    when (content) {
        StreamsContent.Loading -> SkeletonRows(SKELETONS, SkeletonHeight, Modifier.padding(top = VelvetSpacing.xxl))
        is StreamsContent.Loaded -> ReleaseList(content, actions)
        is StreamsContent.Empty ->
            Message(R.string.streams_empty_title, R.string.streams_empty_body, content.notices, actions)
        is StreamsContent.Failed ->
            Message(R.string.streams_failed_title, R.string.streams_failed_body, content.notices, actions)
    }
}

@Composable
private fun ReleaseList(content: StreamsContent.Loaded, actions: StreamsActions) {
    val first = remember { FocusRequester() }
    val firstKey = content.sections.firstOrNull()?.rows?.firstOrNull()?.key
    // Focus lands on the first release once, when the list first has one; later arrivals never steal it.
    LaunchedEffect(firstKey != null) { if (firstKey != null) first.requestFocus() }
    LazyColumn(
        Modifier.fillMaxSize().focusRestorer().testTag("streams:list"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = VelvetSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
    ) {
        if (content.notices.isNotEmpty()) {
            item(key = "notices", contentType = "notices") { Notices(content.notices) }
        }
        sections(content.sections, first, actions)
        if (content.isSearching) {
            item(key = "searching", contentType = "searching") {
                BasicText(stringResource(R.string.streams_still_asking), style = VelvetTheme.typography.bodySmall)
            }
        }
    }
}

private fun LazyListScope.sections(
    sections: ImmutableList<StreamSection>,
    first: FocusRequester,
    actions: StreamsActions,
) {
    sections.forEachIndexed { sectionIndex, section ->
        item(key = "section/${section.key}", contentType = "section") { SectionHeading(section) }
        items(section.rows, key = { it.key }, contentType = { "release" }) { row ->
            val isFirst = sectionIndex == 0 && row == section.rows.first()
            ReleaseRow(row, { actions.onChoose(row.key) }, if (isFirst) Modifier.focusRequester(first) else Modifier)
        }
    }
}

@Composable
private fun SectionHeading(section: StreamSection) {
    val typography = VelvetTheme.typography
    Row(
        Modifier.padding(top = VelvetSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.Bottom,
    ) {
        BasicText(section.addonName, style = typography.titleLarge)
        BasicText(section.rows.size.toString(), style = typography.label)
    }
}

@Composable
private fun ReleaseRow(row: StreamRowUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvListRow(onClick, modifier.fillMaxWidth().testTag("release:${row.key}")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.lg),
            verticalAlignment = Alignment.Top,
        ) {
            ReleaseText(row, Modifier.weight(1f))
            row.size?.let { SizeLabel(it) }
        }
    }
}

@Composable
private fun Message(
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    notices: ImmutableList<String>,
    actions: StreamsActions,
) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { retry.requestFocus() }
    StateMessage(
        title = stringResource(titleRes),
        body = stringResource(bodyRes),
        modifier = Modifier.padding(top = VelvetSpacing.xxl).width(VelvetSpacing.tvReadableWidth),
    ) {
        if (notices.isNotEmpty()) Notices(notices)
        TvPillButton(
            text = stringResource(R.string.streams_retry),
            onClick = actions::onRetry,
            modifier = Modifier.focusRequester(retry).testTag("streams:retry"),
            style = ButtonStyle.Primary,
        )
    }
}
