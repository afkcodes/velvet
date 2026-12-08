package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.settings.subtitles.PreviewFrame
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleActions
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleUiState
import codes.afk.velvet.feature.settings.subtitles.ui.phone.COLOR_SHEET
import codes.afk.velvet.feature.settings.subtitles.ui.phone.DARKNESS_SHEET
import codes.afk.velvet.feature.settings.subtitles.ui.phone.SubtitleStylePhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The subtitle style page in each of its states. */
internal object SubtitleStyleSamples {
    val neutral = SubtitleStyleUiState(frame = PreviewFrame.Neutral)

    val lastWatched = SubtitleStyleUiState(frame = PreviewFrame.Art("https://img.example.net/sev-2-3.jpg"))

    val boxed =
        neutral.copy(
            style =
                SubtitleStyle(
                    size = SubtitleSize.Huge,
                    color = SubtitleColor.Yellow,
                    edge = SubtitleEdge.Box,
                    boxDarkness = BoxDarkness.Dark,
                    height = SubtitleHeight.Raised,
                    keepClearOfControls = false,
                )
        )

    val outlined =
        neutral.copy(
            style = SubtitleStyle(size = SubtitleSize.Small, edge = SubtitleEdge.Outline, height = SubtitleHeight.Low)
        )

    val finding = SubtitleStyleUiState()

    val problem = neutral.copy(couldNotSave = true)
}

/** Records what the viewer did on the page, in order. */
internal class RecordingStyleActions : SubtitleStyleActions {
    val calls = mutableListOf<String>()

    override fun onSize(size: SubtitleSize) {
        calls += "size:$size"
    }

    override fun onColor(color: SubtitleColor) {
        calls += "color:$color"
    }

    override fun onEdge(edge: SubtitleEdge) {
        calls += "edge:$edge"
    }

    override fun onBoxDarkness(darkness: BoxDarkness) {
        calls += "box:$darkness"
    }

    override fun onHeight(height: SubtitleHeight) {
        calls += "height:$height"
    }

    override fun onKeepClear(on: Boolean) {
        calls += "keepClear:$on"
    }

    override fun onReset() {
        calls += "reset"
    }

    override fun onProblemShown() {
        calls += "problemShown"
    }

    override fun onBack() {
        calls += "back"
    }
}

/**
 * The subtitle style page on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), pushed over Settings under the app's one sheet; and touch.
 */
class SubtitleStylePhoneTest : PocoScreenshotTest() {
    private val actions = RecordingStyleActions()
    private lateinit var sheet: SheetState

    @Before
    fun art() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: SubtitleStyleUiState, name: String? = null, paper: Paper = Paper.Ink) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, if (paper == Paper.Ink) Accent.Scarlet else Accent.Moss) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        SubtitleStylePhoneScreen(state, actions, Modifier.backdropSource(pages))
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun neutralFrame() = show(SubtitleStyleSamples.neutral, "phone-subtitle-style")

    @Test fun onCharcoal() = show(SubtitleStyleSamples.neutral, "phone-subtitle-style-charcoal-moss", Paper.Charcoal)

    @Test fun theTitleWatchedLast() = show(SubtitleStyleSamples.lastWatched, "phone-subtitle-style-last-watched")

    @Test fun hugeYellowInADarkBox() = show(SubtitleStyleSamples.boxed, "phone-subtitle-style-box")

    @Test fun smallWithAnOutline() = show(SubtitleStyleSamples.outlined, "phone-subtitle-style-outline")

    @Test fun findingTheFrame() = show(SubtitleStyleSamples.finding, "phone-subtitle-style-finding")

    @Test
    fun scrolledToTheFoot() {
        show(SubtitleStyleSamples.neutral)
        compose.onNodeWithTag("subtitle-style:reset").performScrollTo()
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-subtitle-style-scrolled")
    }

    @Test
    fun colourChoices() {
        show(SubtitleStyleSamples.neutral)
        compose.onNodeWithTag("subtitle-style:color").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(COLOR_SHEET))
        captureWindow("phone-subtitle-style-colours")
    }

    @Test
    fun `the segments choose the size, the edge and the height`() {
        show(SubtitleStyleSamples.neutral)

        compose.onNodeWithText("Huge").performClick()
        compose.onNodeWithText("Outline").performClick()
        compose.onNodeWithText("Raised").performScrollTo().performClick()

        assertEquals(listOf("size:Huge", "edge:Outline", "height:Raised"), actions.calls)
        compose.onNodeWithText("Large").assertIsSelected()
    }

    @Test
    fun `the colour sheet ticks the colour chosen, and picking one calls the action and lowers it`() {
        show(SubtitleStyleSamples.boxed)

        compose.onNodeWithTag("subtitle-style:color").performClick()
        compose.onNodeWithTag("sheet:choice:Yellow").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:Cyan").performClick()
        compose.waitForIdle()

        assertEquals(listOf("color:Cyan"), actions.calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `the box darkness sheet offers 40, 60 and 80 percent`() {
        show(SubtitleStyleSamples.neutral)

        compose.onNodeWithTag("subtitle-style:box-darkness").performScrollTo().performClick()
        assertTrue(sheet.isShowing(DARKNESS_SHEET))
        compose.onNodeWithTag("sheet:choice:60 %").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:80 %").performClick()

        assertEquals(listOf("box:Dark"), actions.calls)
    }

    @Test
    fun `keeping clear of the controls flips, the default style comes back, and Back leaves`() {
        show(SubtitleStyleSamples.neutral)

        compose.onNodeWithTag("subtitle-style:keep-clear").performScrollTo().performClick()
        compose.onNodeWithTag("subtitle-style:reset").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("keepClear:false", "reset", "back"), actions.calls)
    }

    @Test
    fun `the preview draws its two lines with the player's renderer`() {
        show(SubtitleStyleSamples.neutral)

        compose.onNodeWithText("We were never supposed\nto find this place.").assertIsDisplayed()
    }

    @Test
    fun `a choice that could not be saved is told once and then cleared`() {
        show(SubtitleStyleSamples.problem, "phone-subtitle-style-problem")
        compose.mainClock.advanceTimeBy(4_500)
        compose.waitForIdle()

        assertEquals(listOf("problemShown"), actions.calls)
    }

    private companion object {
        const val STRIP_SETTLED_MILLIS = 500L
    }
}
