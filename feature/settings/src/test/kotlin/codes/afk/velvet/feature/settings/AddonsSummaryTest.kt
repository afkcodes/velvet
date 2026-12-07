package codes.afk.velvet.feature.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.phone.summary
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What Settings' one Add-ons row says of the add-ons, in the app's own words. */
@RunWith(RobolectricTestRunner::class)
class AddonsSummaryTest {
    private val texts = SettingsTexts(ApplicationProvider.getApplicationContext<Context>().resources)

    private fun addon(key: String, status: AddonStatus = AddonStatus.Ready) =
        AddonRow(
            key,
            "Add-on $key",
            persistentListOf(),
            status,
            isAiostreams = false,
            canMoveUp = false,
            canMoveDown = false,
        )

    private fun summaryOf(vararg addons: AddonRow) = addons.toList().summary(texts)

    @Test
    fun `none yet says so, in the row's own ink`() {
        assertEquals("None yet" to null, summaryOf())
    }

    @Test
    fun `one or several connected are counted, in the row's own ink`() {
        assertEquals("1 connected" to null, summaryOf(addon("a")))
        assertEquals("3 connected" to null, summaryOf(addon("a"), addon("b"), addon("c")))
    }

    @Test
    fun `switched-off add-ons are not counted as connected, and all off says so`() {
        assertEquals("2 connected" to null, summaryOf(addon("a"), addon("b", AddonStatus.Off), addon("c")))
        assertEquals("All off" to null, summaryOf(addon("a", AddonStatus.Off), addon("b", AddonStatus.Off)))
    }

    @Test
    fun `add-ons that need setup are said instead, in amber, one or several`() {
        assertEquals("1 needs setup" to Status.Warning, summaryOf(addon("a"), addon("b", AddonStatus.NeedsSetup)))
        assertEquals(
            "2 need setup" to Status.Warning,
            summaryOf(addon("a", AddonStatus.NeedsSetup), addon("b", AddonStatus.NeedsSetup), addon("c")),
        )
    }

    @Test
    fun `add-ons not answering are said first, in amber, one or several`() {
        assertEquals(
            "1 not answering" to Status.Warning,
            summaryOf(addon("a", AddonStatus.NeedsSetup), addon("b", AddonStatus.NotAnswering), addon("c")),
        )
        assertEquals(
            "2 not answering" to Status.Warning,
            summaryOf(addon("a", AddonStatus.NotAnswering), addon("b", AddonStatus.NotAnswering)),
        )
    }
}
