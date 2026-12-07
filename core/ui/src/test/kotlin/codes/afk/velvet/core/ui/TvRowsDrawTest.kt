package codes.afk.velvet.core.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.TvScreenshotTest
import java.util.concurrent.CopyOnWriteArraySet
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A TV screen's rows (960 x 540 dp): the row past the screen's foot is laid out, so Down finds the card it remembers,
 * but nothing of it is drawn, since nothing of it would show.
 */
class TvRowsDrawTest : TvScreenshotTest() {
    private val drawn = CopyOnWriteArraySet<Int>()

    @Test
    fun aRowPastTheScreensFootIsLaidOutButNotDrawn() {
        compose.setContent {
            val state = rememberTvRowsState()
            TvRows(
                rowCount = ROWS,
                rowKey = { it },
                state = state,
                top = TOP,
                navRequester = remember { FocusRequester() },
                contentRequester = remember { FocusRequester() },
                modifier = Modifier.fillMaxSize(),
            ) { index ->
                Box(
                    Modifier.fillMaxWidth().height(ROW_HEIGHT).testTag("row:$index").focusable().drawBehind {
                        drawn += index
                        drawRect(Color.Gray)
                    }
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureToImage()
        // Row 0 stands at 310 dp, row 1 at 470 dp (its top on the screen), row 2 at 630 dp, past the 540 dp foot.
        compose.onNodeWithTag("row:2").assertExists()
        assertEquals(setOf(0, 1), drawn.toSet())
    }

    private companion object {
        const val ROWS = 5
        val TOP = 310.dp
        val ROW_HEIGHT = 160.dp
    }
}
