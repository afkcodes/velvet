package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.component.SheetDims
import codes.afk.velvet.core.designsystem.frost.Frost
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG 2 contrast for every text-on-surface pair Marquee uses: 4.5:1 for body text, 3:1 for large text and icons. Text
 * over artwork is checked at the darkest point of the shade it sits on, over the lightest possible picture (white).
 */
class ContrastTest {
    private val surfaces = mapOf("page" to VelvetColors.page, "card" to VelvetColors.card)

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
    fun bodyTextPassesOnThePageAndOnCards() {
        for ((surfaceName, surface) in surfaces) {
            assertContrast(BODY, VelvetColors.fg, surface, "fg on $surfaceName")
            assertContrast(BODY, VelvetColors.fg2, surface, "fg2 on $surfaceName")
        }
    }

    @Test
    fun tertiaryTextPassesAsBodyTextOnThePageAndOnCards() {
        // fg3 carries small text (eyebrows, hints, inactive navigation labels), so it is held to the body-text bar.
        for ((surfaceName, surface) in surfaces) {
            assertContrast(BODY, VelvetColors.fg3, surface, "fg3 on $surfaceName")
        }
    }

    @Test
    fun statusColoursPassAsTextOnThePageAndOnCards() {
        for ((surfaceName, surface) in surfaces) {
            assertContrast(BODY, VelvetColors.ok, surface, "ok on $surfaceName")
            assertContrast(BODY, VelvetColors.warn, surface, "warn on $surfaceName")
        }
    }

    @Test
    fun thePrimaryButtonIsPageColourOnWhiteWithItsSecondLine() {
        assertContrast(BODY, VelvetColors.onAction, VelvetColors.action, "label on the primary button")
        assertContrast(BODY, VelvetColors.onAction.copy(alpha = DETAIL_ALPHA), VelvetColors.action, "its second line")
    }

    @Test
    fun secondaryButtonsAndPillsPassOnThePageAndOnCards() {
        for ((surfaceName, surface) in surfaces) {
            val secondary = VelvetColors.secondary.compositeOver(surface)
            assertContrast(BODY, VelvetColors.fg, secondary, "secondary button on $surfaceName")
            assertContrast(
                BODY,
                VelvetColors.fg.copy(alpha = DETAIL_ALPHA),
                secondary,
                "its second line on $surfaceName",
            )
            assertContrast(BODY, VelvetColors.fg2, VelvetColors.pill.compositeOver(surface), "pill on $surfaceName")
            assertContrast(BODY, VelvetColors.fg2, VelvetColors.pill.compositeOver(surface), "chip on $surfaceName")
        }
        assertContrast(BODY, VelvetColors.onAction, VelvetColors.action, "selected pill and decisive chip")
    }

    @Test
    fun qualityBadgesPassOnThePage() {
        assertContrast(BODY, VelvetColors.fg2, VelvetColors.page, "badge text on the page")
        assertContrast(LARGE, VelvetColors.badgeLine, VelvetColors.page, "badge outline on the page")
    }

    @Test
    fun textOverTheDarkestPointOfEveryShadeIsReadableOverWhiteArt() {
        val shades =
            mapOf(
                "phone top" to ArtShades.PhoneTop,
                "phone bottom" to ArtShades.PhoneBottom,
                "TV left" to ArtShades.TvLeft,
                "TV bottom" to ArtShades.TvBottom,
                "TV top" to ArtShades.TvTop,
            )
        for ((name, stops) in shades) {
            val darkest: ShadeStop = stops.maxBy { it.alpha }
            val under = VelvetColors.page.copy(alpha = darkest.alpha).compositeOver(Color.White)
            // The top shades only reach 60 %: status-bar icons and the brand are large, so 3:1 is their bar.
            val bar = if (darkest.alpha >= TEXT_SHADE_ALPHA) BODY else LARGE
            assertContrast(bar, VelvetColors.fg, under, "fg at the darkest point of the $name shade")
            if (bar == BODY)
                assertContrast(BODY, VelvetColors.fg2, under, "fg2 at the darkest point of the $name shade")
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
    fun segmentsWordsPassOnTheirCapsuleOverThePageAndOnASheet() {
        // The capsule over the page at its darkest stand-in (the solid glass) and on a sheet's glass over Ink: the
        // words
        // at rest, the chosen one's, and the counts after both (tertiary at rest, secondary on the chosen one).
        val sheet = SheetGlass.compositeOver(VelvetColors.page)
        val capsules =
            mapOf(
                "over the page" to (VelvetColors.card to VelvetColors.chromeOn),
                "on a sheet" to (VelvetColors.chromeInlay.compositeOver(sheet) to VelvetColors.chromeOnGlass),
            )
        for ((where, surfaces) in capsules) {
            val (capsule, lit) = surfaces
            val chosen = lit.compositeOver(capsule)
            assertContrast(BODY, VelvetColors.chrome2, capsule, "a segment's words $where")
            assertContrast(BODY, VelvetColors.fg3, capsule, "a segment's count $where")
            assertContrast(BODY, VelvetColors.chrome, chosen, "the chosen segment's words $where")
            assertContrast(BODY, VelvetColors.fg2, chosen, "the chosen segment's count $where")
        }
    }

    @Test
    fun aSheetsWordsPassOverAWhiteFilmWhenItsGlassFrostsTheDimUnderIt() {
        // The player's sheet frosts the film with the sheet's dim on it (`sheetDim`), as the mock's `.sheet` frosts its
        // `.scrim`. Over a white frame, the brightest a film has: the title on the glass's brightest sheen at its top,
        // and every word role where the rows stand, under the sheen's fall to a third of the sheet's height.
        val dimmed = SheetDims.Dim.copy(alpha = SheetDims.DIM).compositeOver(Color.White)
        val glass = Frost.SheetGlass.tint.compositeOver(dimmed)
        val top = Frost.SheetGlass.sheen.first().second.compositeOver(glass)
        val rows = Frost.SheetGlass.sheen[1].second.compositeOver(glass)
        assertContrast(BODY, VelvetColors.fg, top, "a sheet's title over a white film")
        assertContrast(BODY, VelvetColors.fg, rows, "a sheet's choice over a white film")
        assertContrast(BODY, VelvetColors.fg2, rows, "a sheet's secondary words over a white film")
        assertContrast(BODY, VelvetColors.fg3, rows, "a sheet's value or meaning over a white film")
    }

    private fun Color.dimmed(brightness: Float = DIMMED): Color =
        Color(red * brightness, green * brightness, blue * brightness, alpha)

    private companion object {
        const val BODY = 4.5
        const val LARGE = 3.0
        const val DETAIL_ALPHA = 0.7f
        const val TEXT_SHADE_ALPHA = 0.9f
        const val DIMMED = 0.42f
        const val LOUPE_DIMMED = 0.62f
        const val DEPTH_DIMMED = 0.70f

        /** A sheet's glass (`GlassStyle.Sheet`): `#161619` at 74 %. */
        val SheetGlass = Color(0xFF161619).copy(alpha = 0.74f)
    }
}
