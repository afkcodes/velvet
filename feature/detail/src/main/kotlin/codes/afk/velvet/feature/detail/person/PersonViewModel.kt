package codes.afk.velvet.feature.detail.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CastRepository
import codes.afk.velvet.core.model.PersonTitle
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The person the page is for: TMDB's [id], with the [name] and [photo] the cast showed. */
internal data class PersonRequest(val id: Int, val name: String, val photo: String?)

/**
 * A person's page. They are looked up once, as the page opens; a title's own id is asked for only when its poster is
 * tapped, and a second tap while one is being asked for takes its place.
 */
@HiltViewModel(assistedFactory = PersonViewModel.Factory::class)
internal class PersonViewModel
@AssistedInject
constructor(@Assisted private val request: PersonRequest, private val casts: CastRepository) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: PersonRequest): PersonViewModel
    }

    private val page = MutableStateFlow(PersonUiState(request.name, request.photo))
    private var loading: Job? = null
    private var opening: Job? = null

    val state: StateFlow<PersonUiState> = page.asStateFlow()

    init {
        load()
    }

    private fun load() {
        loading?.cancel()
        page.update { it.copy(content = PersonContent.Loading) }
        loading = viewModelScope.launch {
            val person = casts.person(request.id)
            page.update {
                when (person) {
                    is Outcome.Success ->
                        it.copy(
                            name = person.value.name.ifEmpty { it.name },
                            photo = person.value.photo ?: it.photo,
                            content =
                                PersonContent.Loaded(
                                    person.value.biography,
                                    person.value.titles.toImmutableList(),
                                ),
                        )
                    is Outcome.Failure ->
                        it.copy(content = PersonContent.Failed(person.error == DomainError.Unauthorized))
                }
            }
        }
    }

    /** A poster was tapped: the title opens once its IMDb id is known. */
    fun onOpen(title: PersonTitle) {
        opening?.cancel()
        page.update { it.copy(opening = title, problem = null) }
        opening = viewModelScope.launch {
            val found = casts.titleId(title)
            page.update {
                when (found) {
                    is Outcome.Success ->
                        it.copy(opening = null, open = OpenTitle(title.type, found.value, title.poster, title.key))
                    is Outcome.Failure -> it.copy(opening = null, problem = problemOf(found.error))
                }
            }
        }
    }

    /** The screen opened the title. */
    fun onOpened() = page.update { it.copy(open = null) }

    fun onProblemShown() = page.update { it.copy(problem = null) }

    fun onRetry() = load()
}

private fun problemOf(error: DomainError): PersonProblem =
    if (error == DomainError.NotFound) PersonProblem.NotOnImdb else PersonProblem.CouldNotOpen
