package codes.afk.velvet.feature.search.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.feature.search.AddonLine
import codes.afk.velvet.feature.search.AddonLineStatus
import codes.afk.velvet.feature.search.R
import kotlinx.collections.immutable.ImmutableList

private val NoticeDot = VelvetSpacing.sm - VelvetSpacing.xs / 2

/** "Movie · 2024": what the top result is, under its logo. */
@Composable
internal fun MetaPreview.kindLine(): String {
    val kind =
        stringResource(if (type == ContentType.Series) R.string.search_kind_series else R.string.search_kind_movie)
    return listOfNotNull(kind, releaseInfo).joinToString(" · ")
}

/**
 * One line for each add-on that could not help: "Velvet samples has no search." in secondary text, "Cinemeta did not
 * answer." with a small amber dot, "Slow is still searching.". Add-ons that answered say nothing.
 */
@Composable
internal fun AddonNotes(lines: ImmutableList<AddonLine>, modifier: Modifier = Modifier) {
    val notes = lines.filter { it.status != AddonLineStatus.Found }
    if (notes.isEmpty()) return
    Column(modifier.testTag("search:notes"), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        notes.forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (line.status == AddonLineStatus.DidNotAnswer) {
                    Spacer(Modifier.size(NoticeDot).background(VelvetColors.warn, VelvetShapes.circle))
                }
                BasicText(line.note(), style = VelvetTheme.typography.meta.copy(color = VelvetColors.fg3))
            }
        }
    }
}

@Composable
private fun AddonLine.note(): String =
    when (status) {
        AddonLineStatus.CannotSearch -> stringResource(R.string.search_cannot_search, addonName)
        AddonLineStatus.DidNotAnswer -> stringResource(R.string.search_did_not_answer, addonName)
        else -> stringResource(R.string.search_still_searching, addonName)
    }
