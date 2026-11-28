package codes.afk.velvet.feature.player

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * A sheet up over the playing film, on the POCO in landscape: the film's copy changes twelve times a second under the
 * sheet's glass, and none of those copies recomposes anything on the screen, the sheet's content included.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerSheetOverTheFilmTest : ScreenshotTest() {
    /** The copy of the film: read only while drawing, as the player's own copy is. */
    private val copy = mutableIntStateOf(0)

    private val film =
        object : PlayerLive by phoneLive() {
            @Composable
            override fun Still(wanted: Boolean, modifier: Modifier) {
                Spacer(
                    modifier.drawBehind {
                        drawRect(if (copy.intValue % 2 == 0) Color(0xFF2E5A6E) else Color(0xFF6E5A2E))
                    }
                )
            }
        }

    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    /** How many times the screen's compositions have applied changes. */
    private fun recompositions(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }

    private fun copiesOfTheFilmUnder(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, film, NoActions, SampleLevels) } }
        compose.waitForIdle()
        compose.onNodeWithTag("sheet").assertExists()
        val before = recompositions()

        repeat(COPIES) {
            compose.runOnIdle { copy.intValue++ }
            compose.waitForIdle()
        }

        assertEquals("a new copy of the film recomposed the screen", before, recompositions())
    }

    @Test
    fun `a new copy of the film under More recomposes nothing`() {
        copiesOfTheFilmUnder(PhoneSamples.more)
    }

    @Test
    fun `a new copy of the film under Subtitles & Audio recomposes nothing`() {
        copiesOfTheFilmUnder(PhoneSamples.soundOn)
    }

    @Test
    fun `a new copy of the film under the episodes recomposes nothing`() {
        copiesOfTheFilmUnder(PhoneSamples.episodesPanel)
    }

    private companion object {
        /** A second of the player's copies. */
        const val COPIES = 12
    }
}
