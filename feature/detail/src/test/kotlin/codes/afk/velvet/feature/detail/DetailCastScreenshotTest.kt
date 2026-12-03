package codes.afk.velvet.feature.detail

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.bakeRoomGrain
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.CastSamples
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** The cast's row on the phone's title page, as [DetailPhoneScreenshotTest] shows the rest of it. */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class DetailCastScreenshotTest : ScreenshotTest() {
    private val actions = RecordingDetailActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
        bakeRoomGrain(ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density)
    }

    private fun show(state: DetailUiState) {
        compose.setContent { DetailPhoneHost(state, actions) }
        compose.waitForIdle()
        compose.onNodeWithTag("detail:list").performScrollToKey("cast")
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    private fun captureWindow(name: String) = capture(name, compose.onAllNodes(isRoot()).onFirst())

    @Test
    fun movie() {
        show(CastSamples.movie)
        captureWindow("phone-title-cast-movie")
    }

    @Test
    fun series() {
        show(CastSamples.series)
        captureWindow("phone-title-cast-series")
    }

    @Test
    fun beingLookedUp() {
        show(CastSamples.loading)
        captureWindow("phone-title-cast-loading")
    }

    @Test
    @Config(qualifiers = "w393dp-h873dp-440dpi", fontScale = 2f)
    fun atLargeType() {
        show(CastSamples.movie)
        captureWindow("phone-title-cast-large-type")
    }

    @Test
    fun aTapOpensThePerson() {
        show(CastSamples.movie)
        compose.onNodeWithTag("cast:2").assertIsDisplayed().performClick()
        assertEquals(listOf("person 2"), actions.calls)
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
