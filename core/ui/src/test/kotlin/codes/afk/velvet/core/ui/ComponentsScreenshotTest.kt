package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test

private const val IMG = "https://img.example.net"

private val Poster =
    MetaPreview("tt1", ContentType.Movie, "Harbour Lights", "$IMG/tt1.jpg", "2025", 7.4, listOf("Drama"))
private val NoPoster = Poster.copy(id = "tt2", name = "The Quiet Mile With A Very Long Name", poster = null)

private fun card(id: String, dark: Boolean, fraction: Float) =
    ContinueCardModel(
        videoId = "$id:2:5",
        titleId = id,
        type = ContentType.Series,
        name = "The Night Desk",
        label = "S2 · E5 · 31 min left",
        timeLeft = "31 min left",
        fraction = fraction,
        artwork = "$IMG/$id-still.jpg",
        logo = "$IMG/$id-${if (dark) "dark" else "light"}-logo.png",
        logoIsDark = dark,
    )

private val Tint = TitleTint(Color(0xFF5BACF6), Color(0xFF173A5C))

@Composable
private fun Frame(formFactor: FormFactor, content: @Composable () -> Unit) {
    VelvetTheme(formFactor, Tint) {
        Column(Modifier.fillMaxSize().background(VelvetColors.ground).padding(24.dp)) { content() }
    }
}

/** The shared domain components on TV: posters, continue-watching cards and the top navigation. */
class TvComponentsScreenshotTest : TvScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun cardsAndNavigation() {
        compose.setContent {
            val nav = remember { FocusRequester() }
            Frame(FormFactor.Tv) {
                TvTopNav(
                    destinations =
                        persistentListOf(
                            TopDestination.Search,
                            TopDestination.Home,
                            TopDestination.Movies,
                            TopDestination.Series,
                            TopDestination.Library,
                            TopDestination.Settings,
                        ),
                    current = TopDestination.Home,
                    onSelect = {},
                    navRequester = nav,
                    contentRequester = remember { FocusRequester() },
                )
                Row(Modifier.padding(top = 32.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    TvPosterCard(Poster, onClick = {})
                    TvPosterCard(NoPoster, onClick = {})
                    TvContinueCard(card("tt3", dark = false, fraction = 0.6f), onClick = {}, onLongClick = {})
                    TvContinueCard(card("tt4", dark = true, fraction = 0.2f), onClick = {}, onLongClick = {})
                }
                Row(Modifier.padding(top = 32.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    MetaLine("8.4", persistentListOf("2026", "2 h 53 min", "Action, Adventure"))
                    KeyHint("OK", "Resume")
                    KeyHint("Hold OK", "Episodes and info")
                }
            }
        }
        compose.waitForIdle()
        capture("tv-components")
    }
}

/** The same on the phone: posters, continue-watching cards and the bottom navigation. */
class PhoneComponentsScreenshotTest : PhoneScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun cardsAndNavigation() {
        compose.setContent {
            Frame(FormFactor.Phone) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PhonePosterCard(Poster, onClick = {})
                    PhonePosterCard(NoPoster, onClick = {})
                }
                Row(Modifier.padding(top = 24.dp)) {
                    PhoneContinueCard(card("tt3", dark = false, fraction = 0.6f), onClick = {})
                }
                Row(Modifier.padding(top = 24.dp)) {
                    PhoneContinueCard(card("tt4", dark = true, fraction = 0.2f), onClick = {})
                }
                MetaLine("8.4", persistentListOf("2026", "Action, Adventure"), Modifier.padding(top = 24.dp))
                PhoneBottomNav(
                    persistentListOf(
                        TopDestination.Home,
                        TopDestination.Search,
                        TopDestination.Library,
                        TopDestination.Settings,
                    ),
                    TopDestination.Home,
                    {},
                    Modifier.padding(top = 24.dp),
                )
            }
        }
        compose.waitForIdle()
        capture("phone-components")
    }
}
