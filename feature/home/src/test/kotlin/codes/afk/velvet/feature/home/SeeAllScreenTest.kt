package codes.afk.velvet.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.seeall.SeeAllActions
import codes.afk.velvet.feature.home.seeall.SeeAllContent
import codes.afk.velvet.feature.home.seeall.SeeAllUiState
import codes.afk.velvet.feature.home.seeall.ui.SeeAllPhoneScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** A catalog in full in every state its page draws: made-up titles and the fake artwork. */
private object SeeAllSamples {
    private const val IMG = "https://img.example.net"

    private val names =
        listOf(
            "Slow Current" to "2023",
            "Harbour Lights" to "2023",
            "The Night Desk" to "2022",
            "Salt and Ember, the Long Way Round" to "2023",
            "Fallow" to "2017",
            "Lantern Row" to "2016",
            "Glass Season" to "2024",
            "Northbound" to "2023",
            "Ashfall" to "2023",
            "Paper Moons" to "2023",
            "The Long Tide" to "2021",
            "A Quiet Engine" to "1984",
            "Undertow" to "2019",
            "Marrow" to "2020",
            "Tin Roof" to "2018",
        )

    private val titles =
        names
            .mapIndexed { index, (name, year) ->
                MetaPreview("tt$index", ContentType.Movie, name, "$IMG/tt$index.jpg", year, null, emptyList())
            }
            .toImmutableList()

    private val genres = persistentListOf("Action", "Adventure", "Comedy", "Drama", "Sci-Fi", "Thriller", "Romance")

    private val named = SeeAllUiState(heading = "Popular Movies", source = "Cinemeta", genres = genres)

    val loaded = named.copy(content = SeeAllContent.Loaded(titles, canLoadMore = true))
    val drama = loaded.copy(genre = "Drama")
    val loading = named
    val failed = named.copy(content = SeeAllContent.Failed)
    val gone = SeeAllUiState(content = SeeAllContent.Gone)
    val empty = drama.copy(content = SeeAllContent.Empty)
    val moreFailed = loaded.copy(content = SeeAllContent.Loaded(titles, canLoadMore = true, moreFailed = true))
    val byGenreOnly = drama.copy(genreRequired = true)
}

private class RecordingSeeAll : SeeAllActions {
    val calls = mutableListOf<String>()

    override fun onSelectGenre(genre: String?) {
        calls += "genre:$genre"
    }

    override fun onVisible(lastVisibleIndex: Int) {
        calls += "visible:$lastVisibleIndex"
    }

    override fun onRetry() {
        calls += "retry"
    }

    override fun onOpen(title: MetaPreview) {
        calls += "open:${title.id}"
    }

    override fun onBack() {
        calls += "back"
    }

    override fun onLongPress(subject: CardSubject) {
        calls += "longPress:${subject.title.id}"
    }

    override fun onMenuAction(action: CardAction) = Unit

    override fun onDismissMenu() = Unit
}

/**
 * Every state of See all on the phone at the POCO's size, and touch. It opens over Home and keeps Home's tab bar, which
 * the frame draws over it as the app does.
 */
class SeeAllPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingSeeAll()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: SeeAllUiState, name: String? = null) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                val pages = rememberBackdrop()
                val sheet = rememberSheetState()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        SeeAllPhoneScreen(state, actions, Modifier.backdropSource(pages))
                        PhoneTabBar(
                            persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library),
                            TopDestination.Home,
                            {},
                            pages,
                            Modifier.align(Alignment.BottomCenter),
                        )
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun loaded() = show(SeeAllSamples.loaded, "phone-see-all")

    @Test @Config(fontScale = 1.3f) fun largeFont130() = show(SeeAllSamples.drama, "phone-see-all-font-130")

    @Test @Config(fontScale = 2f) fun largeFont200() = show(SeeAllSamples.drama, "phone-see-all-font-200")

    @Test
    fun theBackCircleIs40DpInA48DpTargetThatLeavesItWhereItWas() {
        show(SeeAllSamples.loaded)
        val back = compose.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertEquals(48f, (back.right - back.left).value, 0.1f)
        assertEquals(48f, (back.bottom - back.top).value, 0.1f)
        // Hanji's `.pa-bar`: the circle a gutter (20 dp) in and 8 dp under the status bar (28 dp on the POCO).
        assertEquals(20f, back.left.value + 4f, 0.3f)
        assertEquals(28f + 8f, back.top.value + 4f, 0.3f)
    }

    @Test fun oneGenre() = show(SeeAllSamples.drama, "phone-see-all-genre")

    @Test fun listedOnlyByGenre() = show(SeeAllSamples.byGenreOnly, "phone-see-all-by-genre-only")

    @Test fun loading() = show(SeeAllSamples.loading, "phone-see-all-loading")

    @Test fun didNotAnswer() = show(SeeAllSamples.failed, "phone-see-all-failed")

    @Test fun gone() = show(SeeAllSamples.gone, "phone-see-all-gone")

    @Test fun nothingInTheGenre() = show(SeeAllSamples.empty, "phone-see-all-empty")

    @Test
    fun scrolledToTheEndWhereMoreDidNotCome() {
        show(SeeAllSamples.moreFailed)
        compose.onNodeWithTag("seeall:grid").performScrollToIndex(LAST_ITEM)
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-see-all-more-failed")
    }

    @Test
    fun `a genre, a title, Back and Retry call their actions`() {
        show(SeeAllSamples.moreFailed)

        compose.onNodeWithTag("seeall:genres").performClick()
        compose.onNodeWithTag("sheet:choice:Comedy").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("seeall:genres").performClick()
        compose.onNodeWithTag("sheet:choice:All genres").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("seeall:title:tt1").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("seeall:grid").performScrollToIndex(LAST_ITEM)
        compose.onNodeWithTag("seeall:more").performClick()

        assertEquals(
            listOf("genre:Comedy", "genre:null", "open:tt1", "back", "retry"),
            actions.calls.filter { !it.startsWith("visible") },
        )
    }

    @Test
    fun `holding a title opens its menu`() {
        show(SeeAllSamples.loaded)

        compose.onNodeWithTag("seeall:title:tt1").performTouchInput { longClick() }

        assertEquals(listOf("longPress:tt1"), actions.calls.filter { it.startsWith("longPress") })
    }

    @Test
    fun `All genres is not offered when the catalog is listed only by genre`() {
        show(SeeAllSamples.byGenreOnly)
        compose.onNodeWithTag("seeall:genres").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sheet:choice:Drama").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:All genres").assertDoesNotExist()
    }

    /** The genres are a picker, never a row of chips that scrolls: "All genres ⌄", and its sheet of every genre. */
    @Test
    fun theGenresSheet() {
        show(SeeAllSamples.loaded)
        compose.onNode(hasText("All genres"), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("seeall:genres").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sheet:choice:All genres").assertIsSelected()
        captureWindow("phone-see-all-genres-sheet")
    }

    @Test
    fun `the grid says how far it shows, so the next page can be fetched`() {
        show(SeeAllSamples.loaded)
        compose.onNodeWithTag("seeall:grid").performScrollToIndex(LAST_ITEM - 1)
        compose.waitForIdle()

        assertTrue(actions.calls.any { it.startsWith("visible:") && it.removePrefix("visible:").toInt() >= 12 })
    }

    @Test
    fun `a page that did not come can be asked for again`() {
        show(SeeAllSamples.failed)
        compose.onNodeWithTag("seeall:retry").performClick()
        assertEquals(listOf("retry"), actions.calls.filter { !it.startsWith("visible") })
    }

    private companion object {
        /** The header, fifteen titles, the Retry line and the end (without the Retry line, one less). */
        const val LAST_ITEM = 17
        const val STRIP_SETTLED_MILLIS = 500L
    }
}
