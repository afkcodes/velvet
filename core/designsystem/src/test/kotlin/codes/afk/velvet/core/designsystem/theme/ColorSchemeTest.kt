package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Velvet's schemes are Hanji's (ADR 0020): every value pinned here is what `docs/design/hanji/source/hanji_tokens.py`
 * (Hanji's colour maths ported from `packages/tokens/src`) gives, with the label ink on an accent from hanji-web #1
 * (`bestInkOn`).
 *
 * One soft tint differs from the Python port by one in one channel, and follows Hanji's TypeScript: a channel that
 * lands exactly on a half (34.5) is rounded up by `Math.round`, and to even by Python's `round`. That is Iris's on
 * Charcoal (`#232033`, Python `#222033`).
 */
class ColorSchemeTest {
    private fun hex(color: Color): String = "#%06x".format(color.toArgb() and 0xFFFFFF)

    @Test
    fun theTwoDarkPapersAreTheOnlyOnes() {
        assertEquals(listOf(Paper.Ink, Paper.Charcoal), Paper.entries)
    }

    @Test
    fun everyPaperHasHanjisRoles() {
        PAPERS.lines()
            .filter { it.isNotBlank() }
            .forEach { line ->
                val values = line.trim().split(" ")
                val scheme = VelvetColorScheme.of(Paper.valueOf(values[0]), Accent.Scarlet)
                val actual =
                    listOf(
                            scheme.bg,
                            scheme.fg,
                            scheme.bgSoft,
                            scheme.surface,
                            scheme.surface2,
                            scheme.fgDim,
                            scheme.fgMute,
                        )
                        .map(::hex) + listOf(hex(scheme.danger), hex(scheme.dangerText), hex(scheme.dangerSoft))
                assertEquals(values[0], values.drop(1), actual)
            }
    }

    @Test
    fun everyAccentOnEveryPaperIsHanjisFillLabelTextAndTint() {
        ACCENTS.lines()
            .filter { it.isNotBlank() }
            .forEach { line ->
                // Accent, paper, then the fill, the label on it, the text and the soft tint.
                val values = line.trim().split(" ")
                val scheme = VelvetColorScheme.of(Paper.valueOf(values[1]), Accent.valueOf(values[0]))
                assertEquals(
                    "${values[0]} on ${values[1]}",
                    values.drop(2),
                    listOf(scheme.accent, scheme.onAccent, scheme.accentText, scheme.accentSoft).map(::hex),
                )
            }
    }

    @Test
    fun statusKeepsItsOwnColoursWithEveryAccent() {
        STATUS.lines()
            .filter { it.isNotBlank() }
            .forEach { line ->
                // Status, paper, then the fill, the text and the soft tint.
                val values = line.trim().split(" ")
                val status = values[0]
                val paper = values[1]
                Accent.entries.forEach { accent ->
                    val scheme = VelvetColorScheme.of(Paper.valueOf(paper), accent)
                    val actual =
                        when (status) {
                            "success" -> listOf(scheme.success, scheme.successText, scheme.successSoft)
                            "warning" -> listOf(scheme.warning, scheme.warningText, scheme.warningSoft)
                            else -> listOf(scheme.info, scheme.infoText, scheme.infoSoft)
                        }
                    assertEquals("$status on $paper with $accent", values.drop(2), actual.map(::hex))
                }
            }
    }

    @Test
    fun theAccentsWordsReadOnTheGroundAndOnTheirTintAndItsLabelOnItsFill() {
        everyScheme { scheme, name ->
            val text = scheme.accentText.toArgb()
            assertAtLeast("$name: accent text on the ground", 4.5, ColorMath.contrast(text, scheme.bg.toArgb()))
            assertAtLeast("$name: accent text on its tint", 4.5, ColorMath.contrast(text, scheme.accentSoft.toArgb()))
            assertAtLeast(
                "$name: a label on the accent",
                4.5,
                ColorMath.contrast(scheme.onAccent.toArgb(), scheme.accent.toArgb()),
            )
        }
    }

    /**
     * The words on the TV focus's solid accent (ADR 0020, amended 2026-12-07): an ink in the accent's own hue, deep
     * (HSL lightness .16), every one at 4.5:1 or better on its accent. Ink and Charcoal share their stops, so they
     * share their inks.
     */
    @Test
    fun theLabelOnAFocusedControlsAccentIsAnInkInItsOwnHueThatReadsAtAa() {
        FOCUS_INKS.lines()
            .filter { it.isNotBlank() }
            .forEach { line ->
                // Accent, then the ink on both papers.
                val values = line.trim().split(" ")
                val accent = Accent.valueOf(values[0])
                Paper.entries.forEach { paper ->
                    val scheme = VelvetColorScheme.of(paper, accent)
                    assertEquals("$accent on $paper", values[1], hex(scheme.onAccentFocus))
                    assertAtLeast(
                        "$accent on $paper: the focus's label on its accent",
                        4.5,
                        ColorMath.contrast(scheme.onAccentFocus.toArgb(), scheme.accent.toArgb()),
                    )
                }
            }
    }

    @Test
    fun secondaryWordsReadOnEverySurfaceAndTheFocusSurfaceKeepsTheInkReadable() {
        everyScheme { scheme, name ->
            listOf(scheme.bg, scheme.bgSoft, scheme.surface, scheme.surface2).forEach { ground ->
                assertAtLeast("$name: dim words", 4.5, ColorMath.contrast(scheme.fgDim.toArgb(), ground.toArgb()))
            }
            assertAtLeast(
                "$name: words on focus",
                4.5,
                ColorMath.contrast(scheme.fg.toArgb(), scheme.focusSurface.toArgb()),
            )
            assertAtLeast("$name: quiet ink", 3.0, ColorMath.contrast(scheme.fgMute.toArgb(), scheme.bg.toArgb()))
        }
    }

    @Test
    fun aSchemeIsMadeOnceAndKept() {
        assertSame(VelvetColorScheme.of(Paper.Charcoal, Accent.Teal), VelvetColorScheme.of(Paper.Charcoal, Accent.Teal))
        assertSame(VelvetColorScheme.of(Paper.Ink, Accent.Scarlet), VelvetColorScheme.Default)
    }

    @Test
    fun overAPictureTheControlsCarryTheScrimAtSixtyPercentAndAHairline() {
        everyScheme { scheme, name ->
            assertEquals(name, Color.Black.copy(alpha = 0.6f), scheme.over)
            assertEquals(name, Color(0xFFF4F2EF).copy(alpha = 0.16f), scheme.overLine)
        }
    }

    private fun everyScheme(check: (VelvetColorScheme, String) -> Unit) {
        Paper.entries.forEach { paper ->
            Accent.entries.forEach { accent -> check(VelvetColorScheme.of(paper, accent), "$accent on $paper") }
        }
    }

    private fun assertAtLeast(message: String, floor: Double, actual: Double) =
        assertTrue("$message: %.2f:1".format(actual), actual >= floor)

    private companion object {
        /** Paper: bg, fg, bgSoft, surface, surface2, fgDim, fgMute, danger, dangerText, dangerSoft. */
        const val PAPERS =
            """
            Ink #000000 #f4f2ef #080808 #0d0d0d #141414 #b0aeac #6e6d6c #ff6b5e #ff6b5e #240f0d
            Charcoal #111114 #f1efec #1b1b1d #222224 #2b2b2e #b7b5b4 #7d7c7c #ff6b5e #ff6b5e #321e1e
        """

        /** Accent, paper: fill, label on the fill, text, soft tint. */
        const val ACCENTS =
            """
            Scarlet Ink #ff5a52 #0b0a09 #ff5a52 #240d0b
            Scarlet Charcoal #ff5a52 #0b0a09 #ff5a52 #321b1d
            Rose Ink #f5789f #0b0a09 #f5789f #221116
            Rose Charcoal #f5789f #0b0a09 #f5789f #311f27
            Ember Ink #ff7a4d #0b0a09 #ff7a4d #24110b
            Ember Charcoal #ff7a4d #0b0a09 #ff7a4d #32201c
            Amber Ink #f5c044 #0b0a09 #f5c044 #221b0a
            Amber Charcoal #f5c044 #0b0a09 #f5c044 #312a1b
            Lime Ink #b8d94a #0b0a09 #b8d94a #1a1e0a
            Lime Charcoal #b8d94a #0b0a09 #b8d94a #282d1c
            Moss Ink #6fcf97 #0b0a09 #6fcf97 #101d15
            Moss Charcoal #6fcf97 #0b0a09 #6fcf97 #1e2c26
            Teal Ink #4fd1c5 #0b0a09 #4fd1c5 #0b1d1c
            Teal Charcoal #4fd1c5 #0b0a09 #4fd1c5 #1a2c2d
            Azure Ink #62c4e8 #0b0a09 #62c4e8 #0e1b20
            Azure Charcoal #62c4e8 #0b0a09 #62c4e8 #1c2a32
            Cobalt Ink #7e9bff #0b0a09 #7e9bff #121624
            Cobalt Charcoal #7e9bff #0b0a09 #7e9bff #202435
            Iris Ink #8e7bf0 #0b0a09 #8e7bf0 #141122
            Iris Charcoal #8e7bf0 #0b0a09 #8e7bf0 #232033
            Violet Ink #c083e8 #0b0a09 #c083e8 #1b1220
            Violet Charcoal #c083e8 #0b0a09 #c083e8 #2a2132
            Mono Ink #e8e6e2 #0b0a09 #e8e6e2 #202020
            Mono Charcoal #e8e6e2 #0b0a09 #e8e6e2 #2f2f31
        """

        /** Accent: the TV focus's label ink on its fill, on Ink and Charcoal. */
        const val FOCUS_INKS =
            """
            Scarlet #520400
            Rose #4c061c
            Ember #521500
            Amber #4d3804
            Lime #37430e
            Moss #143d25
            Teal #11413c
            Azure #0a3747
            Cobalt #001252
            Iris #130849
            Violet #2f0d45
            Mono #2e2a24
        """

        /** Status, paper: fill, text, soft tint. */
        const val STATUS =
            """
            success Ink #6fcf97 #6fcf97 #101d15
            success Charcoal #6fcf97 #6fcf97 #1e2c26
            warning Ink #f5c044 #f5c044 #271f0b
            warning Charcoal #f5c044 #f5c044 #352d1c
            info Ink #62c4e8 #62c4e8 #0e1b20
            info Charcoal #62c4e8 #62c4e8 #1c2a32
        """
    }
}
