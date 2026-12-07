package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * A settings row keeps its value beside its words, and puts it under them only where it would take more than half the
 * row or break a word: at twice the type, "2 not answering" goes under "Add-ons"; "Off" stays beside its words.
 */
class GroupRowTest : PocoScreenshotTest() {
    private fun show() {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                Column(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.gutter, vertical = 120.dp)) {
                    GroupRow("Add-ons", Modifier.testTag("addons"), icon = VelvetGlyph.Addons, onClick = {}) {
                        GroupValue("2 not answering", tone = Status.Warning)
                    }
                    GroupRow("Cast and crew", detail = "Photos and pages of the cast", onClick = {}) {
                        GroupValue("Off")
                    }
                }
            }
        }
    }

    // A row that opens something reads as one; its words and its value are found apart in the unmerged tree.
    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot()

    @Test
    fun `at the usual size every value stands beside its words`() {
        show()

        assertBeside("Add-ons", "2 not answering")
        assertBeside("Cast and crew", "Off")
    }

    @Test
    @Config(fontScale = 2f)
    fun `at twice the type a value too wide goes under its words, and the others stay beside theirs`() {
        show()

        val words = bounds("Add-ons")
        val value = bounds("2 not answering")
        assertTrue("the value stands under the words", value.top >= words.bottom)
        assertEquals("and starts where they do", words.left.value, value.left.value, 1f)
        assertBeside("Cast and crew", "Off")
    }

    private fun assertBeside(words: String, value: String) {
        val wordsBounds = bounds(words)
        val valueBounds = bounds(value)
        assertTrue("$value stands after $words", valueBounds.left >= wordsBounds.right)
        assertTrue("$value is beside $words, not under", valueBounds.top < wordsBounds.bottom)
    }
}
