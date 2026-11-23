package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.coroutines.flow.Flow

/** What one installed add-on said about a search. */
public sealed interface AddonSearchStatus {
    /** The add-on is still working on it. */
    public data object Searching : AddonSearchStatus

    /** The add-on answered with [count] titles (zero is an answer: nothing matched). */
    public data class Found(val count: Int) : AddonSearchStatus

    /** The add-on has no catalog that can be searched, so it was not asked. */
    public data object CannotSearch : AddonSearchStatus

    /** The add-on was asked and did not answer: it failed or took too long. */
    public data object DidNotAnswer : AddonSearchStatus
}

/** One line per add-on under the results, in the user's order (AIOStreams first). */
public data class AddonSearch(val addonName: String, val status: AddonSearchStatus)

/** A search catalog of [addon] that failed or took too long for the query: Search offers to ask it again. */
public data class MissedCatalog(val addon: Addon, val catalog: CatalogDefinition)

/** What the search screen shows for one query. */
public sealed interface SearchState {
    /** Nothing to search for: the field is empty or too short. The screen shows the recent searches. */
    public data object Idle : SearchState

    /**
     * The titles found so far for [query], merged over the add-ons. [movies] and [series] are in relevance order, the
     * same title from two add-ons once. [top] is the best match (an exact name beats the first result) and is also in
     * its list. [isSearching] is true while an add-on has yet to answer; [addons] says who answered what; [missed] are
     * the catalogs that were asked and did not answer, whose titles are missing (see [SearchRepository.retry]). People
     * are not searched: add-ons return titles only (the matches on a director's name carry no person), so there is no
     * honest person result to show.
     */
    public data class Results(
        val query: String,
        val movies: List<MetaPreview>,
        val series: List<MetaPreview>,
        val top: MetaPreview?,
        val addons: List<AddonSearch>,
        val isSearching: Boolean,
        val missed: List<MissedCatalog> = emptyList(),
    ) : SearchState {
        /** Nothing matched anywhere, and every add-on that could be asked has answered. */
        val isEmpty: Boolean
            get() = !isSearching && movies.isEmpty() && series.isEmpty()
    }
}

/** Search across the installed add-ons, and the searches the user made before. */
public interface SearchRepository {
    /**
     * Turns what the user types into results. A change to [queries] cancels the search in flight for the old one; the
     * query is searched only after it has rested for a moment, so typing "dune" asks once. An empty or one-letter query
     * is [SearchState.Idle] at once. Each add-on's answer is emitted as it arrives.
     */
    public fun results(queries: Flow<String>): Flow<SearchState>

    /**
     * [results] with what did not answer asked again: only its [SearchState.Results.missed] catalogs are asked, and
     * what they find joins the titles already there. What still does not answer stays in `missed`.
     */
    public suspend fun retry(results: SearchState.Results): SearchState.Results

    /**
     * Up to [MAX_SUGGESTIONS] alternatives to offer when [query] found nothing, best first (see [didYouMean]): from the
     * recent searches and the titles Velvet has met (cached catalog rows, the watchlist and what was watched).
     */
    public suspend fun suggestions(query: String): List<String>

    /** The queries the user searched for before, newest first. */
    public val recent: Flow<List<String>>

    /** Remembers [query] as the latest recent search (a repeat moves up; the list is capped). */
    public suspend fun remember(query: String): Outcome<Unit>

    /** Forgets [query] alone. */
    public suspend fun forget(query: String): Outcome<Unit>

    /** Forgets every recent search. */
    public suspend fun clearRecent(): Outcome<Unit>

    public companion object {
        /** How long a query rests before it is searched. */
        public const val DEBOUNCE_MILLIS: Long = 300

        /** Shorter queries are not searched. */
        public const val MIN_QUERY_LENGTH: Int = 2

        /** How many recent searches are kept. */
        public const val MAX_RECENT: Int = 10
    }
}
