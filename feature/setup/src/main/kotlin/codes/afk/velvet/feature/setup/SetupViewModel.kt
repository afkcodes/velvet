package codes.afk.velvet.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.model.offeredKinds
import codes.afk.velvet.core.model.serves
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** What the user has done on the screen so far, apart from what is installed. */
private data class Form(
    /** The user's choice on TV; null until they make one, when the add-on's manifest decides. */
    val markAiostreams: Boolean? = null,
    val isAdding: Boolean = false,
    val problem: SetupProblem? = null,
)

@HiltViewModel
internal class SetupViewModel
@Inject
constructor(
    private val addons: AddonRepository,
    private val catalogs: CatalogRepository,
    watchlist: WatchlistRepository,
    progress: ProgressRepository,
) : ViewModel() {
    private val form = MutableStateFlow(Form())

    /**
     * The posters already on the device, the library's first, then the cached catalogs', repeated to fill the wall:
     * nothing is asked of any add-on for them.
     */
    private val wall: Flow<List<String>> =
        combine(
                watchlist.items,
                progress.continueWatching(ProgressRepository.ALL),
                progress.watched(),
                catalogs.cachedPosters(WALL_POSTERS),
            ) { saved, started, finished, cached ->
                filledWall(wallOf(saved.map { it.poster } + (started + finished).map { it.title.poster } + cached))
            }
            .distinctUntilChanged()

    val state: StateFlow<SetupUiState> =
        combine(addons.addons, form, wall) { installed, form, posters ->
                SetupUiState(
                    added = installed.map { it.toAdded() }.toImmutableList(),
                    markAiostreams = form.markAiostreams ?: false,
                    isAdding = form.isAdding,
                    problem = form.problem,
                    wall = posters.toImmutableList(),
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SetupUiState())

    /** The user changed the link: whatever went wrong with the last one no longer applies. */
    fun onLinkChange() {
        if (form.value.problem != null) form.update { it.copy(problem = null) }
    }

    fun onToggleAiostreams() {
        val now = state.value.markAiostreams
        form.update { it.copy(markAiostreams = !now) }
    }

    /** Installs the add-on at [link] as typed or pasted: a manifest URL or its `stremio://` form. */
    fun onAdd(link: String) {
        if (form.value.isAdding) return
        if (link.isBlank()) {
            form.update { it.copy(problem = SetupProblem.EmptyLink) }
            return
        }
        val choice = form.value.markAiostreams
        form.update { it.copy(isAdding = true, problem = null) }
        viewModelScope.launch {
            when (val outcome = addons.add(link, choice)) {
                // A choice is for one add; the next link is decided by its manifest again.
                is Outcome.Success -> {
                    form.value = Form()
                    // The first page Home will ask for anyway, so the wall can fill in; it never shows a problem.
                    catalogs.cacheFirstPage(outcome.value.key)
                }
                is Outcome.Failure -> form.update { it.copy(isAdding = false, problem = outcome.error.toProblem()) }
            }
        }
    }
}

private fun Addon.toAdded(): AddedAddon = AddedAddon(key.value, manifest.name, isAiostreams, manifest.addedOffer())

/** What the line under an added add-on says it offers: streams first, for the kinds of title it has them for. */
internal fun AddonManifest.addedOffer(): AddedOffer {
    val films = serves(ResourceKind.Stream, ContentType.Movie)
    val shows = serves(ResourceKind.Stream, ContentType.Series)
    val kinds = offeredKinds()
    return when {
        films && shows -> AddedOffer.FilmsAndShows
        shows -> AddedOffer.Shows
        films -> AddedOffer.Films
        ResourceKind.Catalog in kinds && ResourceKind.Meta in kinds -> AddedOffer.CatalogsAndDetails
        else -> AddedOffer.Nothing
    }
}
