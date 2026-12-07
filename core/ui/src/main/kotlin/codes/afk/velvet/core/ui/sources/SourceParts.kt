package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.QualityTag
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.core.ui.R
import kotlinx.collections.immutable.ImmutableList

// `.src` in every list of sources (the phone's sheet, the TV's panel, the player's): tags 6 apart, the size 10 from
// them, the eyebrow 8 over the tags, the status pill 8 from what follows it.
private val TagGap = 6.dp
private val SizeGap = 10.dp
private val EyebrowGap = 8.dp
private val StatusGap = 8.dp
private val NoticeGap = 6.dp
private val NoticeGlyph = 16.dp
private val StallGlyph = 14.dp
private val StallGlyphTop = 1.dp
private val TickSize = 18.dp
private const val THIN_SPACE = " "

/**
 * A fake is dimmed by colour, not opacity: the ink mixed into the surface in sRGB, as CSS's `color-mix` does
 * (`.src.fake`). The mock mixes half of each, which is 3.5:1 on Paper and 4.3 on Charcoal; 58 % of the ink is the least
 * that keeps 4.5:1 on every paper, still well under the dim words' 7 to 8.
 */
internal const val FAKE_INK: Float = .58f

/** How far a row's file name and status stand under what is above them: the sheet's 7 and 9, the TV panel's 6 and 8. */
internal class SourceGaps(val name: Dp, val status: Dp)

/**
 * The inks a release's row is drawn in, each read while drawing: the sheet's at rest, and in a focused TV row white on
 * the title's colour, [turned] (0 to 1) of the way. [faded] is a fake's facts and name.
 */
@Stable
internal class SourceInks(
    val fg: ColorProducer,
    val dim: ColorProducer,
    val faded: ColorProducer,
    val turned: () -> Float,
)

/** The inks of a row on a sheet: the paper's, which do not move. */
@Composable
internal fun rememberSheetInks(): SourceInks {
    val colors = VelvetTheme.colors
    return remember(colors) {
        val fake = colors.fake()
        SourceInks(fg = { colors.fg }, dim = { colors.fgDim }, faded = { fake }, turned = { 0f })
    }
}

/** The inks of a TV row's [inks], which turn white as focus comes. */
@Composable
internal fun rememberRowInks(inks: TvRowInks): SourceInks {
    val colors = VelvetTheme.colors
    return remember(inks, colors) { SourceInks(inks.fg, inks.dim, inks.turn(colors.fake()), inks.turned) }
}

/** A fake's ink: [FAKE_INK] of the ink in the surface, mixed in sRGB. */
internal fun VelvetColorScheme.fake(): Color =
    Color(
        red = surface2.red + (fg.red - surface2.red) * FAKE_INK,
        green = surface2.green + (fg.green - surface2.green) * FAKE_INK,
        blue = surface2.blue + (fg.blue - surface2.blue) * FAKE_INK,
    )

/** What the sources' heading says under "Sources": what they are for, and how many were found so far. */
@Composable
public fun sourcesLine(sources: SourcesUi): String =
    when (val content = sources.content) {
        SourcesContent.Searching -> stringResource(R.string.sources_searching, sources.subject)
        is SourcesContent.Found ->
            pluralStringResource(R.plurals.sources_found, content.found, sources.subject, content.found)
        else -> sources.subject
    }

/**
 * A release, `.src`: why it stands apart when it does (Play picks it, or it is playing, ticked), its quality tags and
 * its size, its file name whole in DM Mono, and whether it is ready and through what. One known to be a clip in place
 * of the video says so in amber, its facts dimmed. Its words are in [inks].
 */
@Composable
internal fun SourceWords(row: SourceRowUi, inks: SourceInks, gaps: SourceGaps, modifier: Modifier = Modifier) {
    Column(modifier) {
        row.card?.let { SourceEyebrow(it, inks, Modifier.padding(bottom = EyebrowGap)) }
        SourceFacts(row, inks)
        row.name?.let { name ->
            BasicText(
                name,
                Modifier.padding(top = gaps.name),
                style = VelvetTheme.type.fileName,
                color = if (row.clip != null) inks.faded else inks.dim,
            )
        }
        SourceStatusLine(row, inks, Modifier.padding(top = gaps.status))
    }
}

/** `.k`: why a release stands apart, in small capitals, and the playing one's tick in the accent. */
@Composable
private fun SourceEyebrow(card: SourceCard, inks: SourceInks, modifier: Modifier = Modifier) {
    val words =
        when (card) {
            SourceCard.PlayPicks -> R.string.sources_play_picks
            SourceCard.PlayingNow -> R.string.sources_playing_now
        }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            stringResource(words).uppercase(),
            Modifier.weight(1f),
            style = VelvetTheme.type.smallEyebrow,
            color = inks.dim,
            maxLines = 1,
        )
        if (card == SourceCard.PlayingNow) Tick(inks.turned)
    }
}

