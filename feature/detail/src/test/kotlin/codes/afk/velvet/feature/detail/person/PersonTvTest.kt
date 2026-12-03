package codes.afk.velvet.feature.detail.person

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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.person.preview.PersonSamples
import codes.afk.velvet.feature.detail.person.ui.tv.PersonTvScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** A person's page on TV, with the remote only. */
@OptIn(ExperimentalTestApi::class)
class PersonTvTest : TvScreenshotTest() {
    private val actions = RecordingPersonActions()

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

    private fun title(key: String) =
        compose.onNode(hasClickAction() and hasAnyAncestor(hasTestTag("person:title:$key")))

    private fun show(state: PersonUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PersonTvScreen(state, actions) } }
        settle()
    }

    @Test
    fun focusStartsOnTheFirstPosterAndOkOpensIt() {
        show(PersonSamples.loaded)

        title("movie:0").assertIsFocused()
        capture("tv-person")
        press(listOf(Key.DirectionCenter))

        assertEquals(listOf("open movie:0"), actions.calls)
    }

    @Test
    fun theArrowsReachEveryPoster() {
        show(PersonSamples.loaded)

        press(listOf(Key.DirectionRight, Key.DirectionRight))
        title("series:2").assertIsFocused()
        press(listOf(Key.DirectionDown))
        title("movie:6").assertIsFocused()
        press(listOf(Key.DirectionUp))
        compose.onNodeWithTag("person:name").assertExists()
    }

    @Test
    fun backFromATitleReturnsToItsPoster() {
        var away by mutableStateOf(false)
        compose.setContent {
            // As the app's navigation does: the page leaves the composition, and its saved state is kept.
            val holder = rememberSaveableStateHolder()
            VelvetTheme(FormFactor.Tv) {
                if (!away) holder.SaveableStateProvider("page") { PersonTvScreen(PersonSamples.loaded, actions) }
            }
        }
        settle()
        press(listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionCenter))

        compose.runOnIdle { away = true }
        settle()
        compose.runOnIdle { away = false }
        settle()

        title("series:2").assertIsFocused()
    }

    @Test
    fun failedHasTryAgainInFocus() {
        show(PersonSamples.failed)

        capture("tv-person-failed")
        press(listOf(Key.DirectionCenter))

        assertEquals(listOf("retry"), actions.calls)
    }

    @Test
    fun withNothingListedBackHasFocus() {
        show(PersonSamples.bare)

        capture("tv-person-bare")
        press(listOf(Key.DirectionCenter))

        assertEquals(listOf("back"), actions.calls)
    }

    @Test
    fun loadingShowsWhoItIs() {
        show(PersonSamples.loading)

        compose.onNodeWithTag("person:name").assertExists()
        capture("tv-person-loading")
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
