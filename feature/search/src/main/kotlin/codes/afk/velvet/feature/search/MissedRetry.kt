package codes.afk.velvet.feature.search

import codes.afk.velvet.core.data.SearchRepository
import codes.afk.velvet.core.data.SearchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Try again under the results: asks the catalogs that did not answer again ([SearchRepository.retry]) and shows what it
 * found in place of the results it was pressed on, for as long as that query is the one shown.
 */
internal class MissedRetry(private val search: SearchRepository, private val scope: CoroutineScope) {
    private val retried = MutableStateFlow<SearchState.Results?>(null)
    private val asking = MutableStateFlow(false)

    /** The results the screen was last built from: what Try again asks again. */
    private var shown: SearchState = SearchState.Idle

    /** True while the missed catalogs are being asked again. */
    val retrying: StateFlow<Boolean>
        get() = asking

    /** [results] with the retry's answer in place of its query's own, once that query has settled. */
    fun over(results: Flow<SearchState>): Flow<SearchState> =
        combine(results, retried) { found, again -> again?.takeIf { found.isReplacedBy(it) } ?: found }
            .onEach { state ->
                shown = state
                if (retried.value?.isStale(state) == true) retried.value = null
            }

    /** Asks again what did not answer in the results shown, once at a time; nothing when nothing is missed. */
    fun retry() {
        val current = shown as? SearchState.Results ?: return
        if (current.missed.isEmpty() || !asking.compareAndSet(expect = false, update = true)) return
        scope.launch {
            try {
                retried.value = search.retry(current)
            } finally {
                asking.value = false
            }
        }
    }
}

private fun SearchState.isReplacedBy(again: SearchState.Results): Boolean =
    this is SearchState.Results && !isSearching && query == again.query

/** A retry belongs to its query: it is forgotten when the screen has moved on to another, or to none. */
private fun SearchState.Results.isStale(now: SearchState): Boolean = now !is SearchState.Results || now.query != query
