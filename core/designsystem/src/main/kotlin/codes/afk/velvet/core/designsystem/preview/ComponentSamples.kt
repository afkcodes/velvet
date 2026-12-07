package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.CardCaption
import codes.afk.velvet.core.designsystem.component.FactChip
import codes.afk.velvet.core.designsystem.component.PageTitle
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.StillProgress
import codes.afk.velvet.core.designsystem.component.TvPill
import codes.afk.velvet.core.designsystem.component.WatchedTick
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.PhoneIconButton
import codes.afk.velvet.core.designsystem.phone.PhonePill
import codes.afk.velvet.core.designsystem.phone.PhoneRoundAction
import codes.afk.velvet.core.designsystem.phone.PhoneRoundButton
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.designsystem.tv.TvCircleIconButton
import codes.afk.velvet.core.designsystem.tv.TvRoundButton

/** The phone's buttons, pills, badges and chips on one screen. Tags are `button:<name>` and `pill:<name>`. */
@Composable
internal fun PhoneControlsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(VelvetSpacing.xl), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.lg)) {
        PageTitle("Library")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PhoneButton(
                "Resume S2 · E3",
                onClick = {},
                modifier = Modifier.weight(1f).testTag("button:play"),
                style = ButtonStyle.Primary,
                icon = VelvetGlyph.Play,
                detail = "31 min left",
            )
            PhoneIconButton(VelvetGlyph.Plus, "Add to watchlist", {}, Modifier.testTag("button:add"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PhoneButton("Play", onClick = {}, modifier = Modifier.weight(1f), style = ButtonStyle.Primary)
            PhoneButton("Releases", onClick = {}, modifier = Modifier.weight(1f).testTag("button:releases"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xl)) {
            PhoneRoundAction(VelvetGlyph.Plus, "Watchlist", {}, Modifier.testTag("button:action"))
            PhoneRoundAction(VelvetGlyph.Trailer, "Trailer", {})
            PhoneRoundAction(VelvetGlyph.Layers, "Releases", {})
        }
        Box(
            Modifier.fillMaxWidth().height(96.dp).background(VelvetColors.card, VelvetShapes.art),
            contentAlignment = Alignment.CenterEnd,
        ) {
            PhoneRoundButton(VelvetGlyph.Info, "Details", {}, Modifier.padding(end = VelvetSpacing.lg))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
            PhonePill("Watchlist", selected = true, onClick = {}, count = "12", modifier = Modifier.testTag("pill:on"))
            PhonePill("Continue", selected = false, onClick = {}, count = "4")
            PhonePill("Watched", selected = false, onClick = {}, count = "38")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QualityBadge("4K")
            QualityBadge("Dolby Vision")
            QualityBadge("Atmos")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FactChip("1080p")
            FactChip("HEVC")
            FactChip("Plays here", decisive = true)
        }
    }
}

/** The phone's cards as Home lays them out. Tags are `poster:<n>` and `still:<n>`. */
@Composable
internal fun PhoneCardsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = VelvetSpacing.xl), verticalArrangement = Arrangement.spacedBy(30.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
            SectionHeader("Continue Watching", Modifier.padding(horizontal = VelvetSpacing.xl))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = VelvetSpacing.xl),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                repeat(STILLS) { index ->
                    PhoneCard(
                        artwork = rememberSampleArtwork(index, width = 512, height = 288),
                        contentDescription = "Episode $index",
                        onClick = {},
                        modifier = Modifier.testTag("still:$index"),
                        kind = CardKind.Wide,
                        label = { CardCaption("Severance", "S2 · E${index + FIRST_EPISODE} · 31 min left") },
                    ) {
                        if (index == 0) StillProgress(SAMPLE_PROGRESS) else WatchedTick()
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
            SectionHeader(
                "Popular Movies",
                Modifier.padding(horizontal = VelvetSpacing.xl),
                seeAllLabel = "See all",
                onSeeAll = {},
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = VelvetSpacing.xl),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                repeat(POSTERS) { index ->
                    PhoneCard(
                        artwork = rememberSampleArtwork(index),
                        contentDescription = "Poster $index",
                        onClick = {},
                        modifier = Modifier.testTag("poster:$index"),
                    )
                }
            }
        }
        ArtShadeSample()
    }
}

