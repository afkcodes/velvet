package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.ui.phone.CHOICE_SHEET
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Every state of Settings on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets), on Ink
 * and on Paper, and touch. It opens over Home with no tab bar, under the app's one sheet.
 */
class SettingsPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions(addonPages = true, backupPage = true, appearancePage = true)
    private lateinit var sheet: SheetState

    private fun show(
        state: SettingsUiState,
        name: String? = null,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, accent) {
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

    /** Brings the row tagged [tag], or the words [text], into view: the list builds only the rows on screen. */
    private fun scrollTo(tag: String): SemanticsNodeInteraction =
        compose.onNodeWithTag("settings:list").performScrollToNode(hasTestTag(tag)).let { compose.onNodeWithTag(tag) }

    private fun scrollToText(text: String): SemanticsNodeInteraction =
        compose.onNodeWithTag("settings:list").performScrollToNode(hasText(text)).let { compose.onNodeWithText(text) }

    @Test fun defaults() = show(SettingsSamples.default, "phone-settings-default")

    @Test fun onPaper() = show(SettingsSamples.default, "phone-settings-paper-azure", Paper.Paper, Accent.Azure)

    @Test fun onCharcoal() = show(SettingsSamples.trouble, "phone-settings-charcoal-moss", Paper.Charcoal, Accent.Moss)

    @Test fun chosen() = show(SettingsSamples.chosen, "phone-settings-chosen")

    @Test fun subtitlesOff() = show(SettingsSamples.subtitlesOff, "phone-settings-subtitles-off")

    @Test fun noAddons() = show(SettingsSamples.noAddons, "phone-settings-no-addons")

    @Test fun addOnsInTrouble() = show(SettingsSamples.trouble, "phone-settings-trouble")

    @Test fun couldNotSave() = show(SettingsSamples.problem, "phone-settings-problem")

    @Test
    fun `rows off the screen are not built until the page is scrolled to them`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:list").assertExists()
        compose.onNodeWithTag("settings:licences").assertDoesNotExist()

        scrollTo("settings:licences").assertIsDisplayed()
    }

    @Test
    fun scrolledToTheFoot() {
        show(SettingsSamples.default)
        scrollTo("settings:licences")
        compose.waitForIdle()
        captureWindow("phone-settings-scrolled")
    }

    @Test
    fun scrolledOnPaper() {
        show(SettingsSamples.default, paper = Paper.Paper, accent = Accent.Teal)
        scrollTo("settings:clear-storage")
        compose.waitForIdle()
        captureWindow("phone-settings-paper-scrolled")
    }

    @Test
    fun `Appearance says the paper and the accent, and opens its page`() {
        show(SettingsSamples.chosen)

        scrollToText("Charcoal · Azure").assertIsDisplayed()
        compose.onNodeWithTag("settings:appearance").performClick()

        assertEquals(listOf("appearance"), actions.calls)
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
        scrollTo("settings:step-down").performClick()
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
        scrollTo("settings:licences").performClick()
        compose.waitForIdle()
        captureWindow("phone-settings-licences-choice")
    }

    @Test
    fun `a language and the subtitle choices are picked the same way`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:audio-language").performClick()
        compose.onNodeWithTag("sheet:choice:French").performClick()
        scrollTo("settings:subtitles").performClick()
        compose.onNodeWithTag("sheet:choice:Off").performClick()

        assertEquals(listOf("audio:fr", "subtitles:Off"), actions.calls)
    }

    @Test
    fun `When the connection can't keep up says the choice, and picking another calls the action`() {
        show(SettingsSamples.default)

        scrollTo("settings:step-down").assertIsDisplayed()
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
        scrollTo("settings:intro-timings").performClick()

        assertEquals(listOf("frameRate:false", "askBeforeResuming:false", "introTimings:false"), actions.calls)
    }

    /** Buffer on storage and Clear, at the foot of Playback. */
    @Test
    fun storageBuffer() {
        show(SettingsSamples.default)
        scrollTo("settings:clear-storage")
        compose.waitForIdle()
        captureWindow("phone-settings-storage")
    }

    /** While a film plays (picture-in-picture), Clear says why it can't. */
    @Test
    fun storageBufferWhilePlaying() {
        show(SettingsSamples.playing)
        scrollTo("settings:clear-storage")
        compose.waitForIdle()
        captureWindow("phone-settings-storage-playing")
    }

    /** The storage buffer's sizes as the sheet, 2 GB ticked. */
    @Test
    fun storageChoice() {
        show(SettingsSamples.default)
        scrollTo("settings:storage-buffer").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        captureWindow("phone-settings-storage-choice")
    }

    @Test
    fun `Buffer on storage raises its sheet, and picking a size calls the action and lowers it`() {
        show(SettingsSamples.default)

        scrollTo("settings:storage-buffer").performClick()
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
        scrollToText("1.2 GB").assertIsDisplayed()
        compose.onNodeWithTag("settings:clear-storage").performClick()
        assertEquals(listOf("clearStorage"), actions.calls)
    }

    @Test
    fun `Clear says why it can't while a film plays`() {
        show(SettingsSamples.playing)

        scrollToText("Not while a film plays").assertIsDisplayed()
        compose.onNodeWithTag("settings:clear-storage").performClick()

        assertEquals(emptyList<String>(), actions.calls)
    }

    /** Parallel downloading's choices, Automatic ticked. */
    @Test
    fun parallelChoice() {
        show(SettingsSamples.default)
        scrollTo("settings:parallel-downloading").performClick()
        compose.waitForIdle()
        captureWindow("phone-settings-parallel-choice")
    }

    @Test
    fun `Parallel downloading says Automatic, and picking Off calls the action`() {
        show(SettingsSamples.default)

        scrollTo("settings:parallel-downloading").assertIsDisplayed()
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
    fun `the add-ons are one row, which says how many are connected and opens their page`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addons").assertIsDisplayed()
        compose.onNodeWithText("3 connected").assertIsDisplayed()
        compose.onNodeWithTag("settings:addon/k1").assertDoesNotExist()
        compose.onNodeWithTag("settings:add").assertDoesNotExist()
        compose.onNodeWithTag("settings:cast-key").assertIsDisplayed()

        compose.onNodeWithTag("settings:addons").performClick()

        assertEquals(listOf("addons"), actions.calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `the Add-ons row says what needs attention instead`() {
        show(SettingsSamples.trouble)

        compose.onNodeWithText("2 not answering").assertIsDisplayed()
        compose.onNodeWithText("3 connected").assertDoesNotExist()
    }

    @Test
    fun `with no add-on the row says none yet, and still opens their page`() {
        show(SettingsSamples.noAddons)

        compose.onNodeWithText("None yet").assertIsDisplayed()
        compose.onNodeWithTag("settings:addons").performClick()

        assertEquals(listOf("addons"), actions.calls)
    }

    /** At twice the type, the Add-ons row and its amber summary still fit their line. */
    @Test @Config(fontScale = 2f) fun largeType() = show(SettingsSamples.trouble, "phone-settings-font-200")

    @Test
    fun `Subtitle style says the size and colour, and opens its page`() {
        show(SettingsSamples.default)

        scrollToText("Large · White").assertIsDisplayed()
        compose.onNodeWithTag("settings:subtitle-style").performClick()

        assertEquals(listOf("subtitle-style"), actions.calls)
    }

    @Test
    fun `the licences open as a list`() {
        show(SettingsSamples.default)

        scrollTo("settings:licences").performClick()

        compose.onNodeWithTag("sheet:choice:Coil").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag("sheet:choice:Coil").performClick()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
    }

    @Test
    fun `About offers the Backup page`() {
        show(SettingsSamples.default)

        scrollTo("settings:backup").performClick()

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
}
