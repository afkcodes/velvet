package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The `.chip` capsule turned round, its glyph after the words as the Library's `.sortbtn` has it: 14 dp before the
// words, 4 dp to a 16 dp down glyph, 11 dp after it.
private val PillStart = 14.dp
private val PillGap = 4.dp
private val PillGlyph = 16.dp
private val PillEnd = 11.dp

/**
 * The choice of [GlassSegments] where its segments do not fit: one capsule of the same glass (frost on the page, the
 * quiet fill on glass), 36 dp tall, with the chosen one's label and a down line glyph ("Season 2 ⌄", "All genres ⌄"). A
 * tap raises the sheet with every choice as a row under [title] (its count or detail at the row's end, the tick on the
 * chosen one); choosing one lowers it and chooses. Raised from a sheet that is up (the sources), it takes that sheet's
 * place and gives it back. It goes down as glass buttons do.
 */
@Composable
internal fun PickerPill(
    segments: ImmutableList<Segment>,
    chosen: Int,
    onSelect: (String) -> Unit,
    surface: SegmentsSurface,
    title: String,
) {
    val sheet = LocalSheet.current
    val choose = rememberUpdatedState(onSelect)
    val label = segments.getOrNull(chosen)?.label ?: title
    val open =
        remember(sheet, segments, chosen, title) {
            {
                val choices =
                    segments
                        .mapIndexed { index, segment ->
                            SheetChoice(
                                segment.label,
                                onClick = { choose.value(segment.key) },
                                selected = index == chosen,
                                value = segment.detail ?: segment.count?.toString(),
                            )
                        }
                        .toImmutableList()
                sheet?.showOver(
                    SheetContent(head = { SheetTitle(title) }, body = { SheetChoices(choices) }, tag = PICKER_SHEET)
                )
                Unit
            }
        }
    val type = VelvetTheme.typography.segment
    Row(
        Modifier.pressable(
                open,
                scale = PressScale.CONTROL,
                role = Role.DropdownList,
                contentDescription = "$title, $label",
            )
            .heightIn(min = SegmentSizes.Capsule)
            .segmentsCapsule(surface)
            .padding(start = PillStart, end = PillEnd)
            .testTag("segments:picker"),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            label,
            Modifier.weight(1f, fill = false),
            style = type.copy(color = VelvetColors.chrome, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        VelvetIcon(VelvetGlyph.ChevronDown, null, Modifier.size(PillGlyph), tint = VelvetColors.chrome2)
    }
}

/** What the picker's sheet is about, so a test can tell it is up. */
public const val PICKER_SHEET: String = "segments:picker"
