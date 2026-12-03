package codes.afk.velvet.feature.player.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.feature.player.PlayerCastUi
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import kotlinx.collections.immutable.persistentListOf

/** The player with a cast, as it is with a TMDB token: invented people, one with no picture. */
internal object CastSamples {
    private const val IMG = "https://img.example.net"

    private val people =
        PlayerCastUi.People(
            persistentListOf(
                CastMember(1, "Ines Calder", "Wren", "$IMG/person1.jpg"),
                CastMember(2, "Tomas Reyne", "The Harbourmaster", "$IMG/person2.jpg"),
                CastMember(3, "Ada Mbeki", "Sister Agnes of the Lower Light, keeper of the second lamp", null),
                CastMember(4, "Jon Avery", null, "$IMG/person4.jpg"),
                CastMember(5, "Maren Holt", "Keeper", "$IMG/person5.jpg"),
                CastMember(6, "Saul Vint", "Constable Reed", "$IMG/person6.jpg"),
            )
        )

    /** More, with the cast's row. */
    val more = PhoneSamples.more.copy(cast = PlayerCastUi.Looking)

    val sheet = PhoneSamples.playing.copy(panel = PlayerPanel.Cast, panelFrom = PlayerPanel.Menu, cast = people)

    val looking = sheet.copy(cast = PlayerCastUi.Looking)

    val nobody = sheet.copy(cast = PlayerCastUi.Nobody)

    val failed = sheet.copy(cast = PlayerCastUi.Failed)
}

@Preview(name = "Phone", widthDp = 873, heightDp = 393, showBackground = true, backgroundColor = 0xFF0C0D0F)
@Composable
private fun PlayerCastPreview() {
    VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(CastSamples.sheet, phoneLive(), NoActions, SampleLevels) }
}
