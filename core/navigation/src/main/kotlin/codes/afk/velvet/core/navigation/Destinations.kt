package codes.afk.velvet.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Every destination of phase 2. The app registers a destination's entry only once its screen exists. Keys carry plain
// strings (a content type is its protocol name), so they stay valid when the back stack is saved and restored. A
// stream's link is a secret and never rides in a key: the back stack is written to saved state.

/**
 * Adding add-ons. On the first run (the user has none yet) it is the root of the app and offers Settings and "Restore
 * from a backup"; with [another] it is opened over a page to add one more, and offers neither (Back returns).
 */
@Serializable public data class Setup(val another: Boolean = false) : NavKey

/** Home: the hero, continue watching and the catalog rows. */
@Serializable public data object Home : NavKey

/**
 * One title: [type] is the add-on protocol's name (`movie`, `series`), [id] the title's id. [cover] is the public
 * picture of the card that opened it (a poster or a still, never a stream's link): the page shows it until its own art
 * arrives. [sources] is a video whose sources open at once: the player's "Choose another".
 */
@Serializable
public data class Detail(
    val type: String,
    val id: String,
    val cover: String? = null,
    val sources: String? = null,
) : NavKey

/**
 * A person and what they were in (ADR 0019): [id] is TMDB's number for them. [name] and [photo], a public picture, are
 * what the cast showed: the page shows them until its own arrive.
 */
@Serializable public data class PersonPage(val id: Int, val name: String, val photo: String? = null) : NavKey

/** Search across the add-ons. */
@Serializable public data object Search : NavKey

/** The titles the user saved. */
@Serializable public data object Library : NavKey

/**
 * One catalog in full, filtered by genre: [addon] is the add-on's key (a hash, never its link), [type] the protocol's
 * name for the content type and [catalogId] the catalog's id. [genre] is the genre it opens on (a title page's "More
 * Drama"), null for all of it.
 */
@Serializable
public data class SeeAll(val addon: String, val type: String, val catalogId: String, val genre: String? = null) : NavKey

/** One add-on's own page: [addon] is its key (a hash, never its link). */
@Serializable public data class AddonPage(val addon: String) : NavKey

/** Add-ons, playback and about. */
@Serializable public data object Settings : NavKey

/**
 * Backing Velvet up into one locked file, and restoring from one (opened from Settings). With [restore] (from Setup's
 * "Restore from a backup") it goes straight to choosing the file to restore, as the page's own Restore row does.
 */
@Serializable public data class Backup(val restore: Boolean = false) : NavKey

/** How subtitles look, pushed over Settings from its Subtitles group. */
@Serializable public data object SubtitleStylePage : NavKey

/** The paper and the accent Velvet is drawn in, pushed over Settings from its Appearance row (the phone). */
@Serializable public data object AppearancePage : NavKey

/**
 * Every installed add-on with its status, and Add an add-on, pushed over Settings from its Add-ons row (the phone; on
 * TV the add-ons are a pane of Settings).
 */
@Serializable public data object AddonsPage : NavKey

/**
 * Playing one video: [videoId] is a movie id or an episode id such as `tt0903747:1:1`. The release Play picked (or the
 * one chosen in a title's sources) is handed over in memory, not through this key. [resume] is set when the viewer
 * tapped something that said it resumes (a Resume button, a continue-watching card): that tap was the answer, so the
 * player plays from the saved place without asking again.
 */
@Serializable
public data class Player(val type: String, val videoId: String, val title: String, val resume: Boolean = false) : NavKey
