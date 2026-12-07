package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaSummary
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.episodeLabel
import codes.afk.velvet.core.ui.formatRuntime
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList

private const val GENRES_SHOWN = 2
private const val RESUME = "Resume"
private val Year = Regex("""\d{4}""")

private fun List<String>.genreLine(): String? = take(GENRES_SHOWN).joinToString(", ").ifEmpty { null }

private fun Double.asRating(): String = String.format(Locale.US, "%.1f", this)

/** The year a title came out ("2024"), from what its add-on says of its release ("2024–"). */
private fun String.yearOf(): String? = Year.find(this)?.value

/** The hero for [target]; [info] is null until what the add-on's detail says has come. */
internal fun heroOf(target: HeroTarget, info: TitleInfo?): HeroUi =
    when (target) {
        is HeroTarget.Resume -> resumeHero(target.card, info)
        is HeroTarget.Title -> titleHero(target, info)
    }

private fun resumeHero(card: ContinueCardModel, info: TitleInfo?): HeroUi {
    val detail = info?.summary
    val video = detail?.video
    val code = episodeLabel(card.videoId)
    val genres = detail?.genres?.genreLine()
    return HeroUi(
        key = "${card.type.value}:${card.titleId}",
        type = card.type,
        titleId = card.titleId,
        resumeVideoId = card.videoId,
        name = card.name,
        backdrop = detail?.background ?: card.artwork,
        logo = detail?.logo,
        eyebrow = null,
        resumeLabel = RESUME,
        rating = detail?.imdbRating?.asRating(),
        year = detail?.releaseInfo?.yearOf(),
        // An episode's runtime is the episode's, which the time left already says.
        runtime = if (code == null) detail?.runtime?.let(::formatRuntime) else null,
        genres = genres,
        overview = video?.overview ?: detail?.description,
        timeLeft = card.timeLeft,
        poster = detail?.poster,
        resumeCode = code,
        // An episode says which, its name and what is left; a film its year, genres and what is left.
        facts =
            if (code != null) listOfNotNull(code, video?.title, card.timeLeft).toImmutableList()
            else listOfNotNull(detail?.releaseInfo?.yearOf(), genres, card.timeLeft).toImmutableList(),
    )
}

private fun titleHero(target: HeroTarget.Title, info: TitleInfo?): HeroUi {
    val title = target.title
    val detail = info?.summary
    return HeroUi(
        key = "${title.type.value}:${title.id}",
        type = title.type,
        titleId = title.id,
        resumeVideoId = target.resume?.videoId,
        name = title.name,
        // The catalog's own backdrop at once (Cinemeta lists it), so the stage is the same before and after the
        // detail comes and is baked once.
        backdrop = detail?.background ?: title.background ?: title.poster,
        logo = detail?.logo ?: title.logo,
        eyebrow = target.eyebrow,
        resumeLabel = target.resume?.let { RESUME },
        resumeCode = target.resume?.videoId?.let(::episodeLabel),
        rating = (detail?.imdbRating ?: title.imdbRating)?.asRating(),
        year = (detail?.releaseInfo ?: title.releaseInfo)?.yearOf(),
        runtime = lengthOf(title.type, detail),
        genres = (detail?.genres ?: title.genres).genreLine(),
        overview = detail?.description,
        timeLeft = target.resume?.timeLeft,
        poster = detail?.poster ?: title.poster,
    )
}

/**
 * How long a title is, for its facts: a film's runtime ("2 h 46 min"), a series' number of seasons ("2 seasons", its
 * specials not counted). Null while it is not known.
 */
internal fun lengthOf(type: ContentType, detail: MetaSummary?): String? =
    if (type == ContentType.Series) detail?.seasonCount?.let { if (it == 1) "1 season" else "$it seasons" }
    else detail?.runtime?.let(::formatRuntime)
