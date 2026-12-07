package codes.afk.velvet.feature.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.CastSamples
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The cast's row on TV, with the remote only. */
@OptIn(ExperimentalTestApi::class)
class DetailCastTvTest : TvScreenshotTest() {
    private val actions = RecordingDetailActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    private fun press(keys: List<Key>) = keys.forEach {
        compose.onRoot().performKeyInput { pressKey(it) }
        settle()
    }

    private fun person(id: Int) = compose.onNode(hasClickAction() and hasAnyAncestor(hasTestTag("cast:$id")))

    private fun show(state: DetailUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) { DetailTvScreen(state, actions, baker = BakedHere, tint = SeriesTint) }
        }
        settle()
    }

    @Test
    fun downFromTheEpisodesReachesTheCastAndOkOpensAPerson() {
        show(CastSamples.series)

        press(listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionDown))
        compose.onNode(hasClickAction() and hasAnyAncestor(hasTestTag("row:cast")) and isFocused()).assertExists()
        press(listOf(Key.DirectionRight, Key.DirectionCenter))

        capture("tv-title-cast")
        assertEquals(1, actions.calls.count { it.startsWith("person ") })
    }

    @Test
    fun theRowRemembersWhoHadFocus() {
        show(CastSamples.movie)

        press(listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionRight))
        val there = focusedPerson()
        press(listOf(Key.DirectionDown, Key.DirectionUp))

        assertEquals(there, focusedPerson())
    }

    private fun focusedPerson(): Int? =
        (1..7).firstOrNull { id ->
            compose
                .onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("cast:$id")) and isFocused())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

    @Test
    fun backFromAPersonReturnsToThem() {
        var away by mutableStateOf(false)
        compose.setContent {
            // As the app's navigation does: the page leaves the composition, and its saved state is kept.
            val holder = rememberSaveableStateHolder()
            VelvetTheme(FormFactor.Tv) {
                if (!away)
                    holder.SaveableStateProvider("page") {
                        DetailTvScreen(CastSamples.movie, actions, baker = BakedHere, tint = SeriesTint)
                    }
            }
        }
        settle()
        press(listOf(Key.DirectionDown, Key.DirectionRight))
        val opened = checkNotNull(focusedPerson())
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("person $opened"), actions.calls)

        compose.runOnIdle { away = true }
        settle()
        compose.runOnIdle { away = false }
        settle()

        person(opened).assertIsFocused()
    }

    @Test
    fun withoutACastFocusGoesOnAsItDid() {
        show(CastSamples.series.copy(cast = null))
        compose.onNodeWithTag("row:cast").assertDoesNotExist()
        compose.onNodeWithTag("btn:play").assertExists()
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
