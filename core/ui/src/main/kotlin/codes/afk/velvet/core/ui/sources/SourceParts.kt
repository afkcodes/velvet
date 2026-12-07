package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.component.SheetInk
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.core.ui.R
import kotlinx.collections.immutable.ImmutableList

// `.st` and `.badges` in a release's row: the same on the phone's sheet and panel and on the TV's panel.
private val StatusGap = 6.dp
private val StatusIcon = 14.dp
private val BadgeGap = 6.dp
private val SizeGap = 10.dp

// A release that may stall says so on a second status line, its glyph beside the first line of its words.
private val StallGap = 4.dp
private val StallGlyphTop = 1.dp
private const val THIN_SPACE = " "

// `.dead .q`, `.dead .s` and `.dead .n`: what a release that isn't the real video offers, set back. What it is said to
// be instead is never dimmed.
private const val CLIP_FACTS_ALPHA = .45f
private const val CLIP_NAME_ALPHA = .6f

// `.eb`: the tick at the end of "Playing now".
private val TickSize = 18.dp

/** What the sources' heading says under "Sources": what they are for, and how many were found so far. */
@Composable
public fun sourcesLine(sources: SourcesUi): String =
    when (val content = sources.content) {
        SourcesContent.Searching -> stringResource(R.string.sources_searching, sources.subject)
        is SourcesContent.Found ->
            pluralStringResource(R.plurals.sources_found, content.found, sources.subject, content.found)
        else -> sources.subject
    }

/** What stands over the words of a release in a card: why it does, in small capitals, and the playing one's tick. */
@Composable
internal fun SourceEyebrow(card: SourceCard, modifier: Modifier = Modifier) {
    val words =
        when (card) {
            SourceCard.PlayPicks -> R.string.sources_play_picks
            SourceCard.PlayingNow -> R.string.sources_playing_now
        }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(stringResource(words).uppercase(), style = VelvetTheme.typography.smallEyebrow)
        if (card == SourceCard.PlayingNow) {
            Spacer(Modifier.weight(1f))
            VelvetIcon(VelvetGlyph.Check, null, Modifier.size(TickSize), tint = VelvetColors.chrome)
        }
    }
}

/** A release's quality badges, and its size at the end of their line. */
@Composable
internal fun SourceFacts(row: SourceRowUi, modifier: Modifier = Modifier) {
    Row(
        modifier.then(if (row.clip != null) Modifier.alpha(CLIP_FACTS_ALPHA) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(SizeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceBadges(row.badges, Modifier.weight(1f))
        row.size?.let { SourceSize(it) }
    }
}

/** A release's quality badges, in a row. */
@Composable
public fun SourceBadges(badges: ImmutableList<String>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(BadgeGap)) { badges.forEach { QualityBadge(it) } }
}

/** A release's size: the number, then its unit smaller and quieter ("78.9 GB"). */
@Composable
private fun SourceSize(size: FileSize, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography
    val text = buildAnnotatedString {
        append(size.value)
        withStyle(type.sourceUnit.copy(color = SheetInk.quiet)) { append(THIN_SPACE + size.unit) }
    }
    BasicText(text, modifier, style = type.sourceSize, maxLines = 1)
}

/** A release's file name, on [maxLines] at most. */
@Composable
internal fun SourceName(row: SourceRowUi, maxLines: Int, modifier: Modifier = Modifier) {
    val name = row.name ?: return
    BasicText(
        name,
        modifier.then(if (row.clip != null) Modifier.alpha(CLIP_NAME_ALPHA) else Modifier),
        style = VelvetTheme.typography.releaseName.copy(color = SheetInk.quiet),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * `.st`: ready to play (and through which service), not cached, or only which add-on found it; and under it, for a
 * release the connection can't carry, that it may stall, in the same style. One known to be a clip in place of the
 * video says that instead.
 */
@Composable
internal fun SourceStatusLine(row: SourceRowUi, modifier: Modifier = Modifier) {
    val clip = row.clip
    Column(modifier, verticalArrangement = Arrangement.spacedBy(StallGap)) {
        if (clip != null) {
            val notReal = if (clip.episode) R.string.sources_not_the_episode else R.string.sources_not_the_film
            val length = stringResource(R.string.sources_clip, clip.length)
            StatusWords(VelvetGlyph.Warning, stringResource(notReal), length, VelvetColors.fg2)
        } else {
            when (row.status) {
                SourceStatus.Ready ->
                    StatusWords(VelvetGlyph.Bolt, stringResource(R.string.sources_ready), row.via, VelvetColors.fg2)
                SourceStatus.NotCached ->
                    StatusWords(
                        VelvetGlyph.Hourglass,
                        stringResource(R.string.sources_not_cached),
                        row.via,
                        SheetInk.quiet,
                    )
                SourceStatus.Unknown ->
                    StatusWords(null, stringResource(R.string.sources_from, row.via), null, SheetInk.quiet)
            }
            row.stall?.let { SourceStallLine(it) }
        }
    }
}

/** "Ready to play · RealDebrid" after its glyph: what is [said] in [tone], and [after] it in the quiet ink. */
@Composable
private fun StatusWords(icon: VelvetGlyph?, said: String, after: String?, tone: Color) {
    val type = VelvetTheme.typography.sourceStatus
    val quiet = SheetInk.quiet
    Row(horizontalArrangement = Arrangement.spacedBy(StatusGap), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { VelvetIcon(it, null, Modifier.size(StatusIcon), tint = tone) }
        val text = buildAnnotatedString {
            append(said)
            after?.let { withStyle(type.toSpanStyle().copy(color = quiet)) { append(" · $it") } }
        }
        BasicText(text, style = type.copy(color = tone), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "May stall: needs about 60 Mb/s, this connection gives about 25", after the warning glyph. */
@Composable
private fun SourceStallLine(stall: SourceStall) {
    Row(horizontalArrangement = Arrangement.spacedBy(StatusGap)) {
        VelvetIcon(
            VelvetGlyph.Warning,
            null,
            Modifier.padding(top = StallGlyphTop).size(StatusIcon),
            tint = VelvetColors.warn,
        )
        BasicText(
            stringResource(R.string.sources_may_stall, stall.needsMbps, stall.givesMbps),
            style = VelvetTheme.typography.sourceStatus.copy(color = VelvetColors.fg2),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
