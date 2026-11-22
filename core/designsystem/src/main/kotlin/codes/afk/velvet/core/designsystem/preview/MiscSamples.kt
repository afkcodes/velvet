package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.fog.FogGlassRenderer
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A hero as the TV draws it: backdrop artwork, and fog glass over the left of it under the title and plot. [liveBlur]
 * chooses the technique (live blur, or the downscaled copy of Android 11 and below).
 */
@Composable
internal fun FogSample(liveBlur: Boolean, fogSize: DpSize, inset: Dp, modifier: Modifier = Modifier) {
    val backdrop = rememberSampleArtwork(index = 1, width = 960, height = 540)
    Box(modifier.fillMaxSize()) {
        Image(backdrop, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        FogGlassRenderer(
            artwork = backdrop,
            modifier = Modifier.size(fogSize).testTag("fog"),
            blur = 15.dp,
            alignment = Alignment.Center,
            liveBlur = liveBlur,
        ) {
            Column(
                Modifier.padding(start = inset, top = inset),
                verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                BasicText("Dexter", style = VelvetTheme.typography.displayLarge)
                BasicText("2025  ·  Series  ·  Crime, Drama", style = VelvetTheme.typography.body)
                BasicText(
                    "A forensic expert who hunts the killers the system lets go.",
                    modifier = Modifier.width(fogSize.width - inset * 2),
                    style = VelvetTheme.typography.body,
                )
            }
        }
    }
}

private const val ICONS_PER_ROW = 12

/** Every icon in both weights: outline above, fill below. Tags are `icon:<name>:outline` and `icon:<name>:fill`. */
@Composable
internal fun IconSheetSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(VelvetSpacing.lg), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        PhosphorIcon.entries.chunked(ICONS_PER_ROW).forEach { icons ->
            Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
                icons.forEach { icon -> Glyph(icon, active = false, tag = "icon:${icon.name}:outline") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
                icons.forEach { icon -> Glyph(icon, active = true, tag = "icon:${icon.name}:fill") }
            }
        }
    }
}

@Composable
private fun Glyph(icon: PhosphorIcon, active: Boolean, tag: String) {
    VelvetIcon(icon, contentDescription = null, modifier = Modifier.size(24.dp).testTag(tag), active = active)
}
