package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.data.GenreTitles
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.ui.formatRuntime
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList

private val Year = Regex("""\d{4}""")
private const val STARRING_SHOWN = 3
private const val STARRING = "Starring"
private const val MORE_SHOWN = 20

private fun Double.asRating(): String = String.format(Locale.US, "%.1f", this)

private fun String.nonBlank(): String? = trim().takeIf { it.isNotEmpty() }

private fun List<String>.names(): List<String> = mapNotNull { it.nonBlank() }.distinct()

/** "Movie", "Series", or the add-on's own type with a capital ("Anime"). */
internal fun kickerOf(type: ContentType): String =
    when (type) {
        ContentType.Movie -> "Movie"
        ContentType.Series -> "Series"
        else -> type.value.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

/**
 * The top of the page for [detail]. [logoIsDark] is null until the logo has been looked at. The facts are the year,
 * then a movie's runtime ("2 h 47 min") or a series' seasons ("2 seasons"), then the first genre.
 */
internal fun titleUiOf(detail: MetaDetail, logoIsDark: Boolean?): TitleUi {
    val length =
        if (detail.type == ContentType.Series) {
            numberedEpisodes(detail)
                .map { it.season }
                .filter { it != SPECIALS }
                .distinct()
                .size
                .takeIf { it > 0 }
                ?.let { if (it == 1) "1 season" else "$it seasons" }
        } else {
            detail.runtime?.nonBlank()?.let(::formatRuntime)
        }
    val year = detail.releaseInfo?.let { Year.find(it)?.value } ?: detail.released?.atZone(ZoneOffset.UTC)?.year
    return TitleUi(
        name = detail.name,
        kicker = kickerOf(detail.type),
        logo = detail.logo,
        logoIsDark = if (detail.logo == null) false else logoIsDark,
        art = detail.background ?: detail.poster,
        poster = detail.poster,
        rating = detail.imdbRating?.takeIf { it > 0.0 }?.asRating(),
        facts = listOfNotNull(year?.toString(), length, detail.genres.names().firstOrNull()).toImmutableList(),
    )
}

/**
 * The story and the people. A movie names its director, its stars and its writers; a series its stars and its genres
 * (its directors change from episode to episode). A part the add-on did not give is left out.
 */
internal fun aboutOf(detail: MetaDetail): AboutUi {
    val stars = detail.cast.names().take(STARRING_SHOWN)
    val facts =
        if (detail.type == ContentType.Series) {
            listOfNotNull(fact(STARRING, STARRING, stars), fact("Genre", "Genres", detail.genres.names()))
        } else {
            listOfNotNull(
                fact("Director", "Directors", detail.directors.names()),
                fact(STARRING, STARRING, stars),
                fact("Writer", "Writers", detail.writers.names()),
            )
        }
    return AboutUi(detail.description?.nonBlank(), facts.toImmutableList())
}

/** What the page says beside the [cast]'s row: without the line of who stars in it, which the row would repeat. */
internal fun AboutUi.beside(cast: CastUi?): AboutUi =
    if (cast == null) this else copy(facts = facts.filterNot { it.label == STARRING }.toImmutableList())

private fun fact(one: String, many: String, names: List<String>): FactUi? =
    if (names.isEmpty()) null else FactUi(if (names.size == 1) one else many, names.joinToString(", "))

/** The first genre of a movie, whose catalog "More <genre>" shows; null for a series or a movie without genres. */
internal fun moreGenreOf(detail: MetaDetail): String? =
    detail.genres.names().firstOrNull().takeIf { detail.type == ContentType.Movie }

/**
 * "More Drama": the titles of [genre] the add-ons [found], without the title [id] itself, and the catalog they came
 * from for "See all"; null when nothing is left.
 */
internal fun moreOf(genre: String, found: GenreTitles?, id: String): MoreUi? {
    val others = found?.titles.orEmpty().filter { it.id != id }.distinctBy { it.id }.take(MORE_SHOWN)
    if (found == null || others.isEmpty()) return null
    return MoreUi(genre, "More $genre", others.toImmutableList(), SeeAllTarget(found.catalog, found.genre))
}

/**
 * What the sources are for: the title for a movie; for an episode "S2 · E3 · Who Is Alive?" (its season, number and
 * title as far as the add-on gave one), and "Special 1 · Title" for a special. The title's own name is not repeated:
 * the page is its.
 */
internal fun subjectOf(detail: MetaDetail, videoId: String?): String {
    val episode =
        videoId?.let { id -> numberedEpisodes(detail).firstOrNull { it.video.id == id } } ?: return detail.name
    val place =
        if (episode.season == SPECIALS) "Special ${episode.number}" else "S${episode.season} · E${episode.number}"
    val title = episode.video.title.trim().takeIf { it.isNotEmpty() && it != episode.video.id }
    return listOfNotNull(place, title).joinToString(" · ")
}
