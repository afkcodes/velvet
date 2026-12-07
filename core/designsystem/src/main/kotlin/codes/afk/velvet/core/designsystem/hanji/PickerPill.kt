package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The word as far in as a segment's, 4 dp to a 16 dp down glyph, which ends 3 dp nearer the end than a word would
// (the glyph's own margin).
private val GlyphGap = 4.dp
private val GlyphSize = 16.dp
private val GlyphMargin = 3.dp

/** What the picker's sheet is about, so a test can tell it is up. */
public const val PICKER_SHEET: String = "segments:picker"

/**
 * The sheet a [PickerPill] raises: its [title] ("Seasons", "Genres"), which the pill also says it chooses, and for each
 * option a word at the end of its row ([details], "8 episodes"), or none.
 */
@Immutable public data class PickerSheet(val title: String, val details: ImmutableList<String?>? = null)

/**
 * A choice of a few that is one pill (Hanji's parts: the segmented choice's capsule and words, a down glyph): the
 * [chosen] option's word and its down glyph after it ("Season 2 ⌄"). A tap raises the sheet with every option as a row
 * under the [sheet]'s title, its detail at the row's end and the tick on the chosen one; a row chooses ([onChoose]) and
 * lowers it. Raised from a sheet that is up (the player's episodes), it takes that sheet's place and gives it back.
 *
 * It is what a [SegmentedChoice] becomes where its segments do not fit, so it is drawn as tall as they are at [size]
 * and laid out 48 dp tall for a finger, as they are; it goes down as a control does.
 */
@Composable
public fun PickerPill(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    sheet: PickerSheet,
    modifier: Modifier = Modifier,
    size: SegmentsSize = SegmentsSize.Regular,
) {
    val host = LocalSheet.current
    val choose = rememberUpdatedState(onChoose)
    val label = options.getOrNull(chosen) ?: sheet.title
    val open =
        remember(host, options, chosen, sheet) {
            {
                val choices =
                    options
                        .mapIndexed { index, option ->
                            SheetChoice(
                                option,
                                onClick = { choose.value(index) },
                                selected = index == chosen,
                                value = sheet.details?.getOrNull(index),
                            )
                        }
                        .toImmutableList()
                host?.showOver(
                    SheetContent(
                        head = { SheetTitle(sheet.title) },
                        body = { SheetChoices(choices) },
                        tag = PICKER_SHEET,
                    )
                )
                Unit
            }
        }
    val colors = VelvetTheme.colors
    val measure = size.phone
    Row(
        modifier
            .pressable(
                open,
                scale = PressScale.CONTROL,
                role = Role.DropdownList,
                contentDescription = "${sheet.title}, $label",
            )
            .touchTarget()
            .height(measure.height)
            .pillFill(colors.surface, colors.line)
            .testTag("segments:picker")
            .padding(start = measure.padding, end = measure.padding - GlyphMargin),
        horizontalArrangement = Arrangement.spacedBy(GlyphGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            label,
            Modifier.weight(1f, fill = false),
            style = size.label(VelvetTheme.type),
            color = { colors.fg },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        VelvetIcon(VelvetGlyph.ChevronDown, null, Modifier.size(GlyphSize), tint = colors.fgDim)
    }
}
