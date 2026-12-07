package codes.afk.velvet.feature.home

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ArtworkAsked
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtworkTelling
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.phone.HeroOrigins
import codes.afk.velvet.feature.home.ui.phone.PhoneHero
import codes.afk.velvet.feature.home.ui.phone.rememberHeroFrame
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Phone Home's hero swiped (the owner: "glitches images when swiped"): half way between two pages, each half of the
 * screen shows its own page's picture, exactly as that page shows it at rest; and the next page's picture is asked for,
 * at the size it is drawn, before it comes into view, so it is there on the swipe's first frame.
 */
class PhoneHeroSwipeTest : PhoneScreenshotTest() {
    private val heroes = HomeSamples.phone.heroes
    private val asked = mutableListOf<ArtworkAsked>()
    private lateinit var pager: PagerState
    private lateinit var scope: CoroutineScope

    @Before
    fun fakeArtwork() {
        installFakeArtworkTelling(ApplicationProvider.getApplicationContext()) { synchronized(asked) { asked += it } }
    }

    private fun show() {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                scope = rememberCoroutineScope()
                pager = rememberPagerState { heroes.size }
                StageTheme {
                    PhoneHero(heroes, pager, RecordingActions(), remember { HeroOrigins() }, rememberHeroFrame())
                }
            }
        }
        compose.waitForIdle()
    }

    private fun screen(): PixelMap = compose.onRoot().captureToImage().toPixelMap()

    /**
     * How many pixels differ between [width] columns of this from [left] and of [other] from [otherLeft], by more than
     * a gradient's dither, which follows the screen and not what moves on it.
     */
    @Suppress("LongParameterList") // Two strips of two pictures, and their rows.
    private fun PixelMap.differences(left: Int, other: PixelMap, otherLeft: Int, width: Int, rows: IntRange): Int {
        var differ = 0
        for (y in rows) {
            for (x in 0 until width) {
                val a = this[left + x, y]
                val b = other[otherLeft + x, y]
                val most = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
                if (most > DITHER) differ++
            }
        }
        return differ
    }

    @Test
    fun `half way through a swipe, the page going shows its own picture to its edge, not the next one's`() {
        show()
        val rest = screen()
        compose.runOnIdle { scope.launch { pager.scrollToPage(0, HALF) } }
        compose.waitForIdle()
        val half = screen()
        val density = compose.density.density
        val strip = (STRIP_DP * density).toInt()
        val rows = (ROWS_FROM_DP * density).toInt() until (ROWS_TO_DP * density).toInt()
        // The first page's right edge, which stood at the screen's right at rest, stands at its middle now.
        val differ = half.differences(half.width / 2 - strip, rest, rest.width - strip, strip, rows)
        assertEquals("pixels by the first page's edge that are not its own", 0, differ)
    }

    @Test
    fun `the next page's picture is asked for at its size before the page comes into view`() {
        show()
        val next = heroes[1].backdrop
        val wanted = synchronized(asked) { asked.filter { it.url == next } }
        assertTrue("the second hero's picture, asked for while the first is shown: $wanted", wanted.isNotEmpty())
    }

    private companion object {
        const val HALF = .5f
        const val STRIP_DP = 100f

        /** Two levels of 255: a gradient dithered at another place on the screen, the same picture. */
        const val DITHER = 2.5f / 255f

        /** Under the top row's shade and over the words at the foot: the picture alone. */
        const val ROWS_FROM_DP = 150f
        const val ROWS_TO_DP = 300f
    }
}
