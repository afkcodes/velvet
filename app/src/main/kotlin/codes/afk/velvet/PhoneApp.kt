package codes.afk.velvet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import codes.afk.velvet.core.designsystem.frost.ChromeFade
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.Streams
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.feature.home.HomePhoneRoute
import codes.afk.velvet.feature.library.LibraryPhoneRoute
import codes.afk.velvet.feature.player.PlayerPhoneRoute
import codes.afk.velvet.feature.search.SearchPhoneRoute
import codes.afk.velvet.feature.settings.SettingsPhoneRoute
import codes.afk.velvet.feature.setup.SetupPhoneRoute
import codes.afk.velvet.feature.streams.StreamsPhoneRoute

/**
 * The phone app: its own navigation display over an app-owned back stack, and over it, on the top-level pages (Home,
 * Search, Library), the floating tab bar: a capsule of frost over a soft strip that blurs and darkens what scrolls
 * under it (not on Setup, Settings, the stream list or the player). Edge to edge: the pages draw under the status bar
 * and the tab bar themselves and end with room to scroll clear of it. Back goes through Navigation 3's NavigationEvent
 * handling, so the predictive back gesture works.
 */
@Composable
internal fun PhoneApp(start: NavKey, launcher: PlayLauncher) {
    val backStack = rememberAppBackStack(start)
    val navigation = rememberHomeNavigation(backStack, launcher)
    val searchNavigation = rememberSearchNavigation(backStack, launcher)
    val libraryNavigation = rememberLibraryNavigation(backStack, launcher)
    val settingsNavigation = rememberSettingsNavigation(backStack)
    // The pages, which the tab bar and the strip under it frost.
    val pages = rememberBackdrop()
    VelvetTheme(FormFactor.Phone) {
        Box(Modifier.fillMaxSize().background(VelvetColors.page)) {
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.fillMaxSize().backdropSource(pages),
                onBack = { backStack.removeLastOrNull() },
                entryDecorators =
                    listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                entryProvider =
                    entryProvider {
                        entry<Setup> { SetupPhoneRoute(onContinue = backStack::openHome) }
                        entry<Home> { HomePhoneRoute(navigation) }
                        entry<Search> { SearchPhoneRoute(searchNavigation) }
                        entry<Library> { LibraryPhoneRoute(libraryNavigation) }
                        entry<Settings> { SettingsPhoneRoute(settingsNavigation) }
                        entry<Streams> { key ->
                            StreamsPhoneRoute(
                                key.type,
                                key.videoId,
                                key.title,
                                rememberStreamsNavigation(backStack, key),
                            )
                        }
                        entry<Player> { key ->
                            PlayerPhoneRoute(
                                key.type,
                                key.videoId,
                                key.title,
                                rememberPlayerNavigation(backStack, key),
                            )
                        }
                    },
            )
            val current = backStack.lastOrNull()?.topDestination()
            if (current != null && showsTabBar(PhoneDestinations, backStack.lastOrNull())) {
                ChromeFade(pages, Modifier.align(Alignment.BottomCenter))
                PhoneTabBar(
                    PhoneDestinations,
                    current = current,
                    onSelect = backStack::select,
                    backdrop = pages,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
