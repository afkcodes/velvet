package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.ui.phone.CHOICE_SHEET
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every state of Settings on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), and touch. It opens over Home with no tab bar, under the app's one sheet.
 */
class SettingsPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions(addonPages = true, backupPage = true)
    private lateinit var sheet: SheetState

    private fun show(state: SettingsUiState, name: String? = null) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        SettingsPhoneScreen(state, actions, { actions.calls += "back" }, Modifier.backdropSource(pages))
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun defaults() = show(SettingsSamples.default, "phone-settings-default")

    @Test fun chosen() = show(SettingsSamples.chosen, "phone-settings-chosen")

    @Test fun subtitlesOff() = show(SettingsSamples.subtitlesOff, "phone-settings-subtitles-off")

    @Test fun noAddons() = show(SettingsSamples.noAddons, "phone-settings-no-addons")

    @Test fun addOnsInTrouble() = show(SettingsSamples.trouble, "phone-settings-trouble")

    @Test fun couldNotSave() = show(SettingsSamples.problem, "phone-settings-problem")

    @Test
    fun rowsAreBuiltAFewAFrameAsThePageOpens() {
        compose.mainClock.autoAdvance = false
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:list").assertExists()
        compose.onNodeWithTag("settings:licences").assertDoesNotExist()

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("settings:licences").assertExists()
    }

    @Test
    fun scrolledToTheFoot() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:licences").performScrollTo()
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-settings-scrolled")
    }

    /** `m-quality.html`: Preferred quality's choices as the sheet over Settings, 4K ticked. */
    @Test
    fun qualityChoice() {
        show(SettingsSamples.chosen)
        compose.onNodeWithTag("settings:quality").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        captureWindow("phone-settings-quality-choice")
    }

    @Test
    fun `Preferred quality raises its sheet, and picking one calls the action and lowers it`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:quality").performClick()
        compose.onNodeWithTag("sheet:choice:1080p").performClick()
        compose.waitForIdle()

        assertEquals(listOf("quality:FullHd"), actions.calls)
        assertFalse(sheet.isOpen)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `the quality sheet says what each choice means, Default beside Best available`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:quality").performClick()

        compose.onNodeWithText("Never more than 1080p: smaller files, faster starts").assertIsDisplayed()
        compose.onNodeWithText("Default").assertIsDisplayed()
        compose.onNodeWithTag("sheet:choice:Best available").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:4K").assertIsNotSelected()
    }

    /**
     * "When the connection can't keep up" as the sheet: three options with what each does, Switch automatically ticked.
     */
    @Test
    fun stepDownChoice() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:step-down").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        compose.onNodeWithTag("sheet:choice:Switch automatically").assertIsSelected()
        captureWindow("phone-settings-step-down-choice")
    }

    /** A long list (the audio languages) opens with its current choice in view, though it is past the sheet's fold. */
    @Test
    fun languageChoiceShowsTheCurrentOne() {
        show(SettingsSamples.default.let { it.copy(playback = it.playback.copy(audioLanguage = "ru")) })
        compose.onNodeWithTag("settings:audio-language").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sheet:choice:Russian").assertIsDisplayed().assertIsSelected()
        captureWindow("phone-settings-language-choice")
    }

    /** The licences as the sheet: long names wrap onto more lines, none is cut off. */
    @Test
    fun licencesChoice() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:licences").performScrollTo().performClick()
        compose.waitForIdle()
        captureWindow("phone-settings-licences-choice")
    }

    @Test
    fun `a language and the subtitle choices are picked the same way`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:audio-language").performClick()
        compose.onNodeWithTag("sheet:choice:French").performClick()
        compose.onNodeWithTag("settings:subtitles").performScrollTo().performClick()
        compose.onNodeWithTag("sheet:choice:Off").performClick()

        assertEquals(listOf("audio:fr", "subtitles:Off"), actions.calls)
    }

    @Test
    fun `When the connection can't keep up says the choice, and picking another calls the action`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:step-down").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Switch").assertIsDisplayed()
        compose.onNodeWithTag("settings:step-down").performClick()
        compose.onNodeWithTag("sheet:choice:Switch automatically").assertIsDisplayed()
        compose.onNodeWithText("Offers a lighter release, and switches when you take it.").assertIsDisplayed()
        compose.onNodeWithTag("sheet:choice:Ask").performClick()

        assertEquals(listOf("stepDown:Ask"), actions.calls)
    }

    @Test
    fun `a switch flips with a tap`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:frame-rate").performClick()
        compose.onNodeWithTag("settings:ask-before-resuming").performClick()
        compose.onNodeWithTag("settings:intro-timings").performScrollTo().performClick()

        assertEquals(listOf("frameRate:false", "askBeforeResuming:false", "introTimings:false"), actions.calls)
    }

    /** Buffer on storage and Clear, at the foot of Playback. */
    @Test
    fun storageBuffer() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:clear-storage").performScrollTo()
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-settings-storage")
    }

    /** While a film plays (picture-in-picture), Clear says why it can't. */
    @Test
    fun storageBufferWhilePlaying() {
        show(SettingsSamples.playing)
        compose.onNodeWithTag("settings:clear-storage").performScrollTo()
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-settings-storage-playing")
    }

    /** The storage buffer's sizes as the sheet, 2 GB ticked. */
    @Test
    fun storageChoice() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:storage-buffer").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        captureWindow("phone-settings-storage-choice")
    }

    @Test
    fun `Buffer on storage raises its sheet, and picking a size calls the action and lowers it`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:storage-buffer").performScrollTo().performClick()
        compose.onNodeWithText("About 20 minutes of a 1080p film ahead").assertIsDisplayed()
        compose.onNodeWithTag("sheet:choice:2 GB").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:4 GB").performClick()
        compose.waitForIdle()

        assertEquals(listOf("storage:Four"), actions.calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `Clear says what it would free, and empties the storage buffer`() {
        show(SettingsSamples.default)
        compose.onNodeWithText("1.2 GB").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settings:clear-storage").performClick()
        assertEquals(listOf("clearStorage"), actions.calls)
    }

    @Test
    fun `Clear says why it can't while a film plays`() {
        show(SettingsSamples.playing)

        compose.onNodeWithText("Not while a film plays").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settings:clear-storage").performClick()

        assertEquals(emptyList<String>(), actions.calls)
    }

    /** Parallel downloading's choices, Automatic ticked. */
    @Test
    fun parallelChoice() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:parallel-downloading").performScrollTo().performClick()
        compose.waitForIdle()
        captureWindow("phone-settings-parallel-choice")
    }

    @Test
    fun `Parallel downloading says Automatic, and picking Off calls the action`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:parallel-downloading").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Automatic").assertIsDisplayed().performClick()
        compose.onNodeWithText("One connection at a time").assertIsDisplayed()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        compose.onNodeWithTag("sheet:choice:Automatic").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:Off").performClick()
        compose.waitForIdle()

        assertEquals(listOf("parallel:Off"), actions.calls)
        assertFalse(sheet.isOpen)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `an add-on's row opens its page`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k2").performClick()

        assertEquals(listOf("addon:k2"), actions.calls)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `an add-on can be moved or removed by holding it, and a new one is added`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k2").performTouchInput { longClick() }
        compose.onNodeWithTag("sheet:action:Move up").performClick()
        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }
        compose.onNodeWithTag("sheet:action:Remove").performClick()
        compose.onNodeWithTag("settings:add").performClick()

        assertEquals(listOf("move:k2:up", "remove:k1", "add"), actions.calls)
    }

    @Test
    fun `the ends of the list cannot move further`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }

        compose.onNodeWithTag("sheet:action:Move up").assertDoesNotExist()
        compose.onNodeWithTag("sheet:action:Move down").assertIsDisplayed()
    }

    @Test
    fun `Subtitle style says the size and colour, and opens its page`() {
        show(SettingsSamples.default)

        compose.onNodeWithText("Large · White").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settings:subtitle-style").performClick()

        assertEquals(listOf("subtitle-style"), actions.calls)
    }

    @Test
    fun `the licences open as a list`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:licences").performScrollTo().performClick()

        compose.onNodeWithTag("sheet:choice:Coil").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag("sheet:choice:Coil").performClick()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
    }

    @Test
    fun `About offers the Backup page`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:backup").performScrollTo().performClick()

        assertEquals(listOf("backup"), actions.calls)
    }

    @Test
    fun `Back leaves Settings`() {
        show(SettingsSamples.default)

        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), actions.calls)
    }

    @Test
    fun `a problem is told once and then cleared`() {
        show(SettingsSamples.problem)
        compose.mainClock.advanceTimeBy(4_500)
        compose.waitForIdle()

        assertEquals(listOf("problemShown"), actions.calls)
    }

    private companion object {
        const val STRIP_SETTLED_MILLIS = 500L
    }
}
