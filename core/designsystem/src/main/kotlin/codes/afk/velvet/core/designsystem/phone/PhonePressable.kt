package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/**
 * Anything on the phone that is tapped: a list row, a track in a picker, a chip. It is shaped like [shape], filled with
 * [color], sinks a little while pressed (the phone's only feedback, like its buttons) and reads as a button to a screen
 * reader. For a button with a label or an icon use [PhonePillButton] or [PhoneCircleIconButton].
 */
@Composable
public fun PhonePressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = VelvetShapes.group,
    color: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions)
    Box(
        modifier.pressScale(scale).clip(shape).background(color).tappable(interactions, onClick).semantics {
            role = Role.Button
        },
        content = content,
    )
}
