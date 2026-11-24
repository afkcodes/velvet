package codes.afk.velvet.feature.setup

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.common.DomainError
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** An add-on in the list of what is installed. The link is never here: it is a secret, and the name says enough. */
@Immutable
internal data class AddedAddon(
    val key: String,
    val name: String,
    val isAiostreams: Boolean,
    val offers: AddedOffer = AddedOffer.Nothing,
)

/** What an installed add-on offers, for the line under its name; read from its manifest. */
internal enum class AddedOffer {
    FilmsAndShows,
    Shows,
    Films,
    CatalogsAndDetails,
    Nothing,
}

/** Why adding an add-on did not work, in the terms the screen explains. */
@Immutable
internal sealed interface SetupProblem {
    /** Nothing was entered. */
    data object EmptyLink : SetupProblem

    /** The link is not an add-on's manifest. */
    data object NotAnAddon : SetupProblem

    /** The add-on did not answer: offline, a dead address, or a home server that is not reachable. */
    data object Unreachable : SetupProblem

    /** The add-on refused the link's credentials. */
    data object Unauthorized : SetupProblem

    /** The add-on answered with an HTTP error. */
    data class ServerError(val code: Int) : SetupProblem

    /** The add-on answered with something that is not a manifest. */
    data object Unreadable : SetupProblem

    /** The device could not save the add-on. */
    data object Storage : SetupProblem
}

/**
 * The first-run screen. The text of the field is not here: the link is a secret, so it stays in the field and goes to
 * the ViewModel only when the user submits it.
 */
@Immutable
internal data class SetupUiState(
    val added: ImmutableList<AddedAddon> = persistentListOf(),
    /** The user's choice that the link being entered is their AIOStreams add-on; off, its manifest decides. */
    val markAiostreams: Boolean = false,
    val isAdding: Boolean = false,
    val problem: SetupProblem? = null,
    /**
     * The posters Velvet already holds (My List, then what was watched), for the phone's wall over the page; none on
     * the very first run, which stands on the page's glow alone.
     */
    val wall: ImmutableList<String> = persistentListOf(),
) {
    /** Home can open once an add-on is installed and none is being added. */
    val canContinue: Boolean
        get() = added.isNotEmpty() && !isAdding
}

internal fun DomainError.toProblem(): SetupProblem =
    when (this) {
        DomainError.Timeout,
        DomainError.Network -> SetupProblem.Unreachable
        is DomainError.Http -> SetupProblem.ServerError(code)
        DomainError.Unauthorized -> SetupProblem.Unauthorized
        DomainError.NotFound,
        DomainError.NotAnAddon -> SetupProblem.NotAnAddon
        is DomainError.Parse,
        // Adding an add-on never opens a backup; were it to fail so, it is something Velvet could not read.
        is DomainError.Backup -> SetupProblem.Unreadable
        DomainError.Storage -> SetupProblem.Storage
    }
