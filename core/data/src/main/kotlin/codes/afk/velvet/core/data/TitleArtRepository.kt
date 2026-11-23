package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.MetaStore
import codes.afk.velvet.core.model.MetaPreview
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * A title's own art for its card: the backdrop its title page opens on, and its logo (the owner's art cards,
 * 2026-11-23). Cinemeta's catalogs list both with every title; an add-on that lists neither (the sample add-on, the
 * watchlist's own records) has them from the title's detail.
 */
public interface TitleArtRepository {
    /**
     * [titles] with the backdrop and the logo each lacks filled in from the title's cached detail, at once; then, for a
     * title whose detail has never been fetched, from the add-ons, a few at a time (at most [MOST_LOOKED_UP] a call),
     * emitted again as each answers. Titles that have their art pass through untouched, in the same order.
     */
    public fun withArt(titles: List<MetaPreview>): Flow<List<MetaPreview>>

    public companion object {
        /** A list of titles asks the add-ons about this many at most: the cards a screen shows first. */
        public const val MOST_LOOKED_UP: Int = 12
    }
}

/** These rows with the art their cards show, every row's titles asked about together, first rows first. */
public fun HomeRows.withArt(art: TitleArtRepository): Flow<HomeRows> =
    art.withArt(rows.flatMap { it.items }).map { filled ->
        var at = 0
        copy(
            rows = rows.map { row -> row.copy(items = filled.subList(at, at + row.items.size).also { at += it.size }) }
        )
    }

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

/** What a title's detail says of its art. */
private class Art(val background: String?, val logo: String?)

// flatMapMerge: a few details asked for at once, each emitted as it answers.
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
internal class DefaultTitleArtRepository
@Inject
constructor(
    private val store: MetaStore,
    private val meta: MetaRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : TitleArtRepository {
    override fun withArt(titles: List<MetaPreview>): Flow<List<MetaPreview>> = flow {
        val lacking = titles.filter { it.lacksArt }
        val found = HashMap<String, Art>()
        lacking.forEach { title -> cached(title)?.let { found[title.artKey] = it } }
        emit(titles.filledFrom(found))
        lacking
            .filter { it.artKey !in found }
            .take(TitleArtRepository.MOST_LOOKED_UP)
            .asFlow()
            .flatMapMerge(AT_ONCE) { title -> flow { lookedUp(title)?.let { emit(title.artKey to it) } } }
            .collect { (key, art) ->
                found[key] = art
                emit(titles.filledFrom(found))
            }
    }
        .flowOn(io)

    private suspend fun cached(title: MetaPreview): Art? {
        val detail = (storage { store.get(title.type, title.id) } as? Outcome.Success)?.value?.value ?: return null
        return Art(detail.background, detail.logo)
    }

    /** The detail of a title never looked up, from the add-ons (and kept in the cache for the next time). */
    private suspend fun lookedUp(title: MetaPreview): Art? {
        val detail = (meta.meta(title.type, title.id).first() as? Outcome.Success)?.value ?: return null
        return Art(detail.background, detail.logo)
    }

    private companion object {
        /** Details asked for at once. */
        const val AT_ONCE = 4
    }
}

private val MetaPreview.lacksArt: Boolean
    get() = background == null || logo == null

private val MetaPreview.artKey: String
    get() = "${type.value}:$id"

/** These titles with what was [found] where they lacked it; a title's own art always wins. */
private fun List<MetaPreview>.filledFrom(found: Map<String, Art>): List<MetaPreview> = map { title ->
    val art = found[title.artKey]
    if (art == null || !title.lacksArt) title
    else title.copy(background = title.background ?: art.background, logo = title.logo ?: art.logo)
}
