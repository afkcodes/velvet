package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Phosphor draws on a 256 x 256 grid. */
private const val VIEWPORT = 256f

/** Intrinsic size of an icon; callers size it with a modifier. */
private val IntrinsicSize = 24.dp

/** Builds the vector for [icon] from generated SVG path data; the colour is applied at draw time. */
internal fun phosphorVector(icon: PhosphorIcon, pathsByName: Map<String, List<String>>): ImageVector {
    val paths = checkNotNull(pathsByName[icon.phosphorName]) { "No path data for ${icon.phosphorName}" }
    val builder =
        ImageVector.Builder(
            name = icon.phosphorName,
            defaultWidth = IntrinsicSize,
            defaultHeight = IntrinsicSize,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        )
    paths.forEach { builder.addPath(PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black)) }
    return builder.build()
}
