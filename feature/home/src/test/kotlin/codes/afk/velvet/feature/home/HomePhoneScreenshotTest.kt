package codes.afk.velvet.feature.home

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.bakeRoomGrain
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.VideoUnderWay
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Every state of Home on the phone at the size the Home mock is drawn for (the POCO: 393 x 873 dp at 2.75x), in the
 * app's frame and with the POCO's insets: the screen under the floating tab bar. Glass is live, as on the POCO, and the
 * room's grain is baked before, so what is captured never waits on a background thread (the fake image loader bakes the
 * room's light on the spot).
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class HomePhoneScreenshotTest : ScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
        bakeRoomGrain(ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density)
    }

    private fun show(state: HomeUiState) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(PocoInsets)) { Frame(state) }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Frame(state: HomeUiState) {
        VelvetTheme(FormFactor.Phone) {
            val pages = rememberBackdrop()
            // The app's one sheet over the page and its tab bar, which a card's menu raises.
            val sheet = rememberSheetState()
            CompositionLocalProvider(LocalSheet provides sheet) {
                Box(Modifier.fillMaxSize()) {
                    HomePhoneScreen(state, RecordingActions(), Modifier.backdropSource(pages))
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

    /** The window: the override of the insets composes the screen in a second root inside it. */
    private fun window() = compose.onAllNodes(isRoot()).onFirst()

    @Test
    fun top() {
        show(HomeSamples.phone)
        capture("phone-home-top", window())
    }

    /** A larger system font: sections and captions grow with their text and nothing runs into what is under it. */
    @Test @Config(fontScale = 1.3f) fun rowsAtFont130() = rowsAtLargeFont("phone-home-rows-font-130")

    @Test @Config(fontScale = 2f) fun rowsAtFont200() = rowsAtLargeFont("phone-home-rows-font-200")

    private fun rowsAtLargeFont(name: String) {
        show(HomeSamples.phone)
        compose.onNodeWithTag("home:list").performScrollToIndex(1)
        compose.waitForIdle()
        capture(name, window())
    }

    @Test
    fun scrolledWithTheStatusBarStrip() {
        show(HomeSamples.phone)
        // As far as the mock's `s-fold.html`: 520 dp, past where the strip comes in, and past its fade.
        val by = with(compose.onNodeWithTag("home:list").fetchSemanticsNode().layoutInfo.density) { FoldScroll.toPx() }
        compose.onNodeWithTag("home:list").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, by) }
        compose.mainClock.advanceTimeBy(FADE_SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-home-scrolled", window())
    }

    /** Answered with no badges: their row has closed and the words above it have come down to the buttons. */
    @Test
    fun noBadgesToShow() {
        val heroes = HomeSamples.phone.heroes
        val first = heroes.first().copy(badges = persistentListOf(), badgesKnown = true)
        show(HomeSamples.phone.copy(heroes = (listOf(first) + heroes.drop(1)).toImmutableList()))
        compose.mainClock.advanceTimeBy(FADE_SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-home-no-badges", window())
    }

    @Test
    fun savedTitle() {
        show(HomeSamples.phoneSaved)
        capture("phone-home-saved", window())
    }

    @Test
    fun secondHeroPage() {
        show(HomeSamples.phone)
        compose.onNodeWithTag("home:hero").performTouchInput { swipeLeft() }
        compose.mainClock.advanceTimeBy(FADE_SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-home-second-hero", window())
    }

    @Test
    fun rowsBelow() {
        show(HomeSamples.phone)
        compose.onNodeWithTag("home:list").performScrollToIndex(2)
        compose.waitForIdle()
        capture("phone-home-rows", window())
    }

    /** A long press on The Night Desk's still: its menu as the sheet over Home (`m-sheet.html`). */
    @Test
    fun cardMenu() {
        show(HomeSamples.phone.copy(menu = NightDeskMenu))
        compose.mainClock.advanceTimeBy(FADE_SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-home-card-menu", window())
    }

    @Test
    fun loading() {
        show(HomeSamples.loading)
        capture("phone-home-loading", window())
    }

    @Test
    fun partialFailure() {
        show(HomeSamples.partialFailure)
        compose.onNodeWithTag("home:list").performScrollToIndex(2)
        compose.waitForIdle()
        capture("phone-home-partial-failure", window())
    }

    @Test
    fun aRowWaitingForItsTitles() {
        show(HomeSamples.waitingRow)
        compose.onNodeWithTag("home:list").performScrollToIndex(1)
        compose.waitForIdle()
        capture("phone-home-waiting-row", window())
    }

    @Test
    fun emptyBecauseNothingAnswered() {
        show(HomeSamples.empty)
        capture("phone-home-empty", window())
    }

    @Test
    fun noCatalogs() {
        show(HomeSamples.noCatalogs)
        capture("phone-home-no-catalogs", window())
    }

    @Test
    fun noCatalogsWhileAddingCinemeta() {
        show(HomeSamples.addingCinemeta)
        capture("phone-home-no-catalogs-adding", window())
    }

    @Test
    fun noCatalogsAfterCinemetaFailed() {
        show(HomeSamples.cinemetaFailed)
        capture("phone-home-no-catalogs-failed", window())
    }

    @Test
    fun noAddons() {
        show(HomeSamples.noAddons)
        capture("phone-home-no-addons", window())
    }

    @Test
    fun offlineWithNothingRemembered() {
        show(HomeSamples.offline)
        capture("phone-home-offline", window())
    }

    @Test
    fun offlineShowingWhatIsRemembered() {
        show(HomeSamples.offlineRemembered)
        compose.mainClock.advanceTimeBy(FADE_SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-home-offline-remembered", window())
    }

    /** The first rows have landed: they fade in over the still blocks, which then go. */
    @Test
    fun theRowsArriveOverTheBlocks() {
        var state by mutableStateOf(HomeSamples.loading)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(PocoInsets)) { Frame(state) }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        state = HomeSamples.phone
        compose.mainClock.advanceTimeBy(Arrives.MS / 2L)
        compose.onNodeWithTag("home:loading").assertExists()
        capture("phone-home-arriving", window())
        // The fade, and the frame after it that takes the blocks away.
        compose.mainClock.advanceTimeBy(Arrives.MS + FRAME_MILLIS)
        compose.onNodeWithTag("home:loading").assertDoesNotExist()
    }

    private companion object {
        /** The room's crossfade is the longest motion on Home: 1.1 s. */
        const val FADE_SETTLED_MILLIS = 1_500L

        /** A few frames, at most. */
        const val FRAME_MILLIS = 100L

        val FoldScroll = 520.dp

        private val NightDesk =
            WatchedTitle("tt301", ContentType.Series, "The Night Desk", "https://img.example.net/tt301.jpg")

        /** What the data layer makes of The Night Desk's still: S2 · E3 under way, 31 minutes left. */
        val NightDeskMenu =
            CardMenu(
                NightDesk,
                listOf(
                    CardAction.Resume(ContentType.Series, "tt301:2:3"),
                    CardAction.GoToTitle(ContentType.Series, "tt301"),
                    CardAction.PlayNext(ContentType.Series, "tt301:2:4"),
                    CardAction.MarkWatched(NightDesk, "tt301:2:3", 48.minutes),
                    CardAction.AddToList(NightDesk),
                    CardAction.RemoveFromContinue("tt301:2:3"),
                ),
                underWay = VideoUnderWay("tt301:2:3", "The Late Edition", 17.minutes, 48.minutes),
                still = HomeSamples.continueWatching[1].artwork,
            )

        /** The POCO's own: a 77 px status bar, and 66 px of gesture navigation with nothing to tap in it. */
        val PocoInsets: WindowInsetsCompat =
            WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 77, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 66))
                .build()
    }
}
