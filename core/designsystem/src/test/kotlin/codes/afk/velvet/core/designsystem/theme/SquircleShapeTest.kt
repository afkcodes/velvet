package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The squircle fills its box exactly, whatever its size, smoothing or radius. */
@RunWith(RobolectricTestRunner::class)
class SquircleShapeTest {
    private fun bounds(shape: SquircleShape, size: Size): Rect {
        val outline = shape.createOutline(size, LayoutDirection.Ltr, Density(1f))
        assertTrue("a squircle is a path", outline is Outline.Generic)
        return (outline as Outline.Generic).path.getBounds()
    }

    private fun assertFills(shape: SquircleShape, size: Size) {
        val b = bounds(shape, size)
        assertEquals(0f, b.left, TOLERANCE)
        assertEquals(0f, b.top, TOLERANCE)
        assertEquals(size.width, b.right, TOLERANCE)
        assertEquals(size.height, b.bottom, TOLERANCE)
    }

    @Test fun aButtonSquircleFillsItsBox() = assertFills(SquircleShape(16.dp), Size(302f, 52f))

    @Test fun aSquareSquircleFillsItsBox() = assertFills(SquircleShape(16.dp), Size(52f, 52f))

    @Test fun aRadiusLargerThanHalfTheBoxGivesWayAndStillFills() = assertFills(SquircleShape(40.dp), Size(60f, 32f))

    @Test
    fun noSmoothingIsAPlainRoundedCornerThatStillFills() =
        assertFills(SquircleShape(12.dp, smoothing = 0f), Size(120f, 40f))

    private companion object {
        const val TOLERANCE = 0.01f
    }
}
