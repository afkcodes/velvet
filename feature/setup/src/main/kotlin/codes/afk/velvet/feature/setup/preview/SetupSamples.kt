package codes.afk.velvet.feature.setup.preview

import codes.afk.velvet.feature.setup.AddedAddon
import codes.afk.velvet.feature.setup.AddedOffer
import codes.afk.velvet.feature.setup.SetupProblem
import codes.afk.velvet.feature.setup.SetupUiState
import codes.afk.velvet.feature.setup.filledWall
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Made-up states of the first-run screen for previews and screenshot tests; no link, host or name is real. */
internal object SetupSamples {
    private const val WALL_SAMPLES = 15

    /** The first thing a new user sees: nothing added, the first link will be their AIOStreams add-on. */
    val empty: SetupUiState = SetupUiState()

    /** A link is being checked. */
    val adding: SetupUiState = SetupUiState(isAdding = true)

    /** The link being typed is marked as the viewer's AIOStreams: the switch, or the TV's pill, is on. */
    val marked: SetupUiState = SetupUiState(markAiostreams = true)

    fun failed(problem: SetupProblem): SetupUiState = SetupUiState(problem = problem)

    /** One add-on is installed; the next is an ordinary one. Velvet holds some posters, for the wall. */
    val added: SetupUiState =
        SetupUiState(
            added =
                persistentListOf(
                    AddedAddon("a1", "AIOStreams", isAiostreams = true, offers = AddedOffer.FilmsAndShows)
                ),
            markAiostreams = false,
            wall = samplePosters(WALL_SAMPLES),
        )

    /** First run with a full wall: fifteen different posters, as the mock draws it. */
    val walled: SetupUiState = SetupUiState(wall = samplePosters(WALL_SAMPLES))

    /** Three posters repeated to fill the wall, as the wall of a new library is. */
    val walledThree: SetupUiState = SetupUiState(wall = filledWall(samplePosters(3)).toImmutableList())

    /** A second add-on has been added after the first. */
    val addedTwo: SetupUiState =
        SetupUiState(
            added =
                persistentListOf(
                    AddedAddon("a1", "AIOStreams", isAiostreams = true, offers = AddedOffer.FilmsAndShows),
                    AddedAddon("a2", "Cinemeta", isAiostreams = false, offers = AddedOffer.CatalogsAndDetails),
                ),
            markAiostreams = false,
        )

    /** Add-ons that are not AIOStreams, each saying what its manifest offers. */
    val addedByOffer: SetupUiState =
        SetupUiState(
            added =
                persistentListOf(
                    AddedAddon("a1", "Series only", isAiostreams = false, offers = AddedOffer.Shows),
                    AddedAddon("a2", "Films only", isAiostreams = false, offers = AddedOffer.Films),
                    AddedAddon("a3", "Cinemeta", isAiostreams = false, offers = AddedOffer.CatalogsAndDetails),
                    AddedAddon("a4", "Subtitles", isAiostreams = false, offers = AddedOffer.Nothing),
                )
        )

    private fun samplePosters(count: Int) = (1..count).map { "https://img.example.net/wall$it.jpg" }.toImmutableList()
}
