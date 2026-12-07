package codes.afk.velvet.feature.search.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.feature.search.AddonLine
import codes.afk.velvet.feature.search.AddonLineStatus
import codes.afk.velvet.feature.search.Missed
import codes.afk.velvet.feature.search.R
import kotlinx.collections.immutable.ImmutableList

// A warning's line (`.warnline`): a 14 dp glyph in the warning's ink, 6 dp before its words.
private val WarningGlyph = 14.dp
private val TryGap = 6.dp

/** "Movie · 2024": what the top result is, under its logo. */
@Composable
internal fun MetaPreview.kindLine(): String {
    val kind =
        stringResource(if (type == ContentType.Series) R.string.search_kind_series else R.string.search_kind_movie)
    return listOfNotNull(kind, releaseInfo).joinToString(" · ")
}

/**
 * Under the results, quietly: what did not answer ([missed], drawn by the caller for its form factor) and one line for
 * each add-on that could not help ("Velvet samples has no search.", "Slow is still searching."). Nothing when nothing
 * is amiss.
 */
@Composable
internal fun ResultNotes(
    lines: ImmutableList<AddonLine>,
    missed: Missed,
    modifier: Modifier = Modifier,
    missedNote: @Composable () -> Unit,
) {
    if (missed.catalogs.isEmpty() && lines.all { it.status == AddonLineStatus.Found }) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s2)) {
        missedNote()
        AddonNotes(lines)
    }
}

@Composable
private fun AddonNotes(lines: ImmutableList<AddonLine>, modifier: Modifier = Modifier) {
    val notes = lines.filter { it.status != AddonLineStatus.Found }
    if (notes.isEmpty()) return
    Column(modifier.testTag("search:notes"), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s2)) {
        notes.forEach { line -> Note(line.note()) }
    }
}

/** A line of the notes under the results, in the dim ink; a warning ([warn]) leads with its glyph in amber. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, warn: Boolean = false) {
    val colors = VelvetTheme.colors
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(TryGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (warn) WarningMark()
        BasicText(text, style = VelvetTheme.type.sub, color = { colors.fgDim })
    }
}

@Composable
private fun WarningMark() {
    VelvetIcon(
        VelvetGlyph.Warning,
        null,
        Modifier.size(WarningGlyph),
        active = true,
        tint = VelvetTheme.colors.warningText,
    )
}

/** The phone's line for what did not answer: "Movies from Cinemeta didn’t answer · Try again". */
@Composable
internal fun MissedNote(missed: Missed, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (missed.catalogs.isEmpty()) return
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type.sub
    val strong = remember(type) { type.copy(fontWeight = FontWeight.SemiBold) }
    Row(
        modifier.testTag("search:missed"),
        horizontalArrangement = Arrangement.spacedBy(TryGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WarningMark()
        BasicText(
            "${missed.sentence()} ·",
            Modifier.weight(1f, fill = false),
            style = type,
            color = { colors.fgDim },
        )
        if (missed.retrying) {
            BasicText(stringResource(R.string.search_trying_again), style = type, color = { colors.fgDim })
        } else {
            BasicText(
                stringResource(R.string.search_try_again),
                Modifier.pressable(onRetry).testTag("search:retry"),
                style = strong,
                color = { colors.fg },
            )
        }
    }
}

/** "Movies from Cinemeta didn’t answer", "Movies from A and Series from B didn’t answer". */
@Composable
internal fun Missed.sentence(): String {
    val and = stringResource(R.string.search_and)
    val what = catalogs.map {
        val format = if (it.type == ContentType.Series) R.string.search_missed_series else R.string.search_missed_movies
        stringResource(format, it.addonName)
    }
    return stringResource(R.string.search_missed, what.spoken(and))
}

/** "AIOStreams", "AIOStreams and Cinemeta", "AIOStreams, Cinemeta and OpenSubtitles". Pure. */
internal fun List<String>.spoken(and: String): String =
    when (size) {
        0 -> ""
        1 -> first()
        else -> dropLast(1).joinToString(", ") + and + last()
    }

@Composable
private fun AddonLine.note(): String =
    when (status) {
        AddonLineStatus.CannotSearch -> stringResource(R.string.search_cannot_search, addonName)
        else -> stringResource(R.string.search_still_searching, addonName)
    }
