package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VelvetGlyphTest {
    private fun paths(vector: ImageVector): List<VectorPath> = vector.root.map { it as VectorPath }

    @Test
    fun everyGlyphHasAnOutlineAndAnActiveDrawingWhosePathsParse() {
        VelvetGlyph.entries.forEach { glyph ->
            val drawings = listOfNotNull(HanjiOutlines[glyph.hanjiName], HanjiSolids[glyph.hanjiName])
            assertEquals("${glyph.name}: outline and solid", if (glyph.activeIsBolder) 1 else 2, drawings.size)
            drawings.flatten().forEach { mark ->
                assertTrue(
                    "${glyph.name}: ${mark.path}",
                    PathParser().parsePathString(mark.path).toNodes().isNotEmpty(),
                )
            }
        }
    }

    @Test
    fun theGeneratedDataHoldsExactlyTheDrawingsTheEnumNames() {
        assertEquals(VelvetGlyph.entries.map { it.hanjiName }.toSet(), HanjiOutlines.keys)
        assertEquals(VelvetGlyph.entries.filterNot { it.activeIsBolder }.map { it.hanjiName }.toSet(), HanjiSolids.keys)
    }

    @Test
    fun everyGlyphIsBuiltOnceAndCached() {
        VelvetGlyph.entries.forEach { glyph ->
            assertEquals("${glyph.hanjiName}-outline", glyph.restVector.name)
            val active = if (glyph.activeIsBolder) "bolder" else "solid"
            assertEquals("${glyph.hanjiName}-$active", glyph.activeVector.name)
            assertSame(glyph.restVector, glyph.restVector)
            assertSame(glyph.activeVector, glyph.activeVector)
        }
    }

    @Test
    fun aGlyphIsItsOutlineAtRestAndItsActiveDrawingWhenActive() {
        assertSame(VelvetGlyph.Home.restVector, VelvetGlyph.Home.vector(active = false))
        assertSame(VelvetGlyph.Home.activeVector, VelvetGlyph.Home.vector(active = true))
    }

    @Test
    fun anOutlineIsLinesWithRoundEndsAndJoinsAsHanjiDrawsThem() {
        VelvetGlyph.entries.forEach { glyph ->
            val strokes = paths(glyph.restVector).filter { it.stroke != null }
            assertTrue("${glyph.name} has lines", strokes.isNotEmpty())
            strokes.forEach { line ->
                assertEquals(glyph.name, StrokeCap.Round, line.strokeLineCap)
                assertEquals(glyph.name, StrokeJoin.Round, line.strokeLineJoin)
            }
        }
    }

    @Test
    fun playPauseAndTheMarksThatStateAFactAreAlwaysTheirSolid() {
        val solid = VelvetGlyph.entries.filter { it.solid }
        assertEquals(setOf("Play", "Pause", "Star", "Bolt", "Watched"), solid.map { it.name }.toSet())
        solid.forEach { glyph ->
            assertSame(glyph.activeVector, glyph.vector(active = false))
            assertSame(glyph.activeVector, glyph.vector(active = true))
        }
    }

    @Test
    fun theTenSecondJumpsAreTheOutlineAtRestAsThePlayerMocksDrawThem() {
        listOf(VelvetGlyph.Replay10, VelvetGlyph.Forward10).forEach { glyph ->
            assertSame(glyph.restVector, glyph.vector(active = false))
            assertSame(glyph.activeVector, glyph.vector(active = true))
        }
    }

    /** Hanji's solid magnifier is a filled disc, which reads as a dot: the active Search is the outline, bolder. */
    @Test
    fun theActiveSearchIsItsOutlineDrawnBolder() {
        val search = VelvetGlyph.Search
        assertEquals(1.35f, BOLDER, 0f)
        assertNull("no solid is taken for Search", HanjiSolids[search.hanjiName])
        val rest = paths(search.restVector)
        val active = paths(search.activeVector)
        assertEquals(rest.map { it.pathData }, active.map { it.pathData })
        active.forEach { line ->
            assertNotNull("a line", line.stroke)
            assertNull("not a fill", line.fill)
            assertEquals(HANJI_LINE * BOLDER, line.strokeLineWidth, 1e-4f)
        }
        rest.forEach { line -> assertEquals(HANJI_LINE, line.strokeLineWidth, 0f) }
    }

    @Test
    fun aSolidsEvenOddPartsKeepTheirHoles() {
        // Home's solid is a house with its door cut out of it.
        assertEquals(listOf(PathFillType.EvenOdd), paths(VelvetGlyph.Home.activeVector).map { it.pathFillType })
    }

    @Test
    fun theGlyphsAreTheOnesTheApprovedMocksDraw() {
        val mocks =
            mapOf(
                VelvetGlyph.Search to "minimalistic-magnifier",
                VelvetGlyph.Home to "home-2",
                VelvetGlyph.Settings to "settings",
                VelvetGlyph.Library to "bookmark",
                VelvetGlyph.Info to "info-circle",
                VelvetGlyph.Plus to "add",
                VelvetGlyph.Check to "check",
                VelvetGlyph.Play to "play",
                VelvetGlyph.Pause to "pause",
                VelvetGlyph.Star to "star",
                VelvetGlyph.Bolt to "bolt",
                VelvetGlyph.ChevronRight to "alt-arrow-right",
                VelvetGlyph.ChevronLeft to "alt-arrow-left",
                VelvetGlyph.Layers to "layers",
                VelvetGlyph.More to "menu-dots",
                VelvetGlyph.Captions to "subtitles",
                VelvetGlyph.Audio to "soundwave",
                VelvetGlyph.Speed to "playback-speed",
                VelvetGlyph.Lock to "lock-keyhole-minimalistic",
                VelvetGlyph.PictureInPicture to "pip",
                VelvetGlyph.Replay10 to "rewind-10-seconds-back",
                VelvetGlyph.Forward10 to "rewind-10-seconds-forward",
                VelvetGlyph.Chapters to "playlist",
                VelvetGlyph.Warning to "danger-triangle",
                VelvetGlyph.Hourglass to "hourglass",
            )
        mocks.forEach { (glyph, name) -> assertEquals(glyph.name, name, glyph.hanjiName) }
    }

    @Test
    fun theGlyphSetHasNoDuplicates() {
        assertEquals(VelvetGlyph.entries.size, VelvetGlyph.entries.map { it.hanjiName }.toSet().size)
    }
}
