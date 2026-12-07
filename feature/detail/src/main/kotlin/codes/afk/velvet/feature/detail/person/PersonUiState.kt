package codes.afk.velvet.feature.detail.person

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PersonTitle
import kotlinx.collections.immutable.ImmutableList

/** A person's page: their name and picture, known from the cast that led here, and then the rest. */
@Immutable
internal data class PersonUiState(
    val name: String,
    val photo: String?,
    val content: PersonContent = PersonContent.Loading,
    /** The title tapped, while Velvet's id for it is looked up. */
    val opening: PersonTitle? = null,
    /** The title to open now, which the screen does once and then reports. */
    val open: OpenTitle? = null,
    /** Why the title tapped did not open; null once the viewer has been told. */
    val problem: PersonProblem? = null,
)

/** What is known of the person. */
@Immutable
internal sealed interface PersonContent {
    data object Loading : PersonContent

    /**
     * They could not be looked up; the page offers to try again. [refused]: TMDB no longer takes the viewer's token (or
     * it was removed), which trying again alone will not mend.
     */
    data class Failed(val refused: Boolean = false) : PersonContent

    /** A few words about them, and what they were in, most popular first. */
    data class Loaded(val biography: String?, val titles: ImmutableList<PersonTitle>) : PersonContent
}

/**
 * A title by the id Velvet's page for it goes by, and the poster tapped: its picture ([cover]) and which of the
 * person's titles it stands for ([from], their [key]), whose poster flies into the page's hero.
 */
@Immutable internal data class OpenTitle(val type: ContentType, val id: String, val cover: String?, val from: String)

/** Why a title did not open. */
internal enum class PersonProblem {
    /** It has no IMDb id, which is how the add-ons know titles. */
    NotOnImdb,

    /** Its id could not be looked up. */
    CouldNotOpen,
}

/** One title of a person's, apart from every other: TMDB numbers its movies and its series separately. */
internal val PersonTitle.key: String
    get() = "${type.value}:$tmdbId"
