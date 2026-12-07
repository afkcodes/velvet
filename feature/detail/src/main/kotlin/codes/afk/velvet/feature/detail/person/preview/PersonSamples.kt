package codes.afk.velvet.feature.detail.person.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PersonTitle
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonUiState
import codes.afk.velvet.feature.detail.person.ui.phone.PersonPhoneScreen
import codes.afk.velvet.feature.detail.person.ui.phone.PosterOrigins
import codes.afk.velvet.feature.detail.person.ui.tv.PersonTvScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A made-up person, for previews and screenshot tests. */
internal object PersonSamples {
    private const val IMG = "https://img.example.net"
    private const val FIRST_YEAR = 2011
    private const val BIOGRAPHY =
        "Ines Calder was born by the sea and grew up on an island with one road. She studied at the drama school in " +
            "the city, where she played every part nobody else wanted, and made her first film at twenty-three. " +
            "Since then she has played keepers, smugglers, a judge and two queens. She lives where the road ends, " +
            "with a boat that does not sail and a dog that does."

    private val titles =
        listOf(
                "The Long Shore",
                "Harbour Lights",
                "The Night Desk",
                "Northern Static",
                "Paper Moons",
                "Glass Orchard",
                "Low Tide",
            )
            .mapIndexed { i, name ->
                val type = if (i == 2) ContentType.Series else ContentType.Movie
                PersonTitle(i, type, name, FIRST_YEAR + i, if (i == 4) null else "$IMG/person-title$i.jpg")
            }
            .toImmutableList()

    val loading = PersonUiState("Ines Calder", "$IMG/ines.jpg")

    val loaded = loading.copy(content = PersonContent.Loaded(BIOGRAPHY, titles))

    /** A little-known person: no picture, no words, nothing listed. */
    val bare = PersonUiState("Tomas Reyne", null, PersonContent.Loaded(null, persistentListOf()))

    val failed = loading.copy(content = PersonContent.Failed())

    val refused = loading.copy(content = PersonContent.Failed(refused = true))
}

private object NoPersonActions : PersonActions {
    override fun onOpen(title: PersonTitle) = Unit

    override fun onProblemShown() = Unit

    override fun onRetry() = Unit

    override fun onBack() = Unit
}

@Preview(name = "Phone", widthDp = 393, heightDp = 873, showBackground = true, backgroundColor = 0xFF0C0D0F)
@Composable
private fun PersonPhonePreview() {
    VelvetTheme(FormFactor.Phone) {
        PersonPhoneScreen(PersonSamples.loaded, NoPersonActions, remember { PosterOrigins() })
    }
}

@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF0C0D0F,
)
@Composable
private fun PersonTvPreview() {
    VelvetTheme(FormFactor.Tv) { PersonTvScreen(PersonSamples.loaded, NoPersonActions) }
}
