package codes.afk.velvet

import android.content.res.Configuration
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.ui.TopDestination
import org.junit.Assert.assertEquals
import org.junit.Test

class AppStartTest {
    @Test
    fun `a device in television mode is a TV`() {
        assertEquals(FormFactor.Tv, formFactorOf(Configuration.UI_MODE_TYPE_TELEVISION, hasLeanback = false))
    }

    @Test
    fun `a device with Leanback is a TV even when its UI mode says normal`() {
        assertEquals(FormFactor.Tv, formFactorOf(Configuration.UI_MODE_TYPE_NORMAL, hasLeanback = true))
    }

    @Test
    fun `anything else is a phone`() {
        assertEquals(FormFactor.Phone, formFactorOf(Configuration.UI_MODE_TYPE_NORMAL, hasLeanback = false))
        assertEquals(FormFactor.Phone, formFactorOf(Configuration.UI_MODE_TYPE_DESK, hasLeanback = false))
    }

    @Test
    fun `the app starts at Setup without an add-on and at Home with one`() {
        assertEquals(Setup, startFor(noAddons = true))
        assertEquals(Home, startFor(noAddons = false))
    }

    @Test
    fun `the navigation offers only pages that have a screen`() {
        assertEquals(
            listOf(
                TopDestination.Home,
                TopDestination.Movies,
                TopDestination.Series,
                TopDestination.Library,
                TopDestination.Search,
                TopDestination.Settings,
            ),
            TvDestinations.toList(),
        )
        assertEquals(
            listOf(TopDestination.Home, TopDestination.Search, TopDestination.Library, TopDestination.Settings),
            PhoneDestinations.toList(),
        )
    }
}
