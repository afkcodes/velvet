package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/**
 * A row on the phone that is tapped: a release in the stream list, a track in a picker. It is shaped like [shape] and
 * filled with [color], and does not move when pressed: it washes, as Uta's rows do ([rowPress]). [contentInset] is how
 * far in its content stands, so the wash stands 8 dp outside the content and inside the row. For a button with a label
 * or an icon use [PhoneButton] or [PhoneCircleIconButton].
 */
@Composable
public fun PhonePressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = VelvetShapes.group,
    color: Color = Color.Transparent,
    contentInset: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.clip(shape).background(color).rowPress(onClick, contentInset = contentInset), content = content)
}
