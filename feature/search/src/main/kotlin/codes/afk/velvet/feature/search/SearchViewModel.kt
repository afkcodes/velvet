package codes.afk.velvet.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.data.AddonSearch
import codes.afk.velvet.core.data.AddonSearchStatus
import codes.afk.velvet.core.data.SearchRepository
import codes.afk.velvet.core.data.SearchState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

@HiltViewModel
internal class SearchViewModel @Inject constructor(private val search: SearchRepository) : ViewModel() {
    private val query = MutableStateFlow("")

    // Idle until the repository has settled on a query that is worth searching: the field itself never waits.
    private val results = search.results(query).onStart { emit(SearchState.Idle) }

    val state: StateFlow<SearchUiState> =
        combine(query, search.recent, results) { query, recent, results ->
                SearchUiState(query, recent.toImmutableList(), results.toContent(query))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SearchUiState())

    /** The text of the field changed (typed, pasted, or built from the TV's letter grid). */
    fun onQueryChange(text: String) {
        query.value = text
    }

    /** The field was emptied with its clear button. */
    fun onClear() {
        query.value = ""
    }

    /** The viewer submitted the query (the keyboard's search key, or OK on the TV's grid): it becomes a recent one. */
    fun onSubmit() {
        remember(query.value)
    }

    /** A title was opened from the results: the query that found it is worth keeping. */
    fun onOpenResult() {
        remember(query.value)
    }

    /** A recent search was chosen: it fills the field and searches again. */
    fun onRecent(text: String) {
        query.value = text
        remember(text)
    }

    fun onForgetRecent(text: String) {
        viewModelScope.launch { search.forget(text) }
    }

    fun onClearRecent() {
        viewModelScope.launch { search.clearRecent() }
    }

    private fun remember(text: String) {
        viewModelScope.launch { search.remember(text) }
    }
}

/**
 * The screen's content for what the repository says about [typed], the text in the field. A result that belongs to an
 * older query (the field has moved on while the repository debounces) is not shown as the answer to this one.
 */
private fun SearchState.toContent(typed: String): SearchContent =
    when (this) {
        // The repository waits for the typing to settle, so a query that will be searched shows as searching meanwhile.
        SearchState.Idle ->
            if (typed.trim().length >= SearchRepository.MIN_QUERY_LENGTH) SearchContent.Searching
            else SearchContent.Idle
        is SearchState.Results ->
            when {
                query != typed.trim() -> SearchContent.Searching
                isEmpty -> SearchContent.Empty(addons.map { it.toLine() }.toImmutableList())
                isSearching && movies.isEmpty() && series.isEmpty() -> SearchContent.Searching
                else ->
                    SearchContent.Found(
                        top = top,
                        movies = movies.toImmutableList(),
                        series = series.toImmutableList(),
                        lines = addons.map { it.toLine() }.toImmutableList(),
                        isSearching = isSearching,
                    )
            }
    }

private fun AddonSearch.toLine(): AddonLine =
    when (val found = status) {
        AddonSearchStatus.Searching -> AddonLine(addonName, AddonLineStatus.Searching)
        is AddonSearchStatus.Found -> AddonLine(addonName, AddonLineStatus.Found, found.count)
        AddonSearchStatus.CannotSearch -> AddonLine(addonName, AddonLineStatus.CannotSearch)
        AddonSearchStatus.DidNotAnswer -> AddonLine(addonName, AddonLineStatus.DidNotAnswer)
    }
