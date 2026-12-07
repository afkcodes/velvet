package codes.afk.velvet.feature.settings

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Backup in TV's Settings: the last row of About, as on the phone. OK opens the Backup page, and Back from it brings
 * focus back to the row (the app's navigation keeps Settings' saved state while the page is over it, as here).
 */
@OptIn(ExperimentalTestApi::class)
class SettingsTvBackupTest : TvScreenshotTest() {
    private val actions = RecordingActions(backupPage = true)
    private val bar = persistentListOf(TopDestination.Home, TopDestination.Settings)
    private var page by mutableStateOf("settings")

    private fun show() {
        compose.setContent {
            val pages = rememberSaveableStateHolder()
            if (page == "settings") {
                pages.SaveableStateProvider("settings") { SettingsTvScreen(SettingsSamples.default, bar, actions, {}) }
            } else {
                Box(Modifier.fillMaxSize().focusable().testTag("screen:backup"))
            }
        }
        compose.waitForIdle()
    }

    private fun key(keys: List<Key>) {
        keys.forEach { key ->
            compose.onNodeWithTag("screen:settings").performKeyInput { pressKey(key) }
            compose.waitForIdle()
        }
    }

    /**
     * From the first category: down to About, into its rows (Right enters them at the first, Version), down to the
     * licences and down again to Backup, the last row.
     */
    private fun toBackupRow() {
        key(List(4) { Key.DirectionDown })
        key(listOf(Key.DirectionRight))
        compose.onNodeWithTag("settings:version").assertIsFocused()
        key(listOf(Key.DirectionDown))
        compose.onNodeWithTag("settings:licences").assertIsFocused()
        key(listOf(Key.DirectionDown))
    }

    @Test
    fun aboutEndsWithBackupAndOkOpensIt() {
        show()
        toBackupRow()
        compose.onNodeWithTag("settings:backup").assertIsFocused()
        capture("tv-settings-about-backup")

        key(listOf(Key.DirectionCenter))

        assertEquals(listOf("backup"), actions.calls)
    }

    @Test
    fun backFromTheBackupPageBringsFocusBackToItsRow() {
        show()
        toBackupRow()
        key(listOf(Key.DirectionCenter))

        compose.runOnIdle { page = "backup" }
        compose.waitForIdle()
        compose.runOnIdle { page = "settings" }
        compose.waitForIdle()

        compose.onNodeWithTag("settings:backup").assertIsFocused()
    }

    @Test
    fun settingsOpenedAfreshStillStartsOnTheFirstCategory() {
        show()
        compose.onNodeWithTag("settings:category:Addons").assertIsFocused()
    }
}
