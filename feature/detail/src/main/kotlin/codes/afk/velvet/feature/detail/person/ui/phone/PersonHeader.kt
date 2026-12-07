package codes.afk.velvet.feature.detail.person.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.GlassPillButton
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.ui.PersonPhoto
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonUiState
import codes.afk.velvet.feature.detail.person.ui.words

// The picture stands under the top bar as a browsing page's title does; the words as the title page's story.
private val PhotoTop = 58.dp
private val PhotoSize = 132.dp
private val NameTop = 16.dp
private val BiographyTop = 16.dp
private const val BIOGRAPHY_LINES = 4
private val MoreGap = 4.dp
private val SectionTop = 32.dp
private val SectionFoot = 14.dp
private val WaitingLine = 14.dp
private val WaitingGap = 8.dp
private val LastLine = 180.dp

/** The person's picture, name and a few words about them, and the heading of what they were in. */
@Composable
internal fun PersonHeader(state: PersonUiState, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
        PersonPhoto(
            state.photo,
            PhotoSize,
            Modifier.padding(top = PhotoTop).align(Alignment.CenterHorizontally).pagePart(0),
            arrives = true,
        )
        BasicText(
            state.name,
            Modifier.fillMaxWidth()
                .padding(top = NameTop)
                .pagePart(1, wordsOnly = true)
                .testTag("person:name")
                .cssLineBox(typography.pageHeading),
            style = typography.pageHeading.copy(textAlign = TextAlign.Center),
        )
        when (val content = state.content) {
            PersonContent.Loading -> BiographyPlaceholder(Modifier.padding(top = BiographyTop))
            is PersonContent.Loaded -> {
                content.biography?.let { Biography(it, Modifier.padding(top = BiographyTop)) }
                if (content.titles.isEmpty()) NoTitles()
                else SectionHeader(stringResource(R.string.person_titles), Modifier.padding(top = SectionTop))
            }
            is PersonContent.Failed -> Unit
        }
        Box(Modifier.height(SectionFoot))
    }
}

@Composable
private fun Biography(text: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    var clamped by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        BasicText(
            text,
            Modifier.testTag("person:biography"),
            style = VelvetTheme.typography.overview,
            maxLines = if (open) Int.MAX_VALUE else BIOGRAPHY_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) clamped = it.hasVisualOverflow },
        )
        if (clamped) {
            BasicText(
                stringResource(if (open) R.string.detail_read_less else R.string.detail_read_more),
                Modifier.padding(top = MoreGap).pressable({ open = !open }).testTag("btn:read"),
                style = VelvetTheme.typography.link,
            )
        }
    }
}

@Composable
private fun BiographyPlaceholder(modifier: Modifier = Modifier) {
    Column(modifier) {
        repeat(BIOGRAPHY_LINES - 1) {
            Placeholder(Modifier.padding(bottom = WaitingGap).fillMaxWidth().height(WaitingLine))
        }
        Placeholder(Modifier.width(LastLine).height(WaitingLine))
    }
}

@Composable
private fun NoTitles() {
    BasicText(
        stringResource(R.string.person_no_titles),
        Modifier.padding(top = SectionTop).testTag("person:none"),
        style = VelvetTheme.typography.lead,
    )
}

/** The person could not be looked up: one calm sentence, and Try again. */
@Composable
internal fun PersonFailed(
    failed: PersonContent.Failed,
    actions: PersonActions,
    stage: Backdrop?,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        VelvetGlyph.Offline,
        stringResource(R.string.person_failed_title),
        stringResource(failed.words),
        stage,
        modifier.fillMaxSize().padding(top = PhotoTop + PhotoSize).testTag("person:failed"),
    ) {
        GlassPillButton(
            stringResource(UiR.string.sources_try_again),
            VelvetGlyph.Refresh,
            actions::onRetry,
            stage,
            Modifier.testTag("btn:retry"),
        )
    }
}