/** The tick in the accent, turning white ([turned] of the way) on a focused row's colour: two glyphs, cross-faded. */
@Composable
private fun Tick(turned: () -> Float) {
    Box(Modifier.size(TickSize)) {
        VelvetIcon(VelvetGlyph.Check, null, Modifier.matchParentSize(), tint = VelvetTheme.colors.accent)
        VelvetIcon(
            VelvetGlyph.Check,
            null,
            Modifier.matchParentSize().graphicsLayer {
                alpha = turned()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
            tint = Color.White,
        )
    }
}

/** `.top`: a release's quality tags, wrapping when they must, and its size at the end of their line. */
@Composable
private fun SourceFacts(row: SourceRowUi, inks: SourceInks) {
    val ink = if (row.clip != null) inks.faded else inks.fg
    Row(horizontalArrangement = Arrangement.spacedBy(SizeGap), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(TagGap),
            verticalArrangement = Arrangement.spacedBy(TagGap),
        ) {
            row.badges.forEach { QualityTag(it, ink) }
        }
        row.size?.let { SourceSize(it, ink, if (row.clip != null) inks.faded else inks.dim) }
    }
}

/** A release's quality tags in a row, in the page's ink or [ink] (over a picture, the scheme's `onScrim`). */
@Composable
public fun SourceBadges(
    badges: ImmutableList<String>,
    modifier: Modifier = Modifier,
    ink: Color = VelvetTheme.colors.fg,
) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(TagGap),
        verticalArrangement = Arrangement.spacedBy(TagGap),
    ) {
        badges.forEach { QualityTag(it, ink = ink) }
    }
}

/** A release's size: the number in DM Mono, then its unit smaller and quieter ("9.6 GB", `.size`). */
@Composable
internal fun SourceSize(size: FileSize, ink: ColorProducer, unitInk: ColorProducer, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    Row(modifier) {
        BasicText(size.value, Modifier.alignByBaseline(), style = type.size, color = ink, maxLines = 1)
        BasicText(THIN_SPACE + size.unit, Modifier.alignByBaseline(), style = type.sizeUnit, color = unitInk)
    }
}

/**
 * `.st`: ready ("Ready", green, a bolt) or to be fetched first ("Downloads first", blue, an hourglass), then the
 * service it plays through or the add-on that found it; only the add-on where nothing says. Under it, for a release the
 * connection can't carry, that it may stall. One known to be a clip in place of the video says that instead, in amber.
 */
@Composable
private fun SourceStatusLine(row: SourceRowUi, inks: SourceInks, modifier: Modifier = Modifier) {
    val clip = row.clip
    if (clip != null) {
        ClipNotice(clip, modifier)
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(StatusGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(StatusGap), verticalAlignment = Alignment.CenterVertically) {
            when (row.status) {
                SourceStatus.Ready -> StatusPill(stringResource(R.string.sources_ready), Status.Ready)
                SourceStatus.NotCached ->
                    StatusPill(
                        stringResource(R.string.sources_not_cached),
                        Status.Waiting,
                        icon = VelvetGlyph.Hourglass,
                    )
                SourceStatus.Unknown -> Unit
            }
            val via =
                if (row.status == SourceStatus.Unknown) stringResource(R.string.sources_from, row.via) else row.via
            BasicText(
                via,
                style = VelvetTheme.type.sub,
                color = inks.dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        row.stall?.let { SourceStallLine(it, inks) }
    }
}

/** `.warnline`: "Not the real episode · 0:30 clip" after the warning glyph, in the warning's ink. */
@Composable
private fun ClipNotice(clip: SourceClip, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.warningText
    val notReal = stringResource(if (clip.episode) R.string.sources_not_the_episode else R.string.sources_not_the_film)
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(NoticeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Warning, null, Modifier.size(NoticeGlyph), tint = ink)
        BasicText(
            "$notReal · ${stringResource(R.string.sources_clip, clip.length)}",
            style = VelvetTheme.type.notice,
            color = { ink },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "May stall: needs about 60 Mb/s, this connection gives about 25", after the warning glyph in amber. */
@Composable
private fun SourceStallLine(stall: SourceStall, inks: SourceInks) {
    val warning = VelvetTheme.colors.warningText
    Row(horizontalArrangement = Arrangement.spacedBy(NoticeGap)) {
        VelvetIcon(
            VelvetGlyph.Warning,
            null,
            Modifier.padding(top = StallGlyphTop).size(StallGlyph),
            tint = warning,
        )
        BasicText(
            stringResource(R.string.sources_may_stall, stall.needsMbps, stall.givesMbps),
            style = VelvetTheme.type.sub,
            color = inks.dim,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
