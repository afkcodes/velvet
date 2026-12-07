package codes.afk.velvet.feature.settings.ui

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources

/**
 * The words of the settings rows, read from the app's resources. The rows are built by plain functions (not
 * composables, so the screens that take a `UiState` stay skippable); they get their text from here. A new one is made
 * when the language or any other setting of the device changes.
 */
@Immutable
internal class SettingsTexts(private val resources: Resources) {
    fun string(@StringRes id: Int): String = resources.getString(id)

    fun string(@StringRes id: Int, argument: String): String = resources.getString(id, argument)

    fun string(@StringRes id: Int, number: Int): String = resources.getString(id, number)

    fun string(@StringRes id: Int, first: String, second: String): String = resources.getString(id, first, second)

    /** The plural [id] said of [count] things ("1 needs setup", "2 need setup"), the count in it. */
    fun count(@PluralsRes id: Int, count: Int): String = resources.getQuantityString(id, count, count)
}

@Composable
internal fun rememberSettingsTexts(): SettingsTexts {
    // LocalResources changes with the configuration (language, font scale), so the rows are made again then.
    val resources = LocalResources.current
    return remember(resources) { SettingsTexts(resources) }
}
