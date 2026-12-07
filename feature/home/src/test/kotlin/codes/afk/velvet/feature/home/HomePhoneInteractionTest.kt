package codes.afk.velvet.feature.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

private const val LONG_PRESS_MILLIS = 700L
private const val DRIFT = 150f

/** Home on the phone, by touch: what a tap does, and that every target is big enough for a thumb. */
class HomePhoneInteractionTest : PhoneScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private val screen = mutableStateOf<HomeUiState?>(null)

    private fun show(state: HomeUiState) {
        screen.value = state
        compose.setContent { VelvetTheme(FormFactor.Phone) { screen.value?.let { HomePhoneScreen(it, actions) } } }
        compose.waitForIdle()
    }

    /** The screen's state changes while it is showing, as the ViewModel's does. */
    private fun change(state: HomeUiState) {
        screen.value = state
        compose.waitForIdle()
    }

    /** [state] with its first hero changed by [change]. */
    private fun HomeUiState.withFirstHero(change: (HeroUi) -> HeroUi): HomeUiState =
        copy(heroes = (listOf(change(heroes.first())) + heroes.drop(1)).toImmutableList())

    /** What the viewer did, without the pages the pager reported as shown. */
    private val taps: List<String>
        get() = actions.calls.filterNot { it.startsWith("heroShown:") }

    /**
     * What is tagged [tag] on the hero page shown, the first: the pages either side of it are composed too, out of
     * view, so their words and buttons are there to be found as well.
     */
    private fun onShownHero(tag: String) =
        compose.onNode(
            hasTestTag(tag) and
                hasAnyAncestor(hasTestTag("home:hero:${checkNotNull(screen.value).heroes.first().titleId}")),
            useUnmergedTree = true,
        )

    @Test
    fun aHeroWhoseLogoCannotBeLoadedShowsTheTitlesName() {
        show(HomeSamples.full.withFirstHero { it.copy(logo = "https://img.example.net/missing-logo.png") })
        // The page is one tap target, which merges its words into itself.
        compose
            .onNode(hasText("Slow Current") and hasAnyAncestor(hasTestTag("home:hero:tt300")), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun aLongPressOnAContinueCardOrAPosterOpensItsMenu() {
        show(HomeSamples.full)
        compose.onNodeWithTag("home:list").performScrollToIndex(2)
        compose.onNode(hasContentDescription("The Night Desk, S2 · E3 · 31 min left")).performTouchInput { longClick() }
        compose.onNode(hasContentDescription("Harbour Lights") and hasClickAction()).performTouchInput { longClick() }

        assertEquals(listOf("longPress:tt301", "longPress:tt100"), taps)
        val (still, poster) = actions.subjects
        // The still is on Continue Watching and heads its menu; the poster is not.
        assertEquals(true, still.inContinue)
        assertNotNull(still.still)
        assertEquals(false, poster.inContinue)
        assertNull(poster.still)
    }

    private val nightDeskMenu =
        CardMenu(
            WatchedTitle("tt301", ContentType.Series, "The Night Desk", null),
            listOf(CardAction.Resume(ContentType.Series, "tt301:2:3")),
        )

    @Test
    fun aLongPressThenDismissLeavesTheContinueRailWhereItWas() {
        val state = HomeSamples.full
        show(state)
        val card = compose.onNode(hasContentDescription("The Night Desk, S2 · E3 · 31 min left"))
        val before = card.getBoundsInRoot().left

        // The finger holds, the menu opens, then it drifts sideways before it lifts.
        card.performTouchInput {
            down(center)
            advanceEventTime(LONG_PRESS_MILLIS)
            moveBy(Offset(-DRIFT, 0f))
            up()
        }
        change(state.copy(menu = nightDeskMenu))
        change(state.copy(menu = null))
        // Back is a key: it puts the window in keyboard mode, where focus can move to a card and scroll it into view.
        compose.onRoot().performKeyInput { pressKey(Key.Back) }
        repeat(3) { compose.onRoot().performKeyInput { pressKey(Key.Tab) } }
        compose.waitForIdle()

        assertEquals(before, card.getBoundsInRoot().left)
        assertEquals(listOf("longPress:tt301"), taps.filter { it.startsWith("longPress") })
    }

    @Test
    fun playResumesTheEpisodeTheHeroIsAbout() {
        show(HomeSamples.full)
        onShownHero("home:play").performClick()
        assertEquals(listOf("resume:series:tt300:6:4"), taps)
    }

    @Test
    fun playPlaysATitleTheArtOpensItAndPlusAddsItToTheWatchlist() {
        show(HomeSamples.fullWithTitleHero)
        onShownHero("home:play").performClick()
        compose.onNodeWithTag("home:hero:tt100").performClick()
        onShownHero("home:details").performClick()
        onShownHero("home:watchlist").performClick()
        assertEquals(
            listOf("play:movie:tt100", "open:movie:tt100", "open:movie:tt100", "watchlist:movie:tt100"),
            taps,
        )
    }

    @Test
    fun aTappedCardOpensItsTitleAndAContinueCardResumes() {
        show(HomeSamples.full)
        compose.onNodeWithTag("home:list").performScrollToIndex(2)
        compose.onNode(hasContentDescription("Harbour Lights") and hasClickAction()).assertIsDisplayed().performClick()
        compose.onNode(hasContentDescription("The Night Desk, S2 · E3 · 31 min left")).performClick()
        assertEquals(listOf("open:movie:tt100", "resume:series:tt301:2:3"), taps)
    }

    @Test
    fun swipingTheHeroShowsTheNextTitleAndSeeAllOpensARow() {
        show(HomeSamples.full)
        // The next page is composed beside the one shown, out of view, until the swipe brings it in.
        compose.onNodeWithTag("home:hero:tt300").assertIsDisplayed()
        compose.onNodeWithTag("home:hero:tt100").assertIsNotDisplayed()
        compose.onNodeWithTag("home:hero").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithTag("home:hero:tt100").assertIsDisplayed()
        compose.onNodeWithTag("home:hero:tt300").assertIsNotDisplayed()
        compose.onNodeWithTag("home:list").performScrollToNode(hasText("See all"))
        compose.onNodeWithText("See all").performClick()
        assertEquals(listOf("seeAll:cinemeta/movie/top"), taps)
    }

    @Test
    fun thePageThePagerRestsOnIsReportedOnceItSettles() {
        show(HomeSamples.phone)
        assertEquals(listOf("heroShown:movie:tt100"), actions.calls)
        compose.onNodeWithTag("home:hero").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf("heroShown:movie:tt100", "heroShown:series:tt200"), actions.calls)
    }

    @Test
    fun aHeroPageShowsOnlyOnceItHasSettled() {
        val waiting = HomeSamples.phone.withFirstHero { it.copy(settled = false) }
        show(waiting)
        onShownHero("home:meta").assertDoesNotExist()
        onShownHero("home:play").assertDoesNotExist()

        change(HomeSamples.phone)
        onShownHero("home:meta").assertExists()
        onShownHero("home:play").assertExists()
    }

    @Test
    fun theWordsDoNotMoveWhenTheShownPageTurnsOutToHaveNoBadges() {
        val asking = HomeSamples.phone.withFirstHero { it.copy(badges = persistentListOf(), badgesKnown = false) }
        show(asking)
        val before = onShownHero("home:meta").fetchSemanticsNode().positionInRoot

        change(asking.withFirstHero { it.copy(badgesKnown = true) })
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        assertEquals(
            before,
            onShownHero("home:meta").fetchSemanticsNode().positionInRoot,
        )
    }

    @Test
    fun theTopRowOpensSettings() {
        show(HomeSamples.phone)
        compose.onNodeWithTag("home:settings").assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("settings"), taps)
    }

    @Test
    fun theHeroButtonsAreAtLeast48DpTall() {
        show(HomeSamples.fullWithTitleHero)
        onShownHero("home:play").assertHeightIsAtLeast(MIN_TARGET)
        onShownHero("home:details").assertHeightIsAtLeast(MIN_TARGET).assertWidthIsAtLeast(MIN_TARGET)
        onShownHero("home:watchlist").assertHeightIsAtLeast(MIN_TARGET).assertWidthIsAtLeast(MIN_TARGET)
    }

    @Test
    fun withNoAddOnsThereIsAWayToAddOne() {
        show(HomeSamples.noAddons)
        compose.onNodeWithTag("home:add").assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("addAddon"), taps)
    }

    @Test
    fun withNoCatalogsThereIsAWayToAddCinemeta() {
        show(HomeSamples.noCatalogs)
        compose.onNodeWithTag("home:add-cinemeta").assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("addCinemeta"), taps)
    }

    private fun settingsOpensFrom(state: HomeUiState, tag: String = "home:settings") {
        show(state)
        compose.onNodeWithTag(tag).assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("settings"), taps)
    }

    @Test fun settingsOpensFromTheHomeWithNoCatalogs() = settingsOpensFrom(HomeSamples.noCatalogs)

    @Test fun settingsOpensFromTheEmptyHome() = settingsOpensFrom(HomeSamples.empty)

    @Test fun settingsOpensFromTheHomeWithNoAddOns() = settingsOpensFrom(HomeSamples.noAddons)

    @Test fun settingsOpensFromTheOfflineHome() = settingsOpensFrom(HomeSamples.offline)

    @Test fun settingsOpensFromTheLoadingHome() = settingsOpensFrom(HomeSamples.loading, "home:settings-waiting")

    private companion object {
        val MIN_TARGET = 48.dp

        /** Longer than any motion the hero has. */
        const val SETTLED_MILLIS = 1_000L
    }
}
