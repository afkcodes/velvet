package codes.afk.velvet.feature.setup.preview

import codes.afk.velvet.feature.setup.AddedAddon
import codes.afk.velvet.feature.setup.SetupProblem
import codes.afk.velvet.feature.setup.SetupUiState
import kotlinx.collections.immutable.persistentListOf

/** Made-up states of the first-run screen for previews and screenshot tests; no link, host or name is real. */
internal object SetupSamples {
    /** The first thing a new user sees: nothing added, the first link will be their AIOStreams add-on. */
    val empty: SetupUiState = SetupUiState()

    /** A link is being checked. */
    val adding: SetupUiState = SetupUiState(isAdding = true)

    fun failed(problem: SetupProblem): SetupUiState = SetupUiState(problem = problem)

    /** One add-on is installed; the next is an ordinary one. */
    val added: SetupUiState =
        SetupUiState(
            added = persistentListOf(AddedAddon("a1", "AIOStreams", isAiostreams = true)),
            markAiostreams = false,
        )

    /** A second add-on has been added after the first. */
    val addedTwo: SetupUiState =
        SetupUiState(
            added =
                persistentListOf(
                    AddedAddon("a1", "AIOStreams", isAiostreams = true),
                    AddedAddon("a2", "Cinemeta", isAiostreams = false),
                ),
            markAiostreams = false,
        )
}
