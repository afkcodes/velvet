package codes.afk.velvet.feature.detail.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.SourceRowUi
import codes.afk.velvet.feature.detail.SourceStall
import codes.afk.velvet.feature.detail.SourceStatus
import codes.afk.velvet.feature.detail.SourcesContent
import codes.afk.velvet.feature.detail.SourcesUi
import codes.afk.velvet.feature.detail.TitleAction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// `.st` and `.badges` in a release's row: the same on the phone's sheet and the TV's panel.
private val StatusGap = 6.dp
private val StatusIcon = 14.dp
private val BadgeGap = 6.dp

// A release that may stall says so on a second status line, its glyph beside the first line of its words.
private val StallGap = 4.dp
private val StallGlyphTop = 1.dp
private const val THIN_SPACE = " "

/** What the sources' heading says under "Sources": what they are for, and how many were found so far. */
@Composable
internal fun sourcesLine(sources: SourcesUi): String =
    when (val content = sources.content) {
        SourcesContent.Searching -> stringResource(R.string.detail_searching, sources.subject)
        is SourcesContent.Found ->
            pluralStringResource(R.plurals.detail_found, content.found, sources.subject, content.found)
        else -> sources.subject
    }

/** A release's quality badges, in a row. */
@Composable
internal fun SourceBadges(badges: ImmutableList<String>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(BadgeGap)) { badges.forEach { QualityBadge(it) } }
}

/** A release's size: the number, then its unit smaller and quieter ("78.9 GB"). */
@Composable
internal fun SourceSize(size: FileSize, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography
    val text = buildAnnotatedString {
        append(size.value)
        withStyle(type.sourceUnit) { append(THIN_SPACE + size.unit) }
    }
    BasicText(text, modifier, style = type.sourceSize, maxLines = 1)
}

/**
 * `.st`: ready to play (and through which service), not cached, or only which add-on found it; and under it, for a
 * release the connection can't carry, that it may stall, in the same style.
 */
@Composable
internal fun SourceStatusLine(row: SourceRowUi, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography.sourceStatus
    val (icon, said) =
        when (row.status) {
            SourceStatus.Ready -> RemixIcon.Bolt to stringResource(R.string.detail_ready)
            SourceStatus.NotCached -> RemixIcon.Clock to stringResource(R.string.detail_not_cached)
            SourceStatus.Unknown -> null to null
        }
    val tone = if (row.status == SourceStatus.Ready) VelvetColors.fg2 else VelvetColors.fg3
    val from = stringResource(R.string.detail_from, row.via)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(StallGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(StatusGap), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { VelvetIcon(it, null, Modifier.size(StatusIcon), tint = tone) }
            val text =
                if (said == null) {
                    buildAnnotatedString { append(from) }
                } else {
                    buildAnnotatedString {
                        append(said)
                        withStyle(type.toSpanStyle().copy(color = VelvetColors.fg3)) { append(" · ${row.via}") }
                    }
                }
            BasicText(text, style = type.copy(color = tone), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        row.stall?.let { SourceStallLine(it) }
    }
}

/** "May stall: needs about 60 Mb/s, this connection gives about 25", after the warning glyph. */
@Composable
private fun SourceStallLine(stall: SourceStall) {
    Row(horizontalArrangement = Arrangement.spacedBy(StatusGap)) {
        VelvetIcon(
            RemixIcon.Warning,
            null,
            Modifier.padding(top = StallGlyphTop).size(StatusIcon),
            tint = VelvetColors.warn,
        )
        BasicText(
            stringResource(R.string.detail_may_stall, stall.needsMbps, stall.givesMbps),
            style = VelvetTheme.typography.sourceStatus.copy(color = VelvetColors.fg2),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One thing "⋯" offers, with its glyph and words. */
internal class MenuItem(val action: TitleAction, val icon: RemixIcon, val label: String)

/** What "⋯" offers, as rows; My List is not among them, it has its own button. */
@Composable
internal fun rememberMenuItems(menu: ImmutableList<TitleAction>): ImmutableList<MenuItem> {
    val resources = LocalResources.current
    return remember(menu, resources) {
        menu
            .mapNotNull { action ->
                val (icon, label) =
                    when (action) {
                        is TitleAction.WatchTrailer -> RemixIcon.Trailer to R.string.detail_watch_trailer
                        is TitleAction.StartOver -> RemixIcon.History to R.string.detail_start_over
                        is TitleAction.MarkWatched ->
                            RemixIcon.Watched to
                                if (action.season != null) R.string.detail_mark_season_watched
                                else R.string.detail_mark_watched
                        is TitleAction.MarkUnwatched -> RemixIcon.EyeOff to R.string.detail_mark_unwatched
                        is TitleAction.RemoveFromContinue -> RemixIcon.Close to R.string.detail_remove_from_continue
                        TitleAction.ToggleMyList -> return@mapNotNull null
                    }
                MenuItem(action, icon, resources.getString(label))
            }
            .toImmutableList()
    }
}
