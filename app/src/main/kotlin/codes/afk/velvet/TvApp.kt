package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.feature.home.HomeTvRoute
import codes.afk.velvet.feature.setup.SetupTvRoute

/**
 * The TV app: its own navigation display over an app-owned back stack. Back is handled by Navigation 3 through
 * NavigationEvent; a screen with something to undo (Home's tab, the row focus) handles it first, and the app leaves
 * when one screen is left. Each screen draws its own top navigation over its artwork.
 */
@Composable
internal fun TvApp(start: NavKey) {
    val backStack = rememberAppBackStack(start)
    val navigation = rememberHomeNavigation(backStack)
    VelvetTheme(FormFactor.Tv) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators =
                listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            entryProvider =
                entryProvider {
                    entry<Setup> { SetupTvRoute(onContinue = backStack::openHome) }
                    entry<Home> { HomeTvRoute(TvDestinations, navigation) }
                },
        )
    }
}
