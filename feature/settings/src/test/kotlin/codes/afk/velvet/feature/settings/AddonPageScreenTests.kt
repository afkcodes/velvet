package codes.afk.velvet.feature.settings

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.addon.AddonConnection
import codes.afk.velvet.feature.settings.addon.AddonOffer
import codes.afk.velvet.feature.settings.addon.AddonPage
import codes.afk.velvet.feature.settings.addon.AddonPageActions
import codes.afk.velvet.feature.settings.addon.AddonPageContent
import codes.afk.velvet.feature.settings.addon.AddonPageProblem
import codes.afk.velvet.feature.settings.addon.AddonPageUiState
import codes.afk.velvet.feature.settings.addon.ui.phone.AddonPagePhoneScreen
import codes.afk.velvet.feature.settings.addon.ui.phone.secondsLabel
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** An add-on's page in every state it draws: made up, with only a masked link. */
internal object AddonPageSamples {
    private val aiostreams =
        AddonPage(
            name = "AIOStreams",
            description =
                "Your own AIOStreams on the home server. It asks your debrid service and returns the releases " +
                    "Velvet plays.",
            logo = null,
            offers = persistentListOf(AddonOffer.Streams, AddonOffer.Subtitles, AddonOffer.Search),
            connection = AddonConnection.Connected,
            lastAnswerAt = Instant.parse("2026-11-23T10:00:00Z"),
            lastAnswerTook = 400.milliseconds,
            isEnabled = true,
            maskedLink = "https://aio.•••••••••/manifest.json",
            answeredPercent = 99,
            usualAnswer = 600.milliseconds,
            isChecking = false,
            isAiostreams = true,
        )

    val connected = AddonPageUiState(AddonPageContent.Loaded(aiostreams))

    val notAnswering =
        AddonPageUiState(
            AddonPageContent.Loaded(
                aiostreams.copy(
                    connection = AddonConnection.NotAnswering,
                    answeredPercent = 62,
                    usualAnswer = 4.seconds,
                )
            )
        )

    val checking = AddonPageUiState(AddonPageContent.Loaded(aiostreams.copy(isChecking = true)))

    val off =
        AddonPageUiState(AddonPageContent.Loaded(aiostreams.copy(isEnabled = false, connection = AddonConnection.Off)))

    val neverAsked =
        AddonPageUiState(
            AddonPageContent.Loaded(
                aiostreams.copy(
                    connection = AddonConnection.NotChecked,
                    lastAnswerTook = null,
                    answeredPercent = null,
                    usualAnswer = null,
                    description = null,
                )
            )
        )

    val problem = connected.copy(problem = AddonPageProblem.CouldNotSave)

    val gone = AddonPageUiState(AddonPageContent.Gone)
}

private class RecordingAddonActions : AddonPageActions {
    val calls = mutableListOf<String>()

    override fun onEnabled(enabled: Boolean) {
        calls += "enabled:$enabled"
    }

    override fun onCheck() {
        calls += "check"
    }

    override fun onRemove() {
        calls += "remove"
    }

    override fun onProblemShown() {
        calls += "problemShown"
    }

    override fun onBack() {
        calls += "back"
    }
}

/** Every state of an add-on's page on the phone at the POCO's size, and touch. */
class AddonPagePhoneTest : PocoScreenshotTest() {
    private val actions = RecordingAddonActions()

    private fun show(state: AddonPageUiState, name: String? = null, paper: Paper = Paper.Ink) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, if (paper == Paper.Ink) Accent.Scarlet else Accent.Moss) {
                AddonPagePhoneScreen(state, actions)
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun connected() = show(AddonPageSamples.connected, "phone-addon-connected")

    @Test fun onCharcoal() = show(AddonPageSamples.connected, "phone-addon-charcoal-moss", Paper.Charcoal)

    @Test fun notAnswering() = show(AddonPageSamples.notAnswering, "phone-addon-not-answering")

    @Test fun checking() = show(AddonPageSamples.checking, "phone-addon-checking")

    @Test fun switchedOff() = show(AddonPageSamples.off, "phone-addon-off")

    @Test fun neverAsked() = show(AddonPageSamples.neverAsked, "phone-addon-never-asked")

    @Test
    fun `the status says how fast it last answered`() {
        show(AddonPageSamples.connected)
        compose
            .onNode(hasText("Connected · answered in 0.4 s") and hasAnyAncestor(hasTestTag("addon:status")))
            .assertExists()
    }

    @Test
    fun `the switch, Check it now and Back call their actions`() {
        show(AddonPageSamples.connected)

        compose.onNodeWithTag("addon:use").performClick()
        compose.onNodeWithTag("addon:check").performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("enabled:false", "check", "back"), actions.calls)
    }

    @Test
    fun `Remove takes a second tap, and asks no more after a few seconds`() {
        show(AddonPageSamples.connected)

        compose.onNodeWithTag("addon:remove").performClick()
        assertEquals(emptyList<String>(), actions.calls)
        captureWindow("phone-addon-remove-asks")
        compose.mainClock.advanceTimeBy(4_500)
        compose.onNodeWithTag("addon:remove").performClick()
        assertEquals(emptyList<String>(), actions.calls)
        compose.onNodeWithTag("addon:remove").performClick()

        assertEquals(listOf("remove"), actions.calls)
    }

    @Test
    fun `a page whose add-on is gone goes back by itself`() {
        show(AddonPageSamples.gone)
        assertEquals(listOf("back"), actions.calls)
    }

    @Test
    fun `a problem is told once and then cleared`() {
        show(AddonPageSamples.problem)
        compose.mainClock.advanceTimeBy(4_500)
        compose.waitForIdle()

        assertEquals(listOf("problemShown"), actions.calls)
    }
}

class SecondsLabelTest {
    @Test
    fun `under ten seconds an answer time keeps a tenth, from ten it is whole seconds`() {
        assertEquals("0.4 s", secondsLabel(400.milliseconds))
        assertEquals("1.3 s", secondsLabel(1_250.milliseconds))
        assertEquals("12 s", secondsLabel(12_400.milliseconds))
    }
}
