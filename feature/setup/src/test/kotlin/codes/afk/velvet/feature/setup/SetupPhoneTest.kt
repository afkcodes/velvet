package codes.afk.velvet.feature.setup

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.setup.preview.SetupSamples
import codes.afk.velvet.feature.setup.ui.SetupPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * First run on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets, live glass): every
 * state as a screenshot, and the keyboard flow by touch.
 */
class SetupPhoneTest : PocoScreenshotTest() {
    private val added = mutableListOf<String>()
    private var toggles = 0
    private var edits = 0
    private var continued = false
    private var settingsOpened = 0
    private var restores = 0
    private val link = "stremio://addons.example.net/fake-config/manifest.json"

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(
        state: SetupUiState,
        firstRun: Boolean = false,
        keyboardPx: Int = 0,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        showOnPoco(keyboardPx) {
            VelvetTheme(FormFactor.Phone, paper, accent) {
                SetupPhoneScreen(
                    state,
                    { added += it },
                    { toggles++ },
                    { edits++ },
                    { continued = true },
                    onOpenSettings = if (firstRun) ({ settingsOpened++ }) else null,
                    onRestore = if (firstRun) ({ restores++ }) else null,
                )
            }
        }
    }

    private fun typeLink() = compose.onNodeWithTag("setup:link").performTextInput(link)

    @Test
    fun empty() {
        show(SetupSamples.empty)
        captureWindow("phone-setup-empty")
    }

    @Test
    fun adding() {
        show(SetupSamples.adding)
        typeLink()
        compose.waitForIdle()
        captureWindow("phone-setup-adding")
    }

    @Test
    fun notAnAddon() {
        show(SetupSamples.failed(SetupProblem.NotAnAddon))
        typeLink()
        compose.waitForIdle()
        captureWindow("phone-setup-error-not-an-addon")
    }

    @Test
    fun unreachable() {
        show(SetupSamples.failed(SetupProblem.Unreachable))
        captureWindow("phone-setup-error-unreachable")
    }

    @Test
    fun oneAddonAdded() {
        show(SetupSamples.added)
        captureWindow("phone-setup-added")
    }

    @Test
    fun theFirstRunWithAFullWall() {
        show(SetupSamples.walled, firstRun = true)
        captureWindow("phone-setup-wall-full")
    }

    @Test
    fun theFirstRunWithThreePostersRepeatedToFillTheWall() {
        show(SetupSamples.walledThree, firstRun = true)
        captureWindow("phone-setup-wall-repeated")
    }

    @Test
    fun theKeyboardsGoKeySubmitsTheLink() {
        show(SetupSamples.empty)
        typeLink()
        compose.onNodeWithTag("setup:link").performImeAction()
        assertEquals(listOf(link), added)
        assertTrue("typing was reported", edits > 0)
    }

    @Test
    fun theAddButtonSubmitsAndTheSwitchToggles() {
        show(SetupSamples.empty)
        typeLink()
        compose.onNodeWithTag("setup:add").performClick()
        compose.onNodeWithTag("setup:aiostreams").performClick()
        assertEquals(listOf(link), added)
        assertEquals(1, toggles)
    }

