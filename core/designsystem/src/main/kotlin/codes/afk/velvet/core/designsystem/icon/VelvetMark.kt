package codes.afk.velvet.core.designsystem.icon

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

// The launcher's monochrome shape (app/src/main/res/drawable/ic_launcher_monochrome.xml): the beam and its point of
// light, on the launcher's 108 grid. The mark shows the part of the grid they stand in, 48 by 52 from (30, 26).
private const val BEAM = "M54,72L35,30H73Z"
private const val LIGHT = "M50.6,74a3.4,3.4 0,1 0,6.8 0a3.4,3.4 0,1 0,-6.8 0z"
private const val LEFT = 30f
private const val TOP = 26f
private const val WIDE = 48f
private const val TALL = 52f

private val MarkVector: ImageVector by
    lazy(LazyThreadSafetyMode.PUBLICATION) {
        ImageVector.Builder(
                name = "velvet-mark",
                defaultWidth = 24.dp * (WIDE / TALL),
                defaultHeight = 24.dp,
                viewportWidth = WIDE,
                viewportHeight = TALL,
            )
            .group(translationX = -LEFT, translationY = -TOP) {
                listOf(BEAM, LIGHT).forEach {
                    addPath(PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black))
                }
            }
            .build()
    }

/**
 * Velvet's mark, the launcher icon's beam and point of light, fitted into a [size] square (the Home top row's 28 dp)
 * and centred, in [tint]. [contentDescription] is the app's name where the mark stands for the brand.
 */
@Composable
public fun VelvetMark(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = VelvetColors.fg,
) {
    val filter = remember(tint) { ColorFilter.tint(tint) }
    Image(
        MarkVector,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
        colorFilter = filter,
    )
}
