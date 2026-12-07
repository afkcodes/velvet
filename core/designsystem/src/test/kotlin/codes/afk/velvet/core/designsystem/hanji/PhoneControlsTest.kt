package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Hanji's phone controls answer a tap, say what is chosen, and are laid out for a finger however small they look. */
class PhoneControlsTest : PhoneScreenshotTest() {
    private val chosen = mutableListOf<Any>()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { PaperSurface(FormFactor.Phone, Paper.Ink, Accent.Scarlet) { content() } }
        compose.waitForIdle()
    }

    @Test
    fun aTapOnASegmentChoosesIt() {
        show { SegmentedChoice(persistentListOf("Season 1", "Specials"), 0, { chosen += it }) }
        compose.onNodeWithTag("segment:0").assertIsSelected()
        compose.onNodeWithText("Specials").performClick()
        assertEquals(listOf<Any>(1), chosen)
    }

    @Test
    fun aTapOnAnAccentChoosesIt() {
        show { AccentPicker(Accent.Scarlet, { chosen += it }, label = { it.name }) }
        compose.onNodeWithTag("accent:Scarlet").assertIsSelected()
        compose.onNodeWithTag("accent:Violet").performClick()
        assertEquals(listOf<Any>(Accent.Violet), chosen)
    }

    @Test
    fun aTapOnAPaperChoosesIt() {
        show {
            PaperChoiceCard(
                Paper.Charcoal,
                "Charcoal",
                "Soft black",
                chosen = false,
                onChoose = { chosen += Paper.Charcoal },
            )
        }
        compose.onNodeWithText("Charcoal").performClick()
        assertEquals(listOf<Any>(Paper.Charcoal), chosen)
    }

    @Test
    fun aButtonAnswersItsTap() {
        show { PillButton("Play", { chosen += "play" }, kind = ButtonKind.Primary, icon = VelvetGlyph.Play) }
        compose.onNodeWithText("Play").performClick()
        assertEquals(listOf<Any>("play"), chosen)
    }

    @Test
    fun aSmallCircleIsStillLaidOutForAFinger() {
        show { CircleButton(VelvetGlyph.Plus, "Add to My List", {}, Modifier.testTag("add"), diameter = 40.dp) }
        compose.onNodeWithContentDescription("Add to My List").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }
}
