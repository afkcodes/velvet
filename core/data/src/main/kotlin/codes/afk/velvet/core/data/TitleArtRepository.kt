package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.MetaSummary
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** What a title's detail says of the art its card shows: the backdrop its title page opens on, and its logo. */
public data class CardArt(val background: String?, val logo: String?)

/**
 * A title's own art for its card: the backdrop its title page opens on, and its logo (the owner's art cards,
 * 2026-11-23). Cinemeta's catalogs list both with every title; an add-on that lists neither (the sample add-on, the
 * watchlist's own records) has them from the title's detail, read without its episodes ([MetaRepository.summary]).
 */
public interface TitleArtRepository {
    /**
     * [titles] with the backdrop and the logo each lacks filled in from what is known of the title (in memory, or its
     * cached detail), at once; then, for the first [MOST_LOOKED_UP] titles lacking art that are not known, from the
     * add-ons, a few at a time, emitted again as each answers. Titles that have their art pass through untouched, in
     * the same order. The titles looked up are always the first ones lacking art, so asking again about the same list
     * (as it is emitted anew) asks nobody again.
     */
    public fun withArt(titles: List<MetaPreview>): Flow<List<MetaPreview>>

    /** The art of each of [titles] that lacks some and is known without asking an add-on, by [artKey]. */
    public suspend fun knownArt(titles: List<MetaPreview>): Map<String, CardArt>

    /** The art of [title] from its detail, asking the add-ons when it is not known; null when nobody can say. */
    public suspend fun artOf(title: MetaPreview): CardArt?

    public companion object {
        /** A list of titles asks the add-ons about this many at most: the cards a screen shows first. */
        public const val MOST_LOOKED_UP: Int = 12
    }
}

/** True when the title's card lacks its backdrop or its logo, which its detail may have. */
public val MetaPreview.lacksArt: Boolean
    get() = background == null || logo == null

/** What [TitleArtRepository] knows this title's art by. */
public val MetaPreview.artKey: String
    get() = "${type.value}:$id"

/** This title with what [art] has where it lacks it; a title's own art always wins. */
public fun MetaPreview.filledWith(art: CardArt?): MetaPreview =
    if (art == null || !lacksArt) this else copy(background = background ?: art.background, logo = logo ?: art.logo)

/** These results with the art their cards show; anything but results as it is. */
public fun SearchState.withArt(art: TitleArtRepository): Flow<SearchState> {
    val results = this as? SearchState.Results ?: return flowOf(this)
    return art.withArt(results.movies + results.series).map { filled ->
        val movies = filled.subList(0, results.movies.size)
        val series = filled.subList(results.movies.size, filled.size)
        val top = results.top?.let { top -> filled.firstOrNull { it.id == top.id && it.type == top.type } ?: top }
        results.copy(movies = movies, series = series, top = top)
    }
}

private fun MetaSummary.art(): CardArt = CardArt(background, logo)

// flatMapMerge: a few details asked for at once, each emitted as it answers.
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
internal class DefaultTitleArtRepository
@Inject
constructor(private val meta: MetaRepository, @IoDispatcher private val io: CoroutineDispatcher) : TitleArtRepository {
    override fun withArt(titles: List<MetaPreview>): Flow<List<MetaPreview>> = flow {
        val found = HashMap(knownArt(titles))
        emit(titles.filledFrom(found))
        titles
            .filter { it.lacksArt }
            .distinctBy { it.artKey }
            .take(TitleArtRepository.MOST_LOOKED_UP)
            .filter { it.artKey !in found }
            .asFlow()
            .flatMapMerge(AT_ONCE) { title -> flow { artOf(title)?.let { emit(title.artKey to it) } } }
            .collect { (key, art) ->
                found[key] = art
                emit(titles.filledFrom(found))
            }
    }
        .flowOn(io)

    override suspend fun knownArt(titles: List<MetaPreview>): Map<String, CardArt> = buildMap {
        titles
            .filter { it.lacksArt }
            .distinctBy { it.artKey }
            .forEach { title -> meta.knownSummary(title.type, title.id)?.let { put(title.artKey, it.art()) } }
    }

    override suspend fun artOf(title: MetaPreview): CardArt? = meta.summary(title.type, title.id)?.art()

    private companion object {
        /** Details asked for at once. */
        const val AT_ONCE = 4
    }
}

/** These titles with what was [found] where they lacked it. */
private fun List<MetaPreview>.filledFrom(found: Map<String, CardArt>): List<MetaPreview> = map {
    it.filledWith(found[it.artKey])
}
