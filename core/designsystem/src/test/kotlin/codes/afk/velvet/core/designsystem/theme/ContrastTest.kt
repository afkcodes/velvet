package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.phoneButtonColors
import codes.afk.velvet.core.designsystem.component.tvButtonColors
import codes.afk.velvet.core.designsystem.preview.SampleTints
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG 2 contrast for every text-on-surface pair the design uses, the dimmed states included: 4.5:1 for body text, 3:1
 * for large text and icons.
 */
class ContrastTest {
    private val surfaces =
        mapOf(
            "ground" to VelvetColors.ground,
            "s1" to VelvetColors.s1,
            "s2" to VelvetColors.s2,
            "s3" to VelvetColors.s3,
            "s4" to VelvetColors.s4,
        )

    private val bodyText = mapOf("fg" to VelvetColors.fg, "fg2" to VelvetColors.fg2, "fg3" to VelvetColors.fg3)

    private val statusText =
        mapOf("ready" to VelvetColors.ready, "warn" to VelvetColors.warn, "bad" to VelvetColors.bad)

    /** Relative luminance (WCAG 2.x) of an opaque colour. */
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double =
            value.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    /** Contrast of [text] (which may be translucent) drawn over the opaque [surface]. */
    private fun contrast(text: Color, surface: Color): Double {
        val a = luminance(text.compositeOver(surface))
        val b = luminance(surface)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun assertContrast(minimum: Double, text: Color, surface: Color, what: String) {
        val ratio = contrast(text, surface)
        assertTrue("$what is $ratio:1, needs $minimum:1", ratio >= minimum)
    }

    @Test
    fun bodyTextPassesOnEverySurface() {
        for ((textName, text) in bodyText) {
            for ((surfaceName, surface) in surfaces) assertContrast(BODY, text, surface, "$textName on $surfaceName")
        }
    }

    @Test
    fun statusColoursPassAsTextOnEverySurface() {
        for ((textName, text) in statusText) {
            for ((surfaceName, surface) in surfaces) assertContrast(BODY, text, surface, "$textName on $surfaceName")
        }
    }

    @Test
    fun textUnderADimmedCardPassesAtEightyTwoPercent() {
        // Labels sit under the card, not on it: they are never dimmed to 42%, only to 82% opacity.
        for ((textName, text) in bodyText) {
            for ((surfaceName, surface) in surfaces) {
                assertContrast(
                    BODY,
                    text.copy(alpha = text.alpha * LABEL_ALPHA),
                    surface,
                    "$textName at 82% on $surfaceName",
                )
            }
        }
    }

    @Test
    fun contentOnADimmedCardPassesAsLargeTextAndIcons() {
        // Everything inside a card (logo, progress, large text) is filtered to 42% brightness along with the artwork.
        for ((surfaceName, surface) in surfaces) {
            assertContrast(LARGE, VelvetColors.fg.dimmed(), surface.dimmed(), "fg on $surfaceName, both at 42%")
        }
    }

    @Test
    fun contentOnACardDimmedByLoupeAndDepthPassesAsLargeTextAndIcons() {
        // Loupe keeps 62% of a card's brightness beyond the neighbours, Depth 70% on every other card.
        for (brightness in listOf(LOUPE_DIMMED, DEPTH_DIMMED)) {
            for ((surfaceName, surface) in surfaces) {
                assertContrast(
                    LARGE,
                    VelvetColors.fg.dimmed(brightness),
                    surface.dimmed(brightness),
                    "fg on $surfaceName, both at ${(brightness * 100).toInt()}%",
                )
            }
        }
    }

    @Test
    fun textUnderACardIsNotDimmedByLoupeOrDepth() {
        // Their labels sit under the card and keep full opacity, so the plain body-text pairs apply.
        for ((textName, text) in bodyText) {
            for ((surfaceName, surface) in surfaces) assertContrast(BODY, text, surface, "$textName on $surfaceName")
        }
    }

    @Test
    fun theFocusedSecondaryButtonIsInkOnWhite() {
        assertContrast(BODY, VelvetColors.ground, VelvetColors.fg, "ground on fg")
    }

    @Test
    fun secondaryButtonsPassAtRestAndFocusedOnTvAndPhone() {
        for (colors in
            listOf(
                tvButtonColors(ButtonStyle.Secondary, Color.Black),
                phoneButtonColors(ButtonStyle.Secondary, Color.Black),
            )) {
            assertContrast(
                BODY,
                colors.content,
                colors.container.compositeOver(VelvetColors.ground),
                "secondary at rest",
            )
            assertContrast(BODY, colors.focusedContent, colors.focusedContainer, "secondary focused")
        }
    }

    /**
     * On TV a button label is 25 px at 1080p, which is large text by the rule the prototype's verifier uses (24 px or
     * more), so the dimmed resting primary only has to keep 3:1; the focused one and the phone's keep 4.5:1.
     */
    @Test
    fun primaryButtonsPassForEveryTitleTintAtRestAndFocused() {
        for (tint in SampleTints.map { it.tint } + TitleTint.Default.tint) {
            val tv = tvButtonColors(ButtonStyle.Primary, tint)
            val tvDetail = tv.content.copy(alpha = DETAIL_ALPHA)
            assertContrast(LARGE, tv.content, tv.container, "ink on the resting TV tint $tint")
            assertContrast(LARGE, tvDetail, tv.container, "button detail on the resting TV tint $tint")
            assertContrast(BODY, tv.focusedContent, tv.focusedContainer, "ink on the focused TV tint $tint")
            val phone = phoneButtonColors(ButtonStyle.Primary, tint)
            assertContrast(BODY, phone.content, phone.container, "ink on the phone tint $tint")
            assertContrast(
                BODY,
                phone.content.copy(alpha = DETAIL_ALPHA),
                phone.container,
                "detail on the phone tint $tint",
            )
        }
    }

    private fun Color.dimmed(brightness: Float = DIMMED): Color =
        Color(red * brightness, green * brightness, blue * brightness, alpha)

    private companion object {
        const val BODY = 4.5
        const val LARGE = 3.0
        const val LABEL_ALPHA = 0.82f
        const val DETAIL_ALPHA = 0.8f
        const val DIMMED = 0.42f
        const val LOUPE_DIMMED = 0.62f
        const val DEPTH_DIMMED = 0.70f
    }
}