    @Test
    fun continueAppearsOnlyOnceAnAddonIsInstalled() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:continue").assertDoesNotExist()
    }

    @Test
    fun continueOpensHomeWhenAnAddonIsInstalled() {
        show(SetupSamples.added)
        compose.onNodeWithTag("setup:continue").assertIsEnabled().performClick()
        assertTrue(continued)
    }

    @Test
    fun everyControlForAddingIsAtLeast48DpTall() {
        show(SetupSamples.added)
        typeLink()
        listOf("setup:link", "setup:paste", "setup:add", "setup:aiostreams").forEach {
            compose.onNodeWithTag(it).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun continueIsAtLeast48DpTall() {
        show(SetupSamples.added)
        compose.onNodeWithTag("setup:continue").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun aLinkTypedOffersToMarkItAsAiostreams() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:aiostreams").assertDoesNotExist()
        typeLink()
        compose.waitForIdle()
        compose.onNodeWithTag("setup:aiostreams").assertExists()
        captureWindow("phone-setup-typed")
    }

    @Test
    fun theFirstRunOffersSettingsAndRestore() {
        show(SetupSamples.empty, firstRun = true)
        captureWindow("phone-setup-first-run")
    }

    @Test
    fun theFirstRunWithALinkTypedKeepsBoth() {
        show(SetupSamples.empty, firstRun = true)
        typeLink()
        compose.waitForIdle()
        captureWindow("phone-setup-first-run-typed")
    }

    @Test
    fun theSettingsCircleOpensSettings() {
        show(SetupSamples.empty, firstRun = true)
        compose.onNodeWithTag("setup:settings").performClick()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun theRestorePillStartsARestore() {
        show(SetupSamples.empty, firstRun = true)
        compose.onNodeWithTag("setup:restore").performClick()
        assertEquals(1, restores)
    }

    @Test
    fun settingsAndRestoreAreAtLeast48DpTall() {
        show(SetupSamples.empty, firstRun = true)
        listOf("setup:settings", "setup:restore").forEach { compose.onNodeWithTag(it).assertHeightIsAtLeast(48.dp) }
    }

    @Test
    fun withoutTheFirstRunThereIsNeitherSettingsNorRestore() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:settings").assertDoesNotExist()
        compose.onNodeWithTag("setup:restore").assertDoesNotExist()
    }

    @Test
    fun onceAnAddonIsInTheRestorePillIsGone() {
        show(SetupSamples.added, firstRun = true)
        compose.onNodeWithTag("setup:restore").assertDoesNotExist()
        compose.onNodeWithTag("setup:settings").assertExists()
    }

    @Test
    fun withTheKeyboardUpNothingIsUnderTheAddPill() {
        show(SetupSamples.addedByOffer, firstRun = true, keyboardPx = KEYBOARD_PX)
        typeLink()
        compose.waitForIdle()
        captureWindow("phone-setup-keyboard")

        val pillTop = compose.onNodeWithTag("setup:add").fetchSemanticsNode().boundsInRoot.top
        // Scroll to the end of the page (the note), then measure the last row where it really is (its layout position
        // is not clipped).
        compose.onNodeWithTag("setup:note").performScrollTo()
        compose.waitForIdle()
        val row = compose.onNodeWithTag("setup:added:a4").fetchSemanticsNode().layoutInfo.coordinates
        val lastRow = row.positionInRoot().y + row.size.height
        assertTrue("the last row ($lastRow) ends above the pill ($pillTop)", lastRow <= pillTop)
        captureWindow("phone-setup-keyboard-scrolled")
    }

    @Test
    fun withTheKeyboardUpTheAddPillStaysAboveIt() {
        show(SetupSamples.empty, keyboardPx = KEYBOARD_PX)
        val root = compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot.height
        val pillBottom = compose.onNodeWithTag("setup:add").fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(
            "the pill ($pillBottom) is above the keyboard (${root - KEYBOARD_PX})",
            pillBottom <= root - KEYBOARD_PX,
        )
    }

    @Test
    fun addedAddonsSayWhatTheirManifestsOffer() {
        show(SetupSamples.addedByOffer)
        captureWindow("phone-setup-added-offers")
    }

    @Test
    fun theFirstRunOnPaper() {
        show(SetupSamples.empty, firstRun = true, paper = Paper.Paper, accent = Accent.Azure)
        captureWindow("phone-setup-paper-first-run")
    }

    @Test
    fun theWallOnPaperFadesIntoThePaper() {
        show(SetupSamples.walled, firstRun = true, paper = Paper.Paper, accent = Accent.Azure)
        captureWindow("phone-setup-paper-wall")
    }

    @Test
    fun aLinkMarkedAsAiostreamsOnPaperTurnsTheSwitchToTheAccent() {
        show(SetupSamples.marked, paper = Paper.Paper, accent = Accent.Azure)
        typeLink()
        compose.waitForIdle()
        captureWindow("phone-setup-paper-marked")
    }

    @Test
    fun addedAddonsOnPaper() {
        show(SetupSamples.added, paper = Paper.Paper, accent = Accent.Azure)
        captureWindow("phone-setup-paper-added")
    }

    @Test
    fun whileALinkIsCheckedOnPaperAPillSaysSo() {
        show(SetupSamples.adding, paper = Paper.Paper, accent = Accent.Azure)
        typeLink()
        compose.waitForIdle()
        compose.onNodeWithTag("setup:checking").assertExists()
        captureWindow("phone-setup-paper-checking")
    }

    @Test
    fun aLinkMarkedAsAiostreamsOnInkWithMoss() {
        show(SetupSamples.marked, paper = Paper.Ink, accent = Accent.Moss)
        typeLink()
        compose.waitForIdle()
        captureWindow("phone-setup-ink-moss-marked")
    }

    @Test
    fun whatWentWrongOnPaper() {
        show(SetupSamples.failed(SetupProblem.Unreachable), paper = Paper.Paper, accent = Accent.Azure)
        captureWindow("phone-setup-paper-error")
    }

    private companion object {
        const val KEYBOARD_PX = 800
    }
}
