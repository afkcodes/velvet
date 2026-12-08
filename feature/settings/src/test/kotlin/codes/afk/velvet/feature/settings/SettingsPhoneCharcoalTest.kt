package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Settings on the phone on Charcoal with Moss, whose groups are cards as on Ink (ADR 0020, amended 2026-12-08): the
 * foot, a choice's sheet over the page, and twice the type. Ink's states, and the top on Charcoal, are
 * [SettingsPhoneTest]'s.
 */
class SettingsPhoneCharcoalTest : PocoScreenshotTest() {
    private val actions = RecordingActions(addonPages = true, backupPage = true, appearancePage = true)
    private lateinit var sheet: SheetState

    private fun show(state: SettingsUiState) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, Paper.Charcoal, Accent.Moss) {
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
    }

    /** The foot: Subtitles, Appearance (which says Charcoal and Moss) and About, each its card. */
    @Test
    fun scrolledToTheFoot() {
        show(SettingsSamples.charcoal)
        compose.onNodeWithTag("settings:list").performScrollToNode(hasTestTag("settings:licences"))
        compose.waitForIdle()
        captureWindow("phone-settings-scrolled-charcoal-moss")
    }

    /** Preferred quality's choices as the sheet over the cards, 4K ticked. */
    @Test
    fun qualityChoice() {
        show(SettingsSamples.chosen)
        compose.onNodeWithTag("settings:quality").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        captureWindow("phone-settings-quality-choice-charcoal-moss")
    }

    /** At twice the type the Add-ons row's amber summary goes under its words, inside its card. */
    @Test
    @Config(fontScale = 2f)
    fun largeType() {
        show(SettingsSamples.trouble)
        captureWindow("phone-settings-font-200-charcoal-moss")
    }
}
