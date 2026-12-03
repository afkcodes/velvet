package codes.afk.velvet.core.model

// People and what they were in, as TMDB has them (ADR 0019). The ids are TMDB's own numbers; pictures are public links.

/** Someone in a film, a series or an episode. [character] is null when TMDB names none; so is [photo]. */
public data class CastMember(val personId: Int, val name: String, val character: String?, val photo: String?)

/** A person: their [photo], a short [biography], and the films and shows they were in, most popular first. */
public data class Person(
    val id: Int,
    val name: String,
    val biography: String?,
    val photo: String?,
    val titles: List<PersonTitle>,
)

/**
 * A film or show a person was in, by TMDB's [tmdbId]: Velvet's own titles go by IMDb id, which is asked for only when
 * one is opened.
 */
public data class PersonTitle(
    val tmdbId: Int,
    val type: ContentType,
    val name: String,
    val year: Int?,
    val poster: String?,
)
