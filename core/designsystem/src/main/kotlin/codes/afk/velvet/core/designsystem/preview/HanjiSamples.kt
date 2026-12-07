package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.ProvideTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.hanji.AccentPicker
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PageDots
import codes.afk.velvet.core.designsystem.hanji.PaperChoiceCard
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.hanji.QualityTag
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.hanji.SeekBar
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.hanji.TvAccentPicker
import codes.afk.velvet.core.designsystem.hanji.TvCircleButton
import codes.afk.velvet.core.designsystem.hanji.TvPaperChoiceCard
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.hanji.TvSegmentedChoice
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.persistentListOf

/** The mock's hero colour for "You Can See Everything" (`.th { --tint }`): rust. */
internal val SampleTint = Color(0xFF9E482E)

/** The samples' progress, playhead, buffer and hero page: the mocks' own. */
private const val WATCHED = 0.42f
private const val PLAYED = 0.586f
private const val BUFFERED = 0.66f
private const val HERO_PAGE = 2f

private val Seasons = persistentListOf("Season 1", "Specials")
private val Resolutions = persistentListOf("All 6", "4K 3", "1080p 2", "720p 1")
private val Chapters = persistentListOf(.07f, .16f, .24f, .34f, .43f, .51f, .62f, .70f, .79f, .86f, .94f)
private val Papers = listOf(Paper.Ink to "Black · default", Paper.Charcoal to "Soft black", Paper.Paper to "Warm white")

/** A stage of made-up art [height] tall, with [content] over it, dark on every paper. */
@Composable
private fun Stage(height: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    StageTheme {
        Box(modifier.fillMaxWidth().height(height)) {
            Image(
                rememberSampleArtwork(0, width = 640, height = 360),
                null,
                Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            content()
        }
    }
}

/** Hanji's parts on the phone: section header, buttons, tags, status, choice, progress, the player's bar. */
@Composable
internal fun HanjiPhoneSample(modifier: Modifier = Modifier) {
    var season by remember { mutableIntStateOf(0) }
    Column(modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Stage(220.dp) {
            Column(
                Modifier.padding(20.dp).align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("4K", "Dolby Vision", "Atmos").forEach { QualityTag(it, ink = VelvetTheme.colors.onScrim) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Play", {}, Modifier.weight(1f), ButtonKind.Primary, ButtonSize.Large, VelvetGlyph.Play)
                    CircleButton(VelvetGlyph.Plus, "Add to My List", {}, diameter = 52.dp, glyph = 24.dp)
                    CircleButton(VelvetGlyph.Info, "Details", {}, diameter = 52.dp, glyph = 24.dp)
                }
                PageDots(count = 5, position = { HERO_PAGE }, Modifier.align(Alignment.CenterHorizontally))
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionHeader("Continue watching", count = "4", action = "See all")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Resume", {}, kind = ButtonKind.Primary, icon = VelvetGlyph.Play, value = "S1 · E4")
                PillButton("Trailer", {}, icon = VelvetGlyph.Trailer)
                PillButton("Small", {}, size = ButtonSize.Small)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Ready", Status.Ready)
                StatusPill("Downloads first", Status.Waiting)
                StatusPill("Not the real episode", Status.Warning)
            }
            SegmentedChoice(Seasons, season, { season = it })
            ProgressBar({ WATCHED }, Modifier.width(220.dp))
        }
        Stage(72.dp) {
            SeekBar(
                { PLAYED },
                { BUFFERED },
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 20.dp),
                Chapters,
            )
        }
    }
}

/** Settings › Appearance's parts on the phone: the three papers and the accents. */
@Composable
internal fun HanjiPhoneAppearanceSample(modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    var paper by remember { mutableStateOf(colors.paper) }
    var accent by remember { mutableStateOf(colors.accentChoice) }
    val picture = rememberSampleArtwork(1, 320, 180)
    val tiles =
        persistentListOf(
            rememberSampleArtwork(0, 60, 40),
            rememberSampleArtwork(2, 60, 40),
            rememberSampleArtwork(1, 60, 40),
        )
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        // The cards stand as tall as the tallest, as the mock's grid does.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Papers.forEach { (each, detail) ->
                PaperChoiceCard(
                    each,
                    each.name,
                    detail,
                    chosen = each == paper,
                    onChoose = { paper = each },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    picture = picture,
                    tiles = tiles,
                )
            }
        }
        AccentPicker(accent, { accent = it }, label = { it.name })
    }
}

/** Hanji's parts on TV: buttons on a stage that knows its title's colour, and on the page, segments, marks. */
@Composable
internal fun HanjiTvSample(modifier: Modifier = Modifier) {
    var season by remember { mutableIntStateOf(0) }
    var resolution by remember { mutableIntStateOf(0) }
    val tint = remember { TitleTint.of(SampleTint) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Stage(200.dp) {
            ProvideTitleTint(tint) {
                Row(
                    Modifier.align(Alignment.BottomStart).padding(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvPillButton("Play", {}, Modifier.testTag("button:play"), ButtonKind.Over, VelvetGlyph.Play)
                    TvPillButton(
                        "Resume",
                        {},
                        Modifier.testTag("button:resume"),
                        ButtonKind.Primary,
                        VelvetGlyph.Play,
                        "S1 · E4",
                    )
                    TvCircleButton(VelvetGlyph.Plus, "Add to My List", {}, Modifier.testTag("button:add"))
                    TvCircleButton(
                        VelvetGlyph.Pause,
                        "Pause",
                        {},
                        Modifier.testTag("button:pause"),
                        diameter = 52.dp,
                        glyph = 24.dp,
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 48.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // A section's head stands across its row, as `.vv-sec` does; the controls go under it.
            SectionHeader("Continue watching", count = "4")
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                TvSegmentedChoice(Seasons, season, { season = it }, Modifier.testTag("seasons"))
                TvPillButton("Settings", {}, Modifier.testTag("button:plain"), icon = VelvetGlyph.Settings)
            }
            TvSegmentedChoice(Resolutions, resolution, { resolution = it }, Modifier.testTag("resolutions"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("4K", "HDR10", "5.1").forEach { QualityTag(it) }
                StatusPill("Ready", Status.Ready)
                StatusPill("Downloads first", Status.Waiting)
                StatusPill("Not the real episode", Status.Warning)
            }
            ProgressBar({ WATCHED }, Modifier.width(120.dp))
        }
    }
}

/** Settings › Appearance on TV (the TV Appearance mock): the papers in a row and the accents' D-pad grid. */
@Composable
internal fun HanjiTvAppearanceSample(modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    var paper by remember { mutableStateOf(colors.paper) }
    var accent by remember { mutableStateOf(colors.accentChoice) }
    val picture = rememberSampleArtwork(1, 320, 180)
    val tiles =
        persistentListOf(
            rememberSampleArtwork(0, 60, 40),
            rememberSampleArtwork(2, 60, 40),
            rememberSampleArtwork(1, 60, 40),
            rememberSampleArtwork(0, 60, 40),
        )
    Column(
        modifier.padding(start = 300.dp, end = 48.dp, top = 92.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Papers.forEach { (each, detail) ->
                TvPaperChoiceCard(
                    each,
                    each.name,
                    detail,
                    chosen = each == paper,
                    onChoose = { paper = each },
                    modifier = Modifier.weight(1f).testTag("paper:${each.name}"),
                    picture = picture,
                    tiles = tiles,
                )
            }
        }
        TvAccentPicker(accent, { accent = it }, label = { it.name })
    }
}
