package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.component.SheetDims
import codes.afk.velvet.core.designsystem.component.container
import codes.afk.velvet.core.designsystem.component.content
import codes.afk.velvet.core.designsystem.frost.Frost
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
    fun aButtonOverVideoHoldsItsWordsAndItsEdgeOverAWhiteFrameOnItsFillAlone() {
        val fill = ButtonStyle.OverVideo.container().compositeOver(Color.White)
        assertContrast(BODY, ButtonStyle.OverVideo.content(), fill, "words on a button over a white frame")
        assertContrast(LARGE, fill, Color.White, "a button's edge against a white frame")
        // Over a dark frame it is the secondary button it stands for.
        val overInk = ButtonStyle.OverVideo.container().compositeOver(VelvetColors.page)
        assertContrast(BODY, VelvetColors.fg, overInk, "words on a button over a dark frame")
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
    fun theFilmsFrostIsTheLowestTintThatKeepsEveryWordAtAaAndTheFilmIsDimmedAsAPageUnderAPush() {
        // The owner's "real frost, not a grey slab" (2026-11-28): the panel's quiet words are secondary, which lets the
        // tint come down from .82 to .77, the least that holds every word below at 4.5:1 over a white frame.
        assertEquals(.77f, Frost.SheetOverFilmGlass.tint.alpha, .005f)
        assertEquals(.26f, SheetDims.FILM_DIM, .001f)
        // A step lower and the segment's words not chosen, which set it, fall under AA.
        val lower = Frost.SheetOverFilmGlass.tint.copy(alpha = .75f)
        val glass = filmGlass(Color.White, TOP_SHEEN, lower)
        assertTrue(contrast(VelvetColors.fg2, VelvetColors.chromeInlay.compositeOver(glass)) < BODY)
    }

    @Test
    fun everyWordOnThePlayersSheetOverTheFilmPassesAtTheGlasssBrightestOverAWhiteFrameAndATypicalOne() {
        // The worst place: the glass's top, under the sheen's brightest, over a frame that is all white, dimmed under
        // the sheet (`sheetDim`) and frosted (blur and saturation leave white white). A typical frame passes with room.
        val type = VelvetTypography(FormFactor.Phone)
        val player = type.player
        // The sheet's quiet ink over the film (`SheetInk.quiet`, `SheetInk.segmentRest`): secondary.
        val quiet = VelvetColors.fg2
        for ((name, frame) in mapOf("a white frame" to Color.White, "a typical frame" to TypicalFrame)) {
            val glass = filmGlass(frame, TOP_SHEEN)
            val words =
                mapOf(
                    "the panel's name (sectionTitle)" to type.sectionTitle.color,
                    "a row's words (sheetAction)" to type.sheetAction.color,
                    "a delay's value (sheetHeadTitle)" to type.sheetHeadTitle.color,
                    "a row's value (sheetValue)" to quiet,
                    "a choice's meaning, a switch's line (rowDetail)" to quiet,
                    "a title's line, why the switches can't act (sheetExplainer)" to quiet,
                    "a switch that can't act (sheetAction, quiet)" to quiet,
                    "a list's name (eyebrow)" to type.eyebrow.color,
                    "a release's badge (badge)" to type.badge.color,
                    "an episode's title (episodeTitle)" to player.episodeTitle.color,
                    "an episode's number (episodeNumber)" to quiet,
                    "an episode's length (episodeMeta)" to quiet,
                    "a fact's name (statName)" to quiet,
                    "a fact (statValue)" to player.statValue.color,
                )
            for ((what, ink) in words) assertContrast(BODY, ink, glass, "$what over $name")
            val inlay = VelvetColors.chromeInlay.compositeOver(glass)
            assertContrast(BODY, quiet, inlay, "a season not chosen over $name")
            assertContrast(BODY, VelvetColors.chrome, VelvetColors.chromeOnGlass.compositeOver(inlay), "the chosen")
            assertContrast(BODY, quiet, inlay, "a resolution's count over $name")
            val lit = VelvetColors.chromeOnGlass.compositeOver(inlay)
            assertContrast(BODY, VelvetColors.fg, lit, "the chosen one's count over $name")
            val playing = VelvetColors.chrome.copy(alpha = PLAYING_ROW).compositeOver(glass)
            assertContrast(BODY, player.episodeMetaOn.color, playing, "the episode playing's line over $name")
            assertContrast(BODY, VelvetColors.fg, playing, "its number and title over $name")
            // Glyphs, at 3:1: a row's, the seasons' picker's, the way back's on its circle.
            assertContrast(LARGE, VelvetColors.fg2, glass, "a row's glyph over $name")
            assertContrast(LARGE, VelvetColors.chrome2, inlay, "the picker's glyph over $name")
            assertContrast(LARGE, VelvetColors.chrome, VelvetColors.line.compositeOver(glass), "the way back")
        }
    }

    @Test
    fun everyWordOfThePlayersSourcesPassesOverAWhiteFrameAndATypicalOne() {
        val type = VelvetTypography(FormFactor.Phone)
        // Their quiet words (a file's name, a size's unit, what is after the status): `SheetInk.quiet`, secondary.
        val quiet = VelvetColors.fg2
        for ((name, frame) in mapOf("a white frame" to Color.White, "a typical frame" to TypicalFrame)) {
            val glass = filmGlass(frame, TOP_SHEEN)
            assertContrast(BODY, quiet, glass, "a release's quiet words over $name")
            assertContrast(BODY, type.sourceStatus.color, glass, "what a release is said to be over $name")
            assertContrast(BODY, type.sourceSize.color, glass, "its size over $name")
            assertContrast(LARGE, VelvetColors.warn, glass, "the stall's glyph over $name")
            assertContrast(LARGE, VelvetColors.fg2, glass, "a clip's glyph over $name")
            // The card of the one playing is under the head and the filters, where the sheen has gone down.
            val card = VelvetColors.lift.compositeOver(filmGlass(frame, CARD_SHEEN))
            assertContrast(BODY, quiet, card, "the quiet words in the card over $name")
            assertContrast(BODY, type.smallEyebrow.color, card, "'Playing now' over $name")
            assertContrast(BODY, type.badge.color, card, "a badge in the card over $name")
            assertContrast(LARGE, VelvetColors.chrome, card, "the tick over $name")
        }
    }

    @Test
    fun theAppsOwnSheetsKeepTheMocksTintAndPassOverTheDarkPages() {
        assertEquals(.74f, Frost.SheetGlass.tint.alpha, .005f)
        val glass = Frost.SheetGlass.tint.compositeOver(VelvetColors.page)
        val top = Frost.SheetGlass.sheen.first().second.compositeOver(glass)
        assertContrast(BODY, VelvetColors.fg3, top, "a sheet's quietest words over the page")
    }

    /**
     * The player's sheet over [frame]: the frame dimmed as the sheet dims it, under the glass's [tint] and its sheen at
     * [sheen]. Blur and saturation are left out: they leave a frame of one colour as it is.
     */
    private fun filmGlass(frame: Color, sheen: Float, tint: Color = Frost.SheetOverFilmGlass.tint): Color {
        val dimmed = SheetDims.Dim.copy(alpha = SheetDims.FILM_DIM).compositeOver(frame)
        return Color.White.copy(alpha = sheen).compositeOver(tint.compositeOver(dimmed))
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

        /** The sheen at the glass's top, its brightest (`Frost.SheetGlass`). */
        const val TOP_SHEEN = .06f

        /**
         * The sheen at the top of the sources' card, 120 dp down: a third of the way down the panel in landscape, where
         * it is at its least, and a fifth of the sheet's 652 upright, the brighter of the two.
         */
        const val CARD_SHEEN = .033f

        /** The episode playing's row: the chrome at 8 %. */
        const val PLAYING_ROW = .08f

        /** A frame of a film as it usually is: a mid grey-blue, brighter than most. */
        val TypicalFrame = Color(0xFF6B7B88)

        /** A sheet's glass (`GlassStyle.Sheet`): `#161619` at 74 %. */
        val SheetGlass = Color(0xFF161619).copy(alpha = 0.74f)
    }
}
