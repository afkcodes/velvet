package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType

/** Where the user can go from a title's page, supplied by the app: it owns the back stack and the other apps. */
public class DetailNavigation(
    /**
     * Opens the player for [videoId] (a movie, or an episode of [title]): its release has already been handed over, so
     * nothing but the video's names rides in the key. [resume] is true when the viewer tapped Resume, which needs no
     * second question in the player.
     */
    public val onOpenPlayer: (type: String, videoId: String, title: String, resume: Boolean) -> Unit,
    /** Opens the page of another title ("More Drama"), whose card showed [cover]. */
    public val onOpenTitle: (type: ContentType, id: String, cover: String?) -> Unit,
    /** Opens the page of someone in the title's cast, whose tile showed their name and picture. */
    public val onOpenPerson: (person: CastMember) -> Unit,
    /** Opens the trailer, a YouTube id already checked to be one, outside the app. */
    public val onOpenTrailer: (youtubeId: String) -> Unit,
    /** Leaves the page. */
    public val onBack: () -> Unit,
    /** Opens all of [catalog] on [genre], or null while the app has no such page: "More" then shows no "See all". */
    public val onSeeAll: ((catalog: CatalogKey, genre: String) -> Unit)? = null,
)
