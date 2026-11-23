package codes.afk.velvet.feature.home.seeall

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.model.MetaPreview

/**
 * Everything the user can do on the see-all screen, as the screens call it. The route implements it with the ViewModel
 * and the app's navigation; a test implements it by recording.
 */
@Stable
internal interface SeeAllActions : CardMenuControls {
    /** A genre was chosen; null is "All". */
    fun onSelectGenre(genre: String?)

    /** The grid shows its item [lastVisibleIndex]: near the end, the next page is fetched. */
    fun onVisible(lastVisibleIndex: Int)

    /** Ask again for the page that did not come. */
    fun onRetry()

    /** A title was chosen. */
    fun onOpen(title: MetaPreview)

    fun onBack()
}