/** Key art with the phone's two shades and a line of text where the bottom shade is darkest. */
@Composable
internal fun ArtShadeSample(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(200.dp)) {
        Image(
            rememberSampleArtwork(1, width = 412, height = 200),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.fillMaxSize()
                .artShade(ShadeEdge.Top, ArtShades.PhoneTop)
                .artShade(ShadeEdge.Bottom, ArtShades.PhoneBottom)
        )
        BasicText(
            "Where the shade is darkest",
            modifier = Modifier.align(Alignment.BottomStart).padding(VelvetSpacing.xl),
            style = VelvetTheme.typography.facts,
        )
    }
}

/** The TV's buttons and pills; the first button takes focus in tests. Tags are `button:<name>`. */
@Composable
internal fun TvControlsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(VelvetSpacing.xl), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xl)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvButton(
                "Play",
                onClick = {},
                modifier = Modifier.testTag("button:play"),
                style = ButtonStyle.Primary,
                icon = VelvetGlyph.Play,
            )
            TvButton(
                "Watchlist",
                onClick = {},
                modifier = Modifier.testTag("button:watchlist"),
                icon = VelvetGlyph.Plus,
            )
            TvButton(
                "Resume S2 · E3",
                onClick = {},
                modifier = Modifier.testTag("button:resume"),
                style = ButtonStyle.Primary,
                icon = VelvetGlyph.Play,
                detail = "31 min left",
            )
            TvCircleIconButton(VelvetGlyph.Info, "Details", {}, Modifier.testTag("button:icon"))
            Box(
                Modifier.size(80.dp).background(VelvetColors.card, VelvetShapes.art),
                contentAlignment = Alignment.Center,
            ) {
                TvRoundButton(VelvetGlyph.Settings, "Settings", {}, Modifier.testTag("button:round"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
            TvPill("Watchlist", selected = true, onClick = {}, count = "12", modifier = Modifier.testTag("pill:on"))
            TvPill("Continue", selected = false, onClick = {}, count = "4", modifier = Modifier.testTag("pill:off"))
            TvPill("Watched", selected = false, onClick = {}, count = "38")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QualityBadge("4K")
            QualityBadge("Dolby Vision")
            FactChip("HEVC")
            FactChip("Plays here", decisive = true)
        }
    }
}

/**
 * Two rows of TV cards as a screen lays them out: posters, then 16:9 stills with captions, each a `TvCardRow` with a
 * heading. Tags are `poster:<n>` and `wide:<n>`; the row pins the focused card to its left edge.
 */
@Composable
internal fun TvCardsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = VelvetSpacing.xl)) {
        TvCardRow(count = TV_POSTERS, key = { it }, heading = { RowHeading("Popular Movies") }) { index ->
            TvCard(
                artwork = rememberSampleCardArtwork(index, CardKind.Poster),
                contentDescription = "Poster $index",
                onClick = {},
                modifier = Modifier.testTag("poster:$index"),
            )
        }
        TvCardRow(
            count = TV_WIDES,
            key = { it },
            kind = CardKind.Wide,
            heading = { RowHeading("Continue Watching") },
        ) { index ->
            TvCard(
                artwork = rememberSampleCardArtwork(index, CardKind.Wide, width = 480, height = 270),
                contentDescription = "Episode $index",
                onClick = {},
                modifier = Modifier.testTag("wide:$index"),
                kind = CardKind.Wide,
                label = { CardCaption("Severance", "S2 · E${index + FIRST_EPISODE} · 31 min left", card = this) },
            ) {
                StillProgress(SAMPLE_PROGRESS)
            }
        }
    }
}

private const val STILLS = 2
private const val FIRST_EPISODE = 3
private const val SAMPLE_PROGRESS = 0.42f
private const val POSTERS = 3
private const val TV_POSTERS = 7
private const val TV_WIDES = 4

/** A row's heading, aligned with its first card; the row itself keeps the gap below it. */
@Composable
internal fun RowHeading(text: String) {
    SectionHeader(text, Modifier.padding(start = VelvetSpacing.tvEdge))
}

private const val ICONS_PER_ROW = 12

/** Every icon as Velvet draws it: at rest above, active below. Tags are `icon:<name>:rest` and `icon:<name>:active`. */
@Composable
internal fun IconSheetSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(VelvetSpacing.lg), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        VelvetGlyph.entries.chunked(ICONS_PER_ROW).forEach { icons ->
            Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
                icons.forEach { icon -> Glyph(icon, active = false, tag = "icon:${icon.name}:rest") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
                icons.forEach { icon -> Glyph(icon, active = true, tag = "icon:${icon.name}:active") }
            }
        }
    }
}

@Composable
private fun Glyph(icon: VelvetGlyph, active: Boolean, tag: String) {
    VelvetIcon(icon, contentDescription = null, modifier = Modifier.size(24.dp).testTag(tag), active = active)
}
