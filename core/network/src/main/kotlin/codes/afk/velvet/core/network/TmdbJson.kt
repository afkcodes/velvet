package codes.afk.velvet.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val IMAGES = "https://image.tmdb.org/t/p/"

// TMDB's own sizes, the first at least as wide as what Velvet draws on a phone at 3x: a circle of 64 dp (185 px), the
// person page's picture (421 px wide) and a poster three to a line (342 px).
private const val SMALL_PHOTO = "w185"
private const val LARGE_PHOTO = "h632"
private const val POSTER = "w342"

/** How many of a video's cast are read: the billed ones, not every extra. */
private const val CAST_READ = 30

/** How many of a person's titles are read. */
private const val TITLES_READ = 100

private const val TALK_GENRE = 10_767
private const val NEWS_GENRE = 10_763
private val Themself = Regex("""(?i)^(self|himself|herself|themselves)\b""")
private val Year = Regex("""^\d{4}""")

// TMDB sends a great deal more than this: only what Velvet shows is read.

@Serializable internal data class CheckJson(val success: Boolean = false)

@Serializable internal data class FoundJson(val id: Int)

@Serializable
internal data class FindJson(
    @SerialName("movie_results") val movies: List<FoundJson> = emptyList(),
    @SerialName("tv_results") val series: List<FoundJson> = emptyList(),
) {
    fun id(kind: TmdbKind): Int? = (if (kind == TmdbKind.Movie) movies else series).firstOrNull()?.id
}

@Serializable
internal data class RoleJson(
    val character: String? = null,
    @SerialName("episode_count") val episodes: Int = 0,
)

/** A credit of a movie or an episode has one [character]; one of a whole series has its [roles]. */
@Serializable
internal data class CreditJson(
    val id: Int,
    val name: String = "",
    val character: String? = null,
    val roles: List<RoleJson> = emptyList(),
    @SerialName("profile_path") val photo: String? = null,
    val order: Int = Int.MAX_VALUE,
)

@Serializable
internal data class CreditsJson(
    val cast: List<CreditJson> = emptyList(),
    @SerialName("guest_stars") val guests: List<CreditJson> = emptyList(),
)

@Serializable
internal data class TitleJson(
    val id: Int,
    @SerialName("media_type") val mediaType: String = "",
    val title: String? = null,
    val name: String? = null,
    @SerialName("release_date") val released: String? = null,
    @SerialName("first_air_date") val firstAired: String? = null,
    @SerialName("poster_path") val poster: String? = null,
    val popularity: Double = 0.0,
    val character: String? = null,
    @SerialName("genre_ids") val genres: List<Int> = emptyList(),
    val adult: Boolean = false,
)

@Serializable internal data class TitlesJson(val cast: List<TitleJson> = emptyList())

@Serializable
internal data class PersonJson(
    val id: Int,
    val name: String = "",
    val biography: String? = null,
    @SerialName("profile_path") val photo: String? = null,
    @SerialName("combined_credits") val credits: TitlesJson = TitlesJson(),
)

@Serializable internal data class ExternalIdsJson(@SerialName("imdb_id") val imdbId: String? = null)

private fun String.picture(size: String): String = "$IMAGES$size$this"

private fun String?.orNothing(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** The cast as billed, then the guests of an episode, each person once. */
internal fun CreditsJson.toCredits(): List<TmdbCredit> =
    (cast.sortedBy { it.order } + guests.sortedBy { it.order })
        .filter { it.name.isNotBlank() }
        .distinctBy { it.id }
        .take(CAST_READ)
        .map { TmdbCredit(it.id, it.name.trim(), it.part(), it.photo?.picture(SMALL_PHOTO)) }

/** The character: in a whole series, the one they played in most episodes. */
private fun CreditJson.part(): String? =
    character.orNothing() ?: roles.sortedByDescending { it.episodes }.firstNotNullOfOrNull { it.character.orNothing() }

internal fun PersonJson.toPerson(): TmdbPerson =
    TmdbPerson(
        id,
        name.trim(),
        biography.orNothing(),
        photo?.picture(LARGE_PHOTO),
        credits.cast.filmography(),
    )

/**
 * What someone was in, most popular first, each title once. Appearing as themself is not a part (a talk show, the news,
 * an award ceremony): such titles are among the most popular there are and would crowd out the films. They are left out
 * unless there is nothing else, as for someone who presents documentaries.
 */
private fun List<TitleJson>.filmography(): List<TmdbTitle> {
    val titles = filterNot { it.adult }.filter { it.kind != null && it.label != null }
    val parts = titles.filterNot { it.isAsThemself }
    return parts
        .ifEmpty { titles }
        .sortedByDescending { it.popularity }
        .distinctBy { it.kind to it.id }
        .take(TITLES_READ)
        .mapNotNull { it.toTitle() }
}

private val TitleJson.isAsThemself: Boolean
    get() = TALK_GENRE in genres || NEWS_GENRE in genres || Themself.containsMatchIn(character.orEmpty())

private val TitleJson.kind: TmdbKind?
    get() =
        when (mediaType) {
            "movie" -> TmdbKind.Movie
            "tv" -> TmdbKind.Series
            else -> null
        }

private val TitleJson.label: String?
    get() = title.orNothing() ?: name.orNothing()

private fun TitleJson.toTitle(): TmdbTitle? {
    val kind = kind
    val label = label
    if (kind == null || label == null) return null
    val year = Year.find(released ?: firstAired ?: "")?.value?.toInt()
    return TmdbTitle(id, kind, label, year, poster?.picture(POSTER))
}
