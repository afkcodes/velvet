package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.continueFraction
import codes.afk.velvet.core.ui.continueLabel
import codes.afk.velvet.core.ui.episodeOf
import codes.afk.velvet.core.ui.formatRuntime
import codes.afk.velvet.core.ui.timeLeftLabel
import java.util.Locale

private const val GENRES_SHOWN = 2
private val Year = Regex("""\d{4}""")

/** The episode of [progress] in [info], when the add-on lists it. */
private fun episodeIn(progress: WatchProgress, info: TitleInfo?): Video? {
    val (season, episode) = episodeOf(progress.videoId) ?: return null
    return info?.detail?.videos?.let { videos ->
        videos.firstOrNull { it.id == progress.videoId }
            ?: videos.firstOrNull { it.season == season && it.episode == episode }
    }
}

/**
 * The card for something being watched. Before the add-on's detail arrives it shows the poster the progress remembers;
 * with it, the episode's still (or the title's backdrop).
 */
internal fun cardOf(progress: WatchProgress, info: TitleInfo?): ContinueCardModel {
    val title = progress.title
    return ContinueCardModel(
        videoId = progress.videoId,
        titleId = title.id,
        type = title.type,
        name = title.name,
        label = continueLabel(progress),
        timeLeft = timeLeftLabel(progress.position, progress.duration),
        fraction = continueFraction(progress),
        artwork = episodeIn(progress, info)?.thumbnail ?: info?.detail?.background ?: title.poster,
    )
}

private fun List<String>.genreLine(): String? = take(GENRES_SHOWN).joinToString(", ").ifEmpty { null }

private fun Double.asRating(): String = String.format(Locale.US, "%.1f", this)

/** The hero for [target]; [info] is null until the add-on's detail arrives. */
internal fun heroOf(target: HeroTarget, info: TitleInfo?): HeroUi =
    when (target) {
        is HeroTarget.Resume -> resumeHero(target.card, info)
        is HeroTarget.Title -> titleHero(target, info)
    }

private fun resumeHero(card: ContinueCardModel, info: TitleInfo?): HeroUi {
    val detail = info?.detail
    val episode = episodeOf(card.videoId)
    val video = detail?.videos?.firstOrNull { it.id == card.videoId }
    val code = episode?.let { (season, number) -> "S$season · E$number" }
    return HeroUi(
        key = "${card.type.value}:${card.titleId}",
        type = card.type,
        titleId = card.titleId,
        resumeVideoId = card.videoId,
        name = card.name,
        backdrop = detail?.background ?: card.artwork,
        logo = detail?.logo,
        logoIsDark = info?.logoIsDark ?: false,
        eyebrow = null,
        resumeLabel = listOfNotNull("Resume", code).joinToString(" "),
        rating = detail?.imdbRating?.asRating(),
        year = detail?.releaseInfo,
        // An episode's runtime is the episode's, which the time left already says.
        runtime = if (episode == null) detail?.runtime?.let(::formatRuntime) else null,
        genres = detail?.genres?.genreLine(),
        overview = video?.overview ?: detail?.description,
        timeLeft = card.timeLeft,
        poster = detail?.poster,
        meta = metaLine(card.type, detail?.genres.orEmpty(), detail?.releaseInfo, detail),
    )
}

private fun titleHero(target: HeroTarget.Title, info: TitleInfo?): HeroUi {
    val title = target.title
    val detail = info?.detail
    return HeroUi(
        key = "${title.type.value}:${title.id}",
        type = title.type,
        titleId = title.id,
        resumeVideoId = target.resume?.videoId,
        name = title.name,
        backdrop = detail?.background ?: title.poster,
        logo = detail?.logo,
        logoIsDark = info?.logoIsDark ?: false,
        eyebrow = target.eyebrow,
        resumeLabel = target.resume?.let { "Resume" },
        rating = (detail?.imdbRating ?: title.imdbRating)?.asRating(),
        year = detail?.releaseInfo ?: title.releaseInfo,
        runtime = detail?.runtime?.let(::formatRuntime),
        genres = (detail?.genres ?: title.genres).genreLine(),
        overview = detail?.description,
        timeLeft = target.resume?.timeLeft,
        poster = detail?.poster ?: title.poster,
        meta = metaLine(title.type, detail?.genres ?: title.genres, detail?.releaseInfo ?: title.releaseInfo, detail),
    )
}

/**
 * The phone hero's meta line, as the Home mock writes it: up to two genres, the year, then a movie's runtime or a
 * series' number of seasons, joined by " · ". Null when none of them is known.
 */
internal fun metaLine(type: ContentType, genres: List<String>, releaseInfo: String?, detail: MetaDetail?): String? {
    val length =
        if (type == ContentType.Series) detail?.seasonCount()?.let { if (it == 1) "1 season" else "$it seasons" }
        else detail?.runtime?.let(::formatRuntime)
    return listOfNotNull(
            genres.take(GENRES_SHOWN).joinToString(" · ").ifEmpty { null },
            releaseInfo?.let { Year.find(it)?.value },
            length,
        )
        .joinToString(" · ")
        .ifEmpty { null }
}

/** How many seasons a series has: its numbered seasons (specials, season 0, are not one); null when none are listed. */
private fun MetaDetail.seasonCount(): Int? =
    videos.mapNotNull { it.season }.filter { it > 0 }.distinct().size.takeIf { it > 0 }
