package codes.afk.velvet.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Every state of Settings on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), and touch. It opens over Home with no tab bar.
 */
class SettingsPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions(addonPages = true)

    private fun show(state: SettingsUiState, name: String? = null) {
        showOnPoco { SettingsPhoneScreen(state, actions, { actions.calls += "back" }) }
        if (name != null) captureWindow(name)
    }

    @Test fun defaults() = show(SettingsSamples.default, "phone-settings-default")

    @Test fun chosen() = show(SettingsSamples.chosen, "phone-settings-chosen")

    @Test fun subtitlesOff() = show(SettingsSamples.subtitlesOff, "phone-settings-subtitles-off")

    @Test fun noAddons() = show(SettingsSamples.noAddons, "phone-settings-no-addons")

    @Test fun addOnsInTrouble() = show(SettingsSamples.trouble, "phone-settings-trouble")

    @Test fun couldNotSave() = show(SettingsSamples.problem, "phone-settings-problem")

    @Test
    fun scrolledToTheFoot() {
        show(SettingsSamples.default)
        compose.onNodeWithTag("settings:licences").performScrollTo()
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-settings-scrolled")
    }

    @Test
    fun qualityChoice() {
        show(SettingsSamples.chosen)
        compose.onNodeWithTag("settings:quality").performClick()
        compose.waitForIdle()
        captureWindow("phone-settings-quality-choice")
    }

    @Test
    fun `a value row opens its choice, and picking one calls the action and closes it`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:quality").performClick()
        compose.onNodeWithTag("option:1080p").performClick()

        assertEquals(listOf("quality:FullHd"), actions.calls)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `a language and the subtitle choices are picked the same way`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:audio-language").performClick()
        compose.onNodeWithTag("option:French").performClick()
        compose.onNodeWithTag("settings:subtitles").performScrollTo().performClick()
        compose.onNodeWithTag("option:Off").performClick()

        assertEquals(listOf("audio:fr", "subtitles:Off"), actions.calls)
    }

    @Test
    fun `a switch flips with a tap`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:frame-rate").performClick()
        compose.onNodeWithTag("settings:resume").performClick()

        assertEquals(listOf("frameRate:false", "resume:false"), actions.calls)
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
        compose.onNodeWithTag("option:Move up").performClick()
        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }
        compose.onNodeWithTag("option:Remove").performClick()
        compose.onNodeWithTag("settings:add").performClick()

        assertEquals(listOf("move:k2:up", "remove:k1", "add"), actions.calls)
    }

    @Test
    fun `the ends of the list cannot move further`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }

        compose.onNodeWithTag("option:Move up").assertDoesNotExist()
        compose.onNodeWithTag("option:Move down").assertIsDisplayed()
    }

    @Test
    fun `the licences open as a list`() {
        show(SettingsSamples.default)

        compose.onNodeWithTag("settings:licences").performScrollTo().performClick()

        compose.onNodeWithTag("option:Coil").assertIsDisplayed()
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
