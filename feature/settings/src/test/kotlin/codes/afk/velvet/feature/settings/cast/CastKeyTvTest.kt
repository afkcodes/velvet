package codes.afk.velvet.feature.settings.cast

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.data.TmdbKeyAnswer
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.Licences
import codes.afk.velvet.feature.settings.RecordingActions
import codes.afk.velvet.feature.settings.SettingsSamples
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** "Cast and crew" on TV's Settings, with the remote: its dialog with and without a token. */
@OptIn(ExperimentalTestApi::class)
class CastKeyTvTest : TvScreenshotTest() {
    private val actions = RecordingActions()
    private var state: SettingsUiState by mutableStateOf(SettingsSamples.default)

    private fun open(shown: SettingsUiState) {
        state = shown
        compose.setContent {
            SettingsTvScreen(state, persistentListOf(TopDestination.Home, TopDestination.Settings), actions, {})
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settings:pane").performScrollToNode(hasTestTag("settings:cast-key"))
        compose.onNodeWithTag("settings:cast-key").requestFocus()
        compose.onNodeWithTag("settings:cast-key").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
    }

    private fun captureDialog(name: String) = capture(name, compose.onNode(isDialog()))

    @Test
    fun focusStartsOnTheFieldAndSaveHandsOverWhatIsInIt() {
        open(SettingsSamples.default)
        compose.onNodeWithTag("cast-key:token").assertIsFocused()
        captureDialog("tv-settings-cast-off")

        // Moving inside the dialog's window is checked on the device: Robolectric gives that window no keys.
        compose.onNodeWithTag("cast-key:token").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasSetTextAction()).performTextInput("made.upTmdb.token")
        compose.onNodeWithTag("cast-key:save").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("castKey:made.upTmdb.token"), actions.calls)
    }

    @Test
    fun whyATokenWasNotTakenIsSaid() {
        open(SettingsSamples.default)
        compose.runOnIdle { state = state.copy(castKey = CastKeyUi(problem = TmdbKeyAnswer.Refused)) }
        compose.waitForIdle()

        compose.onNodeWithTag("cast-key:problem").assertExists()
        captureDialog("tv-settings-cast-problem")
    }

    @Test
    fun withATokenFocusStartsOnRemove() {
        open(SettingsSamples.default.copy(castKey = CastKeyUi(hasKey = true)))
        compose.onNodeWithTag("cast-key:remove").assertIsFocused()
        captureDialog("tv-settings-cast-on")

        compose.onNodeWithTag("cast-key:remove").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("forgetCastKey"), actions.calls)
    }

    /** The licences are only to be read, and reached by focus: the first has it, and so can the last, TMDB's. */
    @Test
    fun theLicencesCarryTmdbsNoticeAndFocusReachesIt() {
        compose.setContent {
            SettingsTvScreen(state, persistentListOf(TopDestination.Home, TopDestination.Settings), actions, {})
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settings:category:About").requestFocus()
        compose.waitForIdle()
        compose.onNodeWithTag("settings:licences").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("option:${Licences.first().library}").assertIsFocused()

        val tmdb = "option:${Licences.last().library}"
        compose
            .onNode(hasScrollToNodeAction() and hasAnyAncestor(hasTestTag("settings:dialog")))
            .performScrollToNode(hasTestTag(tmdb))
        compose.onNodeWithTag(tmdb).requestFocus()
        compose.waitForIdle()

        compose.onNodeWithTag(tmdb).assertIsFocused()
        captureDialog("tv-settings-licences-tmdb")
    }

    @Test
    fun theDialogGoesOnceTheTokenIsStored() {
        open(SettingsSamples.default)
        compose.runOnIdle { state = state.copy(castKey = CastKeyUi(hasKey = true)) }
        compose.waitForIdle()

        compose.onNodeWithTag("cast-key:dialog").assertDoesNotExist()
    }
}
