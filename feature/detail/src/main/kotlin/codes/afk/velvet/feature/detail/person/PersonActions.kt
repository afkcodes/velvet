package codes.afk.velvet.feature.detail.person

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PersonTitle

/** Where the user can go from a person's page, supplied by the app: it owns the back stack. */
public class PersonNavigation(
    /** Opens the page of a title they were in, whose poster was [cover]. */
    public val onOpenTitle: (type: ContentType, id: String, cover: String?) -> Unit,
    /** Leaves the page. */
    public val onBack: () -> Unit,
)

/** Everything the user can do on a person's page. */
@Stable
internal interface PersonActions {
    /** Look up Velvet's id for [title], and open its page. */
    fun onOpen(title: PersonTitle)

    /** The viewer has been told why a title did not open. */
    fun onProblemShown()

    /** Look the person up again. */
    fun onRetry()

    /** Leave the page. */
    fun onBack()
}
