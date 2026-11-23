package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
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

/** A title with its backdrop and logo, as Cinemeta lists it: what a tile shows. */
private val WithArt = Poster.copy(background = "$IMG/bg-tt1.jpg", logo = "$IMG/logo-tt1.png")
private val GridTile = 112.dp

private fun card(id: String, fraction: Float) =
    ContinueCardModel(
        videoId = "$id:2:5",
        titleId = id,
        type = ContentType.Series,
        name = "The Night Desk",
        label = "S2, E5 · 31 min left",
        timeLeft = "31 min left",
        fraction = fraction,
        artwork = "$IMG/$id-still.jpg",
    )

private val TabDestinations = persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library)

@Composable
private fun Frame(formFactor: FormFactor, content: @Composable () -> Unit) {
    VelvetTheme(formFactor) {
        Column(Modifier.fillMaxSize().background(VelvetColors.page).padding(24.dp)) { content() }
    }
}

/** The shared domain components on TV: posters, continue-watching stills, the facts line and the top bar. */
class TvComponentsScreenshotTest : TvScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun cardsAndTopBar() {
        compose.setContent {
            Frame(FormFactor.Tv) {
                TvTopBar(
                    brand = "Velvet",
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
                    navRequester = remember { FocusRequester() },
                    contentRequester = remember { FocusRequester() },
                )
                Row(Modifier.padding(top = 32.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    TvPosterCard(Poster, onClick = {})
                    TvPosterCard(NoPoster, onClick = {})
                    TvContinueCard(card("tt3", 0.6f), onClick = {}, onLongClick = {})
                    TvContinueCard(card("tt4", 0.2f), onClick = {}, onLongClick = {})
                }
                FactsLine(
                    persistentListOf("2026", "2 h 53 min", "Action, Adventure", "IMDb 8.4"),
                    Modifier.padding(top = 32.dp),
                )
            }
        }
        compose.waitForIdle()
        capture("tv-components")
    }
}

/**
 * The same on the phone: tiles cut from a backdrop in a row (one with its logo, one with only a poster and its name in
 * words), one in a grid and Search's top result's, a still, the facts line and the tab bar, its glass solid with no
 * backdrop.
 */
class PhoneComponentsScreenshotTest : PhoneScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun cardsAndTabBar() {
        compose.setContent {
            Frame(FormFactor.Phone) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PhoneArtTile(WithArt, onClick = {})
                    PhoneArtTile(Poster, onClick = {})
                    PhoneGridArtTile(WithArt.art, onClick = {}, Modifier.width(GridTile), caption = "2025")
                }
                PhoneTopArtTile(WithArt, onClick = {}, onLongClick = {}, Modifier.padding(top = 24.dp))
                Row(Modifier.padding(top = 24.dp)) { PhoneContinueCard(card("tt3", 0.6f), onClick = {}) }
                FactsLine(persistentListOf("2026", "Action, Adventure", "IMDb 8.4"), Modifier.padding(top = 24.dp))
                PhoneTabBar(TabDestinations, TopDestination.Home, {}, backdrop = null, Modifier.padding(top = 24.dp))
            }
        }
        compose.waitForIdle()
        capture("phone-components")
    }
}
