package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.component.SheetDims
import codes.afk.velvet.core.designsystem.frost.Frost
import codes.afk.velvet.core.designsystem.frost.GlassRecipe
import kotlin.math.pow
import org.junit.Assert.assertEquals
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
    fun theSheetOverTheFilmKeepsEveryWordAtAaOverAnAllWhiteFrameDownToTheFirstRowOfAnUntitledSheet() {
        // The player's sheet frosts the film with the sheet's dim on it (`sheetDim`), as the mock's `.sheet` frosts its
        // `.scrim`, under its own stronger tint (`GlassStyle.SheetOverFilm`). The worst case is a frame that is all
        // white and the first row of an untitled sheet (More): its top stands 21 dp under the glass's (8 over the grab,
        // the grab's 5, 8 under it), on a glass 323 dp tall in the POCO's landscape (295 shown, 28 under the screen),
        // where the sheen is still near its brightest.
        val recipe = Frost.SheetOverFilmGlass
        val dimmed = SheetDims.Dim.copy(alpha = SheetDims.DIM).compositeOver(Color.White)
        val glass = recipe.tint.compositeOver(dimmed)
        val firstRow = sheenAt(recipe, FIRST_ROW_DP / OVER_FILM_GLASS_DP).compositeOver(glass)
        val top = recipe.sheen.first().second.compositeOver(glass)
        assertContrast(BODY, VelvetColors.fg, top, "a sheet's title over a white film")
        assertContrast(BODY, VelvetColors.fg, firstRow, "a sheet's first row over a white film")
        assertContrast(BODY, VelvetColors.fg2, firstRow, "its secondary words over a white film")
        assertContrast(BODY, VelvetColors.fg3, firstRow, "its value or meaning over a white film")
    }

    @Test
    fun theAppsOwnSheetsKeepTheMocksTintAndPassOverTheDarkPages() {
        assertEquals(.74f, Frost.SheetGlass.tint.alpha, .005f)
        val glass = Frost.SheetGlass.tint.compositeOver(VelvetColors.page)
        val top = Frost.SheetGlass.sheen.first().second.compositeOver(glass)
        assertContrast(BODY, VelvetColors.fg3, top, "a sheet's quietest words over the page")
    }

    /** The recipe's sheen at [fraction] of the glass's height, between the stops it stands between. */
    private fun sheenAt(recipe: GlassRecipe, fraction: Float): Color {
        val stops = recipe.sheen
        val after = stops.indexOfFirst { it.first >= fraction }.coerceAtLeast(1)
        val (from, a) = stops[after - 1]
        val (to, b) = stops[after]
        return lerp(a, b, ((fraction - from) / (to - from)).coerceIn(0f, 1f))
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

        /** The top of an untitled sheet's first row, under its glass's top. */
        const val FIRST_ROW_DP = 21f

        /** The sheet's glass over the film in the POCO's landscape: 295 dp shown, 28 of its foot under the screen. */
        const val OVER_FILM_GLASS_DP = 323f

        /** A sheet's glass (`GlassStyle.Sheet`): `#161619` at 74 %. */
        val SheetGlass = Color(0xFF161619).copy(alpha = 0.74f)
    }
}
