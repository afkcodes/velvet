package codes.afk.velvet.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.abs
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TintSelectionTest {
    private val teal = Swatch(0x2FB5C4, population = 3_000)
    private val skin = Swatch(0xD9A07E, population = 20_000)
    private val orange = Swatch(0xFF8A00, population = 3_000)
    private val grey = Swatch(0x808080, population = 30_000)
    private val nearBlack = Swatch(0x101820, population = 40_000)

    private fun hueOf(tint: TitleTint): Float = hsvOf(rgbOf(tint.tint)).hue

    private fun rgbOf(color: Color): Int =
        (Math.round(color.red * 255) shl 16) or (Math.round(color.green * 255) shl 8) or Math.round(color.blue * 255)

    private fun hueDistance(a: Float, b: Float): Float = abs(((a - b + 540f) % 360f) - 180f)

    @Test
    fun `reads hue, saturation and value`() {
        val hsv = hsvOf(0x2FB5C4)
        assertEquals(186f, hsv.hue, 1f)
        assertEquals(0.76f, hsv.saturation, 0.01f)
        assertEquals(0.77f, hsv.value, 0.01f)
    }

    @Test
    fun `the most vivid swatch wins, not the biggest`() {
        val tint = chooseTint(listOf(skin, teal, grey))
        assertTrue("hue ${hueOf(tint)} should be teal", hueDistance(hueOf(tint), 186f) < 3f)
    }

    @Test
    fun `skin tones lose to a vivid colour that scores a little lower`() {
        // Without the penalty the peach would win; with it, the dull teal does.
        val dullTeal = Swatch(0x4F8A90, population = 2_000)
        assertTrue(scoreOf(dullTeal) < scoreOf(skin) / 0.45f)
        val tint = chooseTint(listOf(skin, dullTeal))
        assertTrue("hue ${hueOf(tint)} should be teal, not skin", hueDistance(hueOf(tint), 186f) < 10f)
    }

    @Test
    fun `a saturated orange is not skin`() {
        val tint = chooseTint(listOf(skin, orange))
        assertTrue("hue ${hueOf(tint)} should be orange", hueDistance(hueOf(tint), 32f) < 5f)
    }

    @Test
    fun `skin is still used when it is all the artwork has`() {
        val tint = chooseTint(listOf(skin, grey))
        assertNotEquals(TitleTint.Default, tint)
        assertTrue(hueDistance(hueOf(tint), hsvOf(skin.rgb).hue) < 3f)
    }

    @Test
    fun `a speck of colour does not win`() {
        val speck = Swatch(0x00FF40, population = 50)
        val tint = chooseTint(listOf(teal, speck, grey))
        assertTrue(hueDistance(hueOf(tint), 186f) < 3f)
    }

    @Test
    fun `greys and near blacks give the default`() {
        assertEquals(TitleTint.Default, chooseTint(listOf(grey, nearBlack)))
        assertEquals(TitleTint.Default, chooseTint(emptyList()))
    }

    @Test
    fun `every hue becomes an accent that dark ink can sit on, with a darker companion`() {
        for (hue in 0 until 360 step 10) {
            val vivid = Hsv(hue.toFloat(), 0.9f, 0.8f).toColor()
            val tint = chooseTint(listOf(Swatch(rgbOf(vivid), population = 1_000)))
            assertTrue(
                "hue $hue: ink on tint ${contrast(VelvetColors.ink, tint.tint)}",
                contrast(VelvetColors.ink, tint.tint) >= 4.5,
            )
            assertTrue("hue $hue: the companion is darker", luminance(tint.deep) < luminance(tint.tint))
        }
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double =
            value.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(text: Color, surface: Color): Double {
        val a = luminance(text.compositeOver(surface))
        val b = luminance(surface)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }
}
