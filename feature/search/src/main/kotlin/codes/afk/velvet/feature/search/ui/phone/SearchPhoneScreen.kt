package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.PageTitle
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.core.ui.PageMessage
import codes.afk.velvet.core.ui.PhoneGridPoster
import codes.afk.velvet.core.ui.PosterSkeleton
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.SearchUiState
import codes.afk.velvet.feature.search.TopResult
import codes.afk.velvet.feature.search.ui.AddonNotes
import codes.afk.velvet.feature.search.ui.kindLine
import kotlinx.collections.immutable.ImmutableList

private val Gutter = VelvetSpacing.xl
private val FieldHeight = 50.dp
private val TopHeight = 196.dp
private const val COLUMNS = 3

/** A section starts 30 dp under the one before it, and its heading is 12 dp over what it heads (the mockup's). */
private val SectionTop = 30.dp
private val HeaderBottom = 12.dp

/** The space under each poster row, caption included. */
private val RowGap = 12.dp

/** The still of the top result keeps its upper part, where faces usually are: 50 % toward the top. */
private val TopArtAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -TOP_ART_BIAS)
private const val SKELETONS = 6
private const val TOP_ART_BIAS = 0.5f

/** Darkest at the bottom, where the logo sits: 85 % fading to clear by 60 % of the height (the mockup's gradient). */
private val TopShade = listOf(ShadeStop(0f, 0.85f), ShadeStop(0.6f, 0f), ShadeStop(1f, 0f))

/**
 * Search on the phone: the page title, the field on a card with its clear button, then the top result as a still with
 * its logo, the movies and the series in three columns, and a line for each add-on that could not help. With nothing
 * typed it shows the recent searches. People are not a result: add-ons return titles only.
 */
@Composable
internal fun SearchPhoneScreen(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content == SearchContent.Searching)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val backdrop = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:search")) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                modifier = Modifier.fillMaxSize().backdropSource(backdrop).testTag("search:list"),
                // The end scrolls clear of the app's floating tab bar.
                contentPadding = PaddingValues(start = Gutter, end = Gutter, bottom = tabBarClearance()),
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                item(key = "title", span = full()) {
                    PageTitle(
                        stringResource(R.string.search_title),
                        Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 14.dp),
                    )
                }
                item(key = "field", span = full()) { Field(state.query, actions) }
                content(state, actions, if (arrived) Arrives.fade() else null)
                item(key = "end", span = full()) { Box(Modifier.height(VelvetSpacing.lg)) }
            }
            StatusBarStrip(backdrop)
        }
    }
}

private fun full(): LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(COLUMNS) }

@Composable
private fun Field(query: String, actions: SearchActions) {
    val field = rememberTextFieldState(query)
    SyncField(field, query, actions)
    Row(
        Modifier.padding(top = VelvetSpacing.lg)
            .fillMaxWidth()
            .heightIn(min = FieldHeight)
            .background(VelvetColors.card, VelvetShapes.button)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(RemixIcon.Search, null, Modifier.size(20.dp), tint = VelvetColors.fg3)
        Box(Modifier.weight(1f)) {
            if (field.text.isEmpty()) {
                BasicText(
                    stringResource(R.string.search_placeholder),
                    style = VelvetTheme.typography.input.copy(color = VelvetColors.fg3),
                )
            }
            BasicTextField(
                state = field,
                modifier = Modifier.fillMaxWidth().testTag("search:field"),
                textStyle = VelvetTheme.typography.input,
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(VelvetColors.fg),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = KeyboardActionHandler { actions.onSubmit() },
            )
        }
        if (field.text.isNotEmpty()) {
            VelvetIcon(
                RemixIcon.Close,
                stringResource(R.string.search_clear_field),
                Modifier.pressable({
                        field.setTextAndPlaceCursorAtEnd("")
                        actions.onClear()
                    })
                    .size(24.dp)
                    .testTag("search:clear"),
                tint = VelvetColors.fg2,
            )
        }
    }
}

/** The field and the ViewModel say the same text: typing goes up, a recent search chosen elsewhere comes down. */
@Composable
private fun SyncField(field: TextFieldState, query: String, actions: SearchActions) {
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(actions::onQueryChange) }
    LaunchedEffect(query) { if (field.text.toString() != query) field.setTextAndPlaceCursorAtEnd(query) }
}

private fun LazyGridScope.content(state: SearchUiState, actions: SearchActions, fadeIn: FiniteAnimationSpec<Float>?) {
    when (val content = state.content) {
        SearchContent.Idle -> recents(state.recent, actions)
        SearchContent.Searching -> skeleton()
        is SearchContent.Empty ->
            item(key = "empty", span = full()) {
                Column(Modifier.padding(top = VelvetSpacing.xl).testTag("search:empty")) {
                    PageMessage(
                        stringResource(R.string.search_empty_title),
                        stringResource(R.string.search_empty_body, state.query.trim()),
                    )
                    AddonNotes(content.lines, Modifier.padding(top = VelvetSpacing.lg))
                }
            }
        is SearchContent.Found -> found(content, actions, fadeIn)
    }
}

