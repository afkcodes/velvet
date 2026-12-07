package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tab bar choosing as Uta's does: the chosen tab opens to hold its name and the old one closes, on one spring, and
 * the bar keeps its place and its height while they do. A still of the middle of a change shows the highlight between.
 */
class TabBarTest : PhoneScreenshotTest() {
    private val items =
        persistentListOf(
            TabBarItem(VelvetGlyph.Home, "Home", "tab:home"),
            TabBarItem(VelvetGlyph.Search, "Search", "tab:search"),
            TabBarItem(VelvetGlyph.Library, "Library", "tab:library"),
        )
    private val selected = mutableIntStateOf(0)

    private fun start() {
        compose.setContent {
            PreviewSurface(FormFactor.Phone) {
                Box(Modifier.fillMaxSize().background(VelvetColors.page)) {
                    TabBar(items, selected.intValue, { selected.intValue = it }, null, Modifier.align(Alignment.Center))
                }
            }
        }
        compose.waitForIdle()
    }

    private fun width(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot().width.value

    @Test
    fun `the chosen tab opens to hold its name and the one left closes, on one spring`() {
        start()
        val homeOpen = width("tab:home")
        assertEquals("a closed tab is 50 dp", 50f, width("tab:search"), .5f)
        assertTrue(homeOpen > 50f)

        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("tab:search").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(MID_MS)
        val opening = width("tab:search")
        val closing = width("tab:home")
        assertTrue("Search is opening: $opening", opening > 50f && opening < width("tab:search") + 1f)
        assertTrue("Home is closing: $closing", closing < homeOpen && closing > 50f)
        capture("phone-tabbar-mid")

        compose.mainClock.advanceTimeBy(SETTLED_MS)
        assertEquals(50f, width("tab:home"), .5f)
        assertTrue(width("tab:search") > 50f)
    }

    /** The active Search is its outline drawn bolder, not Hanji's solid disc. */
    @Test
    fun searchActive() {
        selected.intValue = 1
        start()
        capture("phone-tabbar-search-active")
    }

    private companion object {
        const val MID_MS = 96L
        const val SETTLED_MS = 1_000L
    }
}
