package codes.afk.velvet.feature.settings.addon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.addons.searchCatalogs
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The add-on the page is about, by key (a hash; never its link). */
internal data class AddonPageRequest(val addon: AddonKey)

private data class Session(val isChecking: Boolean = false, val problem: AddonPageProblem? = null)

@HiltViewModel(assistedFactory = AddonPageViewModel.Factory::class)
internal class AddonPageViewModel
@AssistedInject
constructor(@Assisted private val request: AddonPageRequest, private val addons: AddonRepository) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: AddonPageRequest): AddonPageViewModel
    }

    private val session = MutableStateFlow(Session())

    /** The add-on's link, a secret: it stays here, and neither the state nor a log line ever has it. */
    @Volatile private var url: AddonUrl? = null

    val state: StateFlow<AddonPageUiState> =
        combine(addons.installed, addons.health(request.addon), session) { installed, health, session ->
                val addon = installed.firstOrNull { it.key == request.addon }
                url = addon?.url
                AddonPageUiState(
                    content =
                        addon?.let { AddonPageContent.Loaded(it.toPage(health, session.isChecking)) }
                            ?: AddonPageContent.Gone,
                    problem = session.problem,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AddonPageUiState())

    /** Switches the add-on on or off. */
    fun onEnabled(enabled: Boolean) {
        val link = url ?: return
        viewModelScope.launch {
            if (addons.setEnabled(link, enabled) is Outcome.Failure) {
                session.update { it.copy(problem = AddonPageProblem.CouldNotSave) }
            }
        }
    }

    /** Asks the add-on for its manifest now; how it answered shows in its status and its last seven days. */
    fun onCheck() {
        val link = url ?: return
        if (session.value.isChecking) return
        session.update { it.copy(isChecking = true) }
        viewModelScope.launch {
            addons.check(link)
            session.update { it.copy(isChecking = false) }
        }
    }

    /** Removes the add-on; the page then reports [AddonPageContent.Gone] and the screen goes back. */
    fun onRemove() {
        val link = url ?: return
        viewModelScope.launch {
            if (addons.remove(link) is Outcome.Failure) {
                session.update { it.copy(problem = AddonPageProblem.CouldNotSave) }
            }
        }
    }

    fun onProblemShown() {
        session.update { it.copy(problem = null) }
    }
}

private fun Addon.toPage(health: AddonHealth, isChecking: Boolean) =
    AddonPage(
        name = manifest.name,
        description = manifest.description,
        logo = manifest.logo,
        offers = offers().toImmutableList(),
        connection =
            when {
                !isEnabled -> AddonConnection.Off
                health.connected == null -> AddonConnection.NotChecked
                health.connected == true -> AddonConnection.Connected
                else -> AddonConnection.NotAnswering
            },
        lastAnswerAt = health.lastAnswerAt,
        lastAnswerTook = health.lastAnswerTook,
        isEnabled = isEnabled,
        maskedLink = url.masked(),
        answeredPercent = health.answeredPercent,
        usualAnswer = health.usualAnswer,
        isChecking = isChecking,
        isAiostreams = isAiostreams,
    )

/** What the add-on provides, in the order the page lists it: streams, catalogs, details, subtitles, search. */
private fun Addon.offers(): List<AddonOffer> {
    val kinds = manifest.resources.map { it.kind }.toSet()
    return listOfNotNull(
        AddonOffer.Streams.takeIf { ResourceKind.Stream in kinds },
        AddonOffer.Catalogs.takeIf { ResourceKind.Catalog in kinds },
        AddonOffer.Details.takeIf { ResourceKind.Meta in kinds },
        AddonOffer.Subtitles.takeIf { ResourceKind.Subtitles in kinds },
        AddonOffer.Search.takeIf { searchCatalogs().isNotEmpty() },
    )
}