private fun LazyGridScope.skeleton() {
    item(key = "top-skeleton", span = full()) {
        Box(
            Modifier.padding(top = VelvetSpacing.xl)
                .fillMaxWidth()
                .height(TopHeight)
                .background(VelvetColors.card, VelvetShapes.group)
        )
    }
    items(SKELETONS, key = { "skeleton$it" }) {
        PosterSkeleton(Modifier.padding(bottom = RowGap))
    }
}

private fun LazyGridScope.found(
    content: SearchContent.Found,
    actions: SearchActions,
    fadeIn: FiniteAnimationSpec<Float>?,
) {
    content.top?.let { top ->
        item(key = "top-header", span = full()) {
            SectionHeader(
                stringResource(R.string.search_top_result),
                Modifier.padding(top = SectionTop, bottom = HeaderBottom),
            )
        }
        item(key = "top", span = full()) { TopCard(top, actions, Modifier.animateItem(fadeIn, null, null)) }
    }
    section("movies", R.string.search_movies, R.string.search_none_movies, content.movies, actions, fadeIn)
    section("series", R.string.search_series, R.string.search_none_series, content.series, actions, fadeIn)
    item(key = "notes", span = full()) { AddonNotes(content.lines, Modifier.padding(top = VelvetSpacing.md)) }
}

private fun LazyGridScope.section(
    key: String,
    heading: Int,
    none: Int,
    titles: ImmutableList<MetaPreview>,
    actions: SearchActions,
    fadeIn: FiniteAnimationSpec<Float>?,
) {
    item(key = "$key-header", span = full()) {
        SectionHeader(stringResource(heading), Modifier.padding(top = SectionTop, bottom = HeaderBottom))
    }
    if (titles.isEmpty()) {
        item(key = "$key-none", span = full()) {
            BasicText(stringResource(none), style = VelvetTheme.typography.meta.copy(color = VelvetColors.fg3))
        }
    }
    items(titles, key = { "$key/${it.id}" }, contentType = { "poster" }) { title ->
        PhoneGridPoster(
            poster = title.poster,
            name = title.name,
            caption = title.releaseInfo,
            onClick = { actions.onOpen(title) },
            modifier =
                Modifier.animateItem(fadeIn, null, null).padding(bottom = RowGap).testTag("search:result:${title.id}"),
        )
    }
}

/** The best match: its still, the logo at the bottom left and "Movie · 2024" at the right, over a dark shade. */
@Composable
private fun TopCard(top: TopResult, actions: SearchActions, modifier: Modifier = Modifier) {
    Box(
        modifier
            .pressable({ actions.onOpen(top.title) }, PressScale.TILE)
            .fillMaxWidth()
            .height(TopHeight)
            .clip(VelvetShapes.group)
            .background(VelvetColors.card)
            .testTag("search:top")
    ) {
        top.backdrop?.let { url ->
            Image(
                rememberArtwork(url, 360.dp, TopHeight, arrives = true),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = TopArtAlignment,
            )
        }
        Box(Modifier.fillMaxSize().artShade(ShadeEdge.Bottom, TopShade))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (top.logo != null) LogoImage(top.logo, top.logoIsDark, top.title.name, 150.dp, 50.dp, arrives = true)
            else BasicText(top.title.name, style = VelvetTheme.typography.cardTitle)
            BasicText(top.title.kindLine(), style = VelvetTheme.typography.meta)
        }
    }
}

private fun LazyGridScope.recents(recent: ImmutableList<String>, actions: SearchActions) {
    if (recent.isEmpty()) {
        item(key = "hint", span = full()) {
            PageMessage(
                stringResource(R.string.search_hint_title),
                stringResource(R.string.search_hint_body),
                Modifier.padding(top = VelvetSpacing.xxl).testTag("search:hint"),
            )
        }
        return
    }
    item(key = "recent-header", span = full()) {
        Row(Modifier.padding(top = VelvetSpacing.xl).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(stringResource(R.string.search_recent), style = VelvetTheme.typography.sectionTitle)
            BasicText(
                stringResource(R.string.search_clear_recent),
                Modifier.pressable(actions::onClearRecent).testTag("search:clear-recent"),
                style = VelvetTheme.typography.facts,
            )
        }
    }
    item(key = "recent", span = full()) {
        Column(Modifier.fillMaxWidth().background(VelvetColors.card, VelvetShapes.group)) {
            recent.forEach { text -> RecentRow(text, actions) }
        }
    }
}

@Composable
private fun RecentRow(text: String, actions: SearchActions) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .rowPress({ actions.onRecent(text) }, contentInset = 16.dp)
            .padding(start = 16.dp)
            .testTag("search:recent:$text"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(RemixIcon.Clock, null, Modifier.size(18.dp), tint = VelvetColors.fg3)
        BasicText(text, Modifier.weight(1f), style = VelvetTheme.typography.cardTitle.copy(color = VelvetColors.fg))
        Box(
            Modifier.pressable({ actions.onForgetRecent(text) }).size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(
                RemixIcon.Close,
                stringResource(R.string.search_forget),
                Modifier.size(18.dp),
                tint = VelvetColors.fg3,
            )
        }
    }
}
