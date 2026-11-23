package codes.afk.velvet.feature.streams.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.phone.PhoneCircleIconButton
import codes.afk.velvet.core.designsystem.phone.PhonePressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberArtwork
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

private val Gutter = VelvetSpacing.xl
private val BackdropHeight = 320.dp
private val BackButtonClearance = 64.dp
private val RowFill = Color.White.copy(alpha = 0.06f)
private val SkeletonHeight = 96.dp
private const val SKELETONS = 6
private const val BACKDROP_ALPHA = 0.34f

/**
 * The stream list on the phone, full screen: the title and episode over a soft copy of its backdrop, then one section
 * per add-on as it answers, each release a row to tap. Failures are notices above the list, not holes in it.
 */
@Composable
internal fun StreamsPhoneScreen(state: StreamsUiState, actions: StreamsActions, modifier: Modifier = Modifier) {
    val landing = rememberReleasesLanding(state.content)
    Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:streams")) {
        Backdrop(state.backdrop)
        LazyColumn(
            Modifier.fillMaxSize().testTag("streams:list"),
            contentPadding = WindowInsets.systemBars.asPaddingValues(),
            verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        ) {
            item(key = "header", contentType = "header") { Header(state, Modifier.pagePart(0)) }
            content(state.content, actions, landing)
        }
        PhoneCircleIconButton(
            icon = RemixIcon.ChevronLeft,
            contentDescription = stringResource(R.string.streams_back),
            onClick = actions::onBack,
            modifier =
                Modifier.padding(WindowInsets.statusBars.asPaddingValues())
                    .padding(start = VelvetSpacing.lg, top = VelvetSpacing.sm)
                    .testTag("streams:back"),
        )
    }
}

/** The title's backdrop, decoded very small and drawn large: soft by itself, and it fades to the ground below. */
@Composable
private fun Backdrop(url: String?) {
    if (url == null) return
    val painter = rememberArtwork(url, width = 64.dp, height = 36.dp, arrives = true)
    Image(
        painter,
        contentDescription = null,
        modifier =
            Modifier.fillMaxWidth()
                .height(BackdropHeight)
                .graphicsLayer {
                    alpha = BACKDROP_ALPHA
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
                        blendMode = BlendMode.DstIn,
                    )
                },
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun Header(state: StreamsUiState, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(
        modifier.padding(horizontal = Gutter).padding(top = BackButtonClearance, bottom = VelvetSpacing.md),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs),
    ) {
        BasicText(stringResource(R.string.streams_eyebrow).uppercase(), style = typography.eyebrow)
        BasicText(state.title, style = typography.pageTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        state.episode?.let { BasicText(it, style = typography.cardTitle.copy(color = VelvetColors.fg2)) }
    }
}

private fun LazyListScope.content(content: StreamsContent, actions: StreamsActions, landing: ReleasesLanding) {
    when (content) {
        StreamsContent.Loading ->
            item(key = "loading", contentType = "loading") {
                SkeletonRows(SKELETONS, SkeletonHeight, Modifier.padding(horizontal = Gutter))
            }
        is StreamsContent.Loaded -> loaded(content, actions, landing)
        is StreamsContent.Empty ->
            item(key = "empty", contentType = "message") {
                Message(R.string.streams_empty_title, R.string.streams_empty_body, content.notices, actions)
            }
        is StreamsContent.Failed ->
            item(key = "failed", contentType = "message") {
                Message(R.string.streams_failed_title, R.string.streams_failed_body, content.notices, actions)
            }
    }
}

private fun LazyListScope.loaded(content: StreamsContent.Loaded, actions: StreamsActions, landing: ReleasesLanding) {
    if (content.notices.isNotEmpty()) {
        item(key = "notices", contentType = "notices") {
            Notices(content.notices, Modifier.padding(horizontal = Gutter))
        }
    }
    // Each heading and row's place from the top, which is when it comes in.
    var place = 0
    content.sections.forEach { section ->
        val heading = place
        item(key = "section/${section.key}", contentType = "section") {
            SectionHeading(section, Modifier.landing(landing, this, section.key, heading))
        }
        itemsIndexed(section.rows, key = { _, row -> row.key }, contentType = { _, _ -> "release" }) { index, row ->
            val arrival = Modifier.landing(landing, this, row.key, heading + 1 + index)
            ReleaseRow(row, { actions.onChoose(row.key) }, arrival.padding(horizontal = Gutter))
        }
        place += section.rows.size + 1
    }
    if (content.isSearching) {
        item(key = "searching", contentType = "searching") {
            BasicText(
                stringResource(R.string.streams_still_asking),
                Modifier.padding(horizontal = Gutter),
                style = VelvetTheme.typography.meta,
            )
        }
    }
}

@Composable
private fun SectionHeading(section: StreamSection, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Row(
        modifier.padding(horizontal = Gutter).padding(top = VelvetSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.Bottom,
    ) {
        BasicText(section.addonName, style = typography.sectionTitle)
        BasicText(section.rows.size.toString(), style = typography.eyebrow)
    }
}

@Composable
private fun ReleaseRow(row: StreamRowUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.streams_play_description, row.title)
    PhonePressable(onClick, modifier.fillMaxWidth().semantics { contentDescription = description }, color = RowFill) {
        Row(
            Modifier.padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            ReleaseText(row, Modifier.weight(1f))
            row.size?.let { SizeLabel(it) }
        }
    }
}

@Composable
private fun Message(
    titleRes: Int,
    bodyRes: Int,
    notices: kotlinx.collections.immutable.ImmutableList<String>,
    actions: StreamsActions,
) {
    StateMessage(
        title = stringResource(titleRes),
        body = stringResource(bodyRes),
        modifier = Modifier.padding(horizontal = Gutter).padding(top = VelvetSpacing.xl),
    ) {
        if (notices.isNotEmpty()) Notices(notices)
        PhoneButton(
            text = stringResource(R.string.streams_retry),
            onClick = actions::onRetry,
            modifier = Modifier.fillMaxWidth().testTag("streams:retry"),
            style = ButtonStyle.Primary,
        )
    }
}
