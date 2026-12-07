package codes.afk.velvet.feature.settings.addons

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import codes.afk.velvet.feature.settings.AddonListActions
import codes.afk.velvet.feature.settings.AddonRow
import kotlinx.collections.immutable.ImmutableList

/**
 * The phone's Add-ons page: every installed add-on in the viewer's order ([addons] is null until the stored list is
 * read, so the page never says "none" of add-ons it has not read yet), and whether a move or a removal just failed.
 */
@Immutable
internal data class AddonsUiState(
    val addons: ImmutableList<AddonRow>? = null,
    val couldNotChange: Boolean = false,
)

/**
 * Everything the viewer can do on the Add-ons page, as the screen calls it: what Settings' add-on rows did (open one's
 * page, add, move, remove), and say that the problem was told. The route implements it with the ViewModel and the app's
 * navigation; a test implements it by recording.
 */
@Stable
internal interface AddonsActions : AddonListActions {
    fun onOpenAddon(key: String)

    fun onProblemShown()
}
