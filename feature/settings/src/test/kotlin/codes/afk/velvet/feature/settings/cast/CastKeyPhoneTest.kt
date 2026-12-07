package codes.afk.velvet.feature.settings.cast

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import codes.afk.velvet.core.data.TmdbKeyAnswer
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.Licences
import codes.afk.velvet.feature.settings.RecordingActions
import codes.afk.velvet.feature.settings.SettingsSamples
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.cast.ui.phone.CAST_KEY_SHEET
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Cast and crew" on the phone's Settings: its row and its sheet, with and without a token. */
class CastKeyPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions(addonPages = true, backupPage = true)
    private lateinit var sheet: SheetState
    private var state: SettingsUiState by mutableStateOf(SettingsSamples.default)

    private val on = SettingsSamples.default.copy(castKey = CastKeyUi(hasKey = true))

    private fun open(shown: SettingsUiState = SettingsSamples.default) {
        state = shown
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        SettingsPhoneScreen(state, actions, {}, Modifier.backdropSource(pages))
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
        compose.onNodeWithTag("settings:cast-key").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CAST_KEY_SHEET))
    }

    private fun show(next: SettingsUiState) {
        compose.runOnIdle { state = next }
        compose.waitForIdle()
    }

    private fun CastKeyUi.page() = SettingsSamples.default.copy(castKey = this)

    @Test
    fun theSheetSaysWhatTheTokenIsForAndTakesIt() {
        open()
        captureWindow("phone-settings-cast-off")

        compose.onNode(hasSetTextAction()).performTextInput("made.upTmdb.token")
        compose.onNodeWithTag("cast-key:save").performClick()

        assertEquals(listOf("castKey:made.upTmdb.token"), actions.calls)
    }

    @Test
    fun whyATokenWasNotTakenIsSaid() {
        open()
        show(CastKeyUi(problem = TmdbKeyAnswer.ShortKey).page())

        compose
            .onNodeWithText("That is the short API key. Copy the longer API Read Access Token under it.")
            .assertIsDisplayed()
        captureWindow("phone-settings-cast-problem")
    }

    @Test
    fun beingCheckedIsShown() {
        open()
        show(CastKeyUi(checking = true).page())

        captureWindow("phone-settings-cast-checking")
    }

    @Test
    fun aTokenTakenPutsTheSheetAwayAndTheRowSaysOn() {
        open()
        show(on)
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()

        assertFalse(sheet.isOpen)
        assertEquals(listOf("castKeyProblemShown"), actions.calls)
        captureWindow("phone-settings-cast-on-row")
    }

    @Test
    fun withATokenTheSheetOffersToRemoveIt() {
        open(on)
        captureWindow("phone-settings-cast-on")

        compose.onNodeWithText("Remove the token").performClick()
        assertEquals(listOf("forgetCastKey"), actions.calls)
        show(SettingsSamples.default)
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        assertFalse(sheet.isOpen)
    }

    @Test
    fun theLicencesCarryTmdbsNotice() {
        state = SettingsSamples.default
        open()
        compose.runOnIdle { sheet.dismiss() }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.onNodeWithTag("settings:list").performScrollToNode(hasTestTag("settings:licences"))
        compose.onNodeWithTag("settings:licences").performClick()
        compose.waitForIdle()

        // The whole row, with TMDB's logo under its sentence.
        compose.onNodeWithTag("sheet:choice:${Licences.last().library}").performScrollTo().performTouchInput {
            swipeUp()
        }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        compose
            .onNodeWithText("This product uses the TMDB API but is not endorsed or certified by TMDB.")
            .assertIsDisplayed()
        captureWindow("phone-settings-licences-tmdb")
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
