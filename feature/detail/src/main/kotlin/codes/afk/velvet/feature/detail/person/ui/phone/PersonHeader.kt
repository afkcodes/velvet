package codes.afk.velvet.feature.detail.person.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PersonPhoto
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonUiState
import codes.afk.velvet.feature.detail.person.ui.words
import codes.afk.velvet.feature.detail.ui.Story

// The picture stands under the top row as a page's title does; the name 16 under it, the story 16 under the name, four
// lines; the titles' heading 30 under that, and the grid 14 under it.
private val PhotoTop = 58.dp
private val PhotoSize = 132.dp
private val NameTop = 16.dp
private val BiographyTop = 16.dp
private const val BIOGRAPHY_LINES = 4
private val SectionTop = 30.dp
private val SectionFoot = 14.dp
private val WaitingLine = 14.dp
private val WaitingGap = 8.dp
private val LastLine = 180.dp
private val MessageGap = 12.dp

/** The person's picture, name and a few words about them, and the heading of what they were in. */
@Composable
internal fun PersonHeader(state: PersonUiState, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Column(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
        PersonPhoto(
            state.photo,
            PhotoSize,
            Modifier.padding(top = PhotoTop).align(Alignment.CenterHorizontally).pagePart(0),
            arrives = true,
        )
        BasicText(
            state.name,
            Modifier.fillMaxWidth().padding(top = NameTop).pagePart(1, wordsOnly = true).testTag("person:name"),
            style = VelvetTheme.type.title.copy(textAlign = TextAlign.Center),
            color = { colors.fg },
        )
        when (val content = state.content) {
            PersonContent.Loading -> BiographyPlaceholder(Modifier.padding(top = BiographyTop))
            is PersonContent.Loaded -> {
                content.biography?.let { Story(it, BIOGRAPHY_LINES, Modifier.padding(top = BiographyTop)) }
                if (content.titles.isEmpty()) NoTitles()
                else SectionHeader(stringResource(R.string.person_titles), Modifier.padding(top = SectionTop))
            }
            is PersonContent.Failed -> Unit
        }
        Box(Modifier.height(SectionFoot))
    }
}

@Composable
private fun BiographyPlaceholder(modifier: Modifier = Modifier) {
    val block = VelvetTheme.colors.surface
    Column(modifier) {
        repeat(BIOGRAPHY_LINES - 1) {
            Spacer(
                Modifier.padding(bottom = WaitingGap)
                    .fillMaxWidth()
                    .height(WaitingLine)
                    .background(block, VelvetShapes.xs)
            )
        }
        Spacer(Modifier.width(LastLine).height(WaitingLine).background(block, VelvetShapes.xs))
    }
}

@Composable
private fun NoTitles() {
    val colors = VelvetTheme.colors
    BasicText(
        stringResource(R.string.person_no_titles),
        Modifier.padding(top = SectionTop).testTag("person:none"),
        style = VelvetTheme.type.story,
        color = { colors.fgDim },
    )
}

/** The person could not be looked up: one calm sentence, and Try again. */
@Composable
internal fun PersonFailed(failed: PersonContent.Failed, actions: PersonActions, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(
        modifier
            .fillMaxSize()
            .padding(top = PhotoTop + PhotoSize, start = PersonGutter, end = PersonGutter)
            .testTag("person:failed"),
        verticalArrangement = Arrangement.spacedBy(MessageGap, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(stringResource(R.string.person_failed_title), style = type.heading, color = { colors.fg })
        BasicText(
            stringResource(failed.words),
            style = type.story.copy(textAlign = TextAlign.Center),
            color = { colors.fgDim },
        )
        PillButton(
            stringResource(UiR.string.sources_try_again),
            actions::onRetry,
            Modifier.testTag("btn:retry"),
            kind = ButtonKind.Secondary,
            icon = VelvetGlyph.Refresh,
        )
    }
}
