package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The player's panel over a backdrop that changes many times a second, as its copy of the film does (twelve a second):
 * each new frame behind is drawn into the glass on the render thread, and nothing on the sheet is composed again for
 * it.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class SheetOverMovingBackdropTest : PhoneScreenshotTest() {
    private val sheet = SheetState(GlassStyle.SheetOverFilm)

    /** The film's frame: read only while drawing, as the player's copy is. */
    private val frame = mutableIntStateOf(0)

    /** What the sheet says, read while composing it: the control, which does compose it again. */
    private val speed = mutableIntStateOf(1)
    private var composed = 0

    private fun open() {
        allowWindowBlurs()
        compose.setContent {
            val film = rememberBackdrop(shared = true)
            PreviewSurface(FormFactor.Phone) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().graphicsLayer().backdropSource(film, shown = false)) {
                        // The film's copy, in a layer of its own as the player draws it.
                        Spacer(
                            Modifier.fillMaxSize().graphicsLayer().drawBehind {
                                drawRect(if (frame.intValue % 2 == 0) Color(0xFF8A5A2B) else Color(0xFF2B4F8A))
                            }
                        )
                    }
                    SheetHost(sheet, film, placement = SheetPlacement.Side)
                }
            }
        }
        compose.runOnIdle {
            sheet.show(
                SheetContent(
                    head = { SheetTitle("Speed") },
                    body = {
                        SideEffect { composed++ }
                        val chosen = speed.intValue
                        SheetChoices(
                            persistentListOf(
                                SheetChoice("1×", {}, selected = chosen == 1),
                                SheetChoice("2×", {}, selected = chosen == 2),
                            )
                        )
                    },
                )
            )
        }
        compose.waitForIdle()
    }

    @Test
    fun `a new frame of the film behind composes nothing on the sheet again`() {
        open()
        val composedBefore = composed
        val before = recompositions()

        repeat(FRAMES) {
            compose.runOnIdle { frame.intValue++ }
            compose.waitForIdle()
        }

        assertEquals("the sheet's content was composed again", composedBefore, composed)
        assertEquals("a new frame recomposed something", before, recompositions())

        // The counters count: a change the sheet shows composes it again.
        compose.runOnIdle { speed.intValue = 2 }
        compose.waitForIdle()
        assertTrue(composed > composedBefore)
        assertTrue(recompositions() > before)
    }

    /** How many times the compositions have applied changes. */
    private fun recompositions(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }

    private companion object {
        /** A second of the player's copies. */
        const val FRAMES = 12
    }
}
