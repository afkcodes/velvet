package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Hanji's tab bar: a column for each page across the foot of the screen, the paper with a hairline on top; a tap
 * chooses, and the chosen one is in the accent's words with its solid glyph. Stills on Ink and on Paper, and the active
 * Search, whose solid is its outline drawn bolder.
 */
class TabBarTest : PhoneScreenshotTest() {
    private val items =
        persistentListOf(
            TabBarItem(VelvetGlyph.Home, "Home", "tab:home"),
            TabBarItem(VelvetGlyph.Search, "Search", "tab:search"),
            TabBarItem(VelvetGlyph.Library, "Library", "tab:library"),
        )
    private val selected = mutableIntStateOf(0)

    private fun start(paper: Paper = Paper.Ink) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone, paper = paper) {
                val ground = VelvetTheme.colors.bg
                Box(Modifier.fillMaxSize().drawBehind { drawRect(ground) }) {
                    TabBar(items, selected.intValue, { selected.intValue = it }, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `a tap chooses a tab, and each tab is a third of the bar`() {
        start()
        compose.onNodeWithTag("tab:home").assertIsSelected()
        compose.onNodeWithTag("tab:search").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tab:search").assertIsSelected()
        compose.onNodeWithTag("tab:home").assertIsNotSelected()
        val bar = compose.onNodeWithTag("nav:bar").getBoundsInRoot().width.value
        assertEquals(bar / 3f, compose.onNodeWithTag("tab:library").getBoundsInRoot().width.value, .5f)
        capture("phone-tabbar-ink")
    }

    @Test
    fun onPaper() {
        start(Paper.Paper)
        capture("phone-tabbar-paper")
    }

    /** The active Search is its outline drawn bolder, not Hanji's solid disc. */
    @Test
    fun searchActive() {
        selected.intValue = 1
        start()
        capture("phone-tabbar-search-active")
    }
}
