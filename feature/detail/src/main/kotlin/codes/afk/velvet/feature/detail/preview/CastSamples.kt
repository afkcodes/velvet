package codes.afk.velvet.feature.detail.preview

import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.feature.detail.CastUi
import codes.afk.velvet.feature.detail.DetailUiState
import kotlinx.collections.immutable.persistentListOf

/** The sample title pages with a cast, as they are with a TMDB token: invented people, one of them with no picture. */
internal object CastSamples {
    private const val IMG = "https://img.example.net"

    private val people =
        CastUi.People(
            persistentListOf(
                CastMember(1, "Ines Calder", "Wren", "$IMG/person1.jpg"),
                CastMember(2, "Tomas Reyne", "The Harbourmaster", "$IMG/person2.jpg"),
                CastMember(3, "Ada Mbeki", "Sister Agnes of the Lower Light", "$IMG/person3.jpg"),
                CastMember(4, "Bartholomew Featherstonehaugh", "Old Pike", null),
                CastMember(5, "Jon Avery", null, "$IMG/person5.jpg"),
                CastMember(6, "Maren Holt", "Keeper", "$IMG/missing-person6.jpg"),
                CastMember(7, "Saul Vint", "Constable Reed", "$IMG/person7.jpg"),
            )
        )

    val movie: DetailUiState.Loaded = DetailSamples.movie.copy(cast = people)

    val series: DetailUiState.Loaded = DetailSamples.series.copy(cast = people)

    val loading: DetailUiState.Loaded = DetailSamples.series.copy(cast = CastUi.Loading)
}
