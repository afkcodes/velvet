package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// The mock's `.shead`: 12 under the grab, 20 in at the start and 14 at the end; the close button a 36 dp circle.
private val HeadingTop = 12.dp
private val HeadingStart = 20.dp
private val HeadingEnd = 14.dp
private val LineGap = 3.dp
private val CloseSize = 36.dp
private val CloseGlyph = 20.dp

/**
 * A sheet's heading for a list (the sources): its [title] set as a section's, a [line] under it ("Dune: Part Two · 6
 * found"), and a round close button, labelled [closeLabel] for a screen reader, that lowers the sheet.
 */
@Composable
public fun SheetHeading(title: String, closeLabel: String, modifier: Modifier = Modifier, line: String? = null) {
    val sheet = LocalSheet.current
    val type = VelvetTheme.typography
    Row(modifier.fillMaxWidth().padding(start = HeadingStart, end = HeadingEnd, top = HeadingTop)) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = type.sectionTitle, maxLines = 1)
            line?.let {
                BasicText(
                    it,
                    Modifier.padding(top = LineGap).testTag("sheet:line"),
                    style = type.sheetSubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier.pressable({ sheet?.dismiss() }, contentDescription = closeLabel)
                .size(CloseSize)
                .background(VelvetColors.line, VelvetShapes.circle)
                .testTag("sheet:close"),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(VelvetGlyph.Close, null, Modifier.size(CloseGlyph), tint = VelvetColors.chrome)
        }
    }
}
