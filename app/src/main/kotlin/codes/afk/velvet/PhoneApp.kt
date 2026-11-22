package codes.afk.velvet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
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
import codes.afk.velvet.core.ui.PhoneBottomBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.HomePhoneRoute
import codes.afk.velvet.feature.library.LibraryPhoneRoute
import codes.afk.velvet.feature.player.PlayerPhoneRoute
import codes.afk.velvet.feature.search.SearchPhoneRoute
import codes.afk.velvet.feature.settings.SettingsPhoneRoute
import codes.afk.velvet.feature.setup.SetupPhoneRoute
import codes.afk.velvet.feature.streams.StreamsPhoneRoute

/**
 * The phone app: its own navigation display over an app-owned back stack, with the bottom bar under it on the top-level
 * screens, once there is more than one to go to (not on Setup, the stream list or the player, which are full screens).
 * Edge to edge: the screens draw under the status bar themselves and the bar keeps clear of the system navigation bar.
 * Back goes through Navigation 3's NavigationEvent handling, so the predictive back gesture works.
 */
@Composable
internal fun PhoneApp(start: NavKey, launcher: PlayLauncher) {
    val backStack = rememberAppBackStack(start)
    val navigation = rememberHomeNavigation(backStack, launcher)
    val searchNavigation = rememberSearchNavigation(backStack, launcher)
    val libraryNavigation = rememberLibraryNavigation(backStack, launcher)
    val settingsNavigation = rememberSettingsNavigation(backStack)
    VelvetTheme(FormFactor.Phone) {
        Column(Modifier.fillMaxSize().background(VelvetColors.page)) {
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.weight(1f),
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
            if (current != null && showsBottomBar(PhoneDestinations, backStack.lastOrNull())) {
                PhoneBottomBar(PhoneDestinations, current = current, onSelect = backStack::select)
            }
        }
    }
}
