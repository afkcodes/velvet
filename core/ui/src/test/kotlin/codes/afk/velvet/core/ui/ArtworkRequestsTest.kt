package codes.afk.velvet.core.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.testing.metaPreview
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val POSTER = "https://img.example.net/tt1.jpg"
private const val STILL = "https://img.example.net/tt5-still.jpg"
private const val BACKDROP = "https://img.example.net/hero-tt1.jpg"
private const val LOGO = "https://img.example.net/tt1-wide-logo.png"

/**
 * What each kind of artwork asks the image loader for on a 1080p TV (960 x 540 dp at 2x): decoded for the size it is
 * drawn at and never larger, into graphics memory unless something must read its pixels, and kept in memory under that
 * size. Recorded as the requests reach the loader.
 */
class ArtworkRequestsTest : TvScreenshotTest() {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val asked = mutableListOf<Asked>()

    /** A request as it reached the loader, with the size it resolved to. */
    private class Asked(val request: ImageRequest, val size: Size) {
        val url: String = request.data.toString()
    }

    @Before
    fun recordRequests() {
        installFakeArtwork(context) { chain ->
            asked += Asked(chain.request, chain.size)
            chain.proceed()
        }
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { content() } }
        compose.waitForIdle()
    }

    private fun only(url: String): Asked = asked.filter { it.url == url }.distinctBy { it.size }.single()

    private fun Asked.assertPicture(width: Int, height: Int) {
        assertEquals(Size(width, height), size)
        assertEquals("cut to fill its box", Scale.FILL, request.scale)
        assertEquals("never decoded larger than its source", Precision.INEXACT, request.precision)
        assertTrue("in graphics memory", request.allowHardware)
        assertEquals("kept under its size", "${width}x$height", request.memoryCacheKeyExtras[DECODED_FOR])
    }

    @Test
    fun aPosterIsDecodedForItsCardIntoGraphicsMemory() {
        show { TvPosterCard(metaPreview("tt1"), onClick = {}) }
        only(POSTER).assertPicture(224, 336)
    }

    @Test
    fun aContinueCardIsDecodedForItsCard() {
        val card = ContinueCardModel("tt5:1:1", "tt5", ContentType.Series, "Severance", "S1 · E1", null, .3f, STILL)
        show { TvContinueCard(card, onClick = {}, onLongClick = {}) }
        only(STILL).assertPicture(400, 225)
    }

    @Test
    fun theBackdropIsDecodedForTheScreenAndNoLarger() {
        show {
            Box(Modifier.fillMaxSize()) {
                Image(rememberArtwork(BACKDROP, 960.dp, 540.dp), null, Modifier.fillMaxSize())
            }
        }
        only(BACKDROP).assertPicture(1920, 1080)
    }

    @Test
    fun aLogoIsDecodedToFitItsBoxNotToCoverIt() {
        show { LogoImage(LOGO, false, "Title", 300.dp, 96.dp, name = {}) }
        val logo = only(LOGO)
        assertEquals(Size(600, 192), logo.size)
        assertEquals("fitted inside its box, as it is drawn", Scale.FIT, logo.request.scale)
        assertEquals(Precision.INEXACT, logo.request.precision)
        assertEquals(listOf(TrimLogoMargins), logo.request.transformations)
    }

    @Test
    fun aCardAsksForItsLightsSmallReadableCopyOnlyWhenItIsLit() {
        show { TvPosterCard(metaPreview("tt1"), onClick = {}) }
        assertEquals("before focus: the card's picture only", 1, asked.count { it.url == POSTER })

        compose.onNodeWithContentDescription("Title tt1").requestFocus()
        compose.waitForIdle()

        val copy = asked.single { it.url == POSTER && it.size != Size(224, 336) }
        assertEquals(Size(7, 10), copy.size)
        assertFalse("read in software", copy.request.allowHardware)
        assertEquals("7x10", copy.request.memoryCacheKeyExtras[DECODED_FOR])
    }
}
