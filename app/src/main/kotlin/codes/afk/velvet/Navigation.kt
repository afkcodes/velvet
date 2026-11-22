package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.NavKeysConfiguration
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.HomeNavigation
import kotlinx.collections.immutable.persistentListOf

/**
 * The pages of the TV's top navigation that have a screen. Home, Movies and Series are tabs of the Home screen. Search,
 * Library and Settings are added here, with their entries in the nav hosts, by the milestones that build them: a page
 * that is not built is not in the bar, so the bar has no dead entry.
 */
internal val TvDestinations = persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series)

/** The pages of the phone's bottom navigation that have a screen; Search, Library and Settings follow, as above. */
internal val PhoneDestinations = persistentListOf(TopDestination.Home)

/** The app's back stack, saved and restored with the activity. Back leaves the app when one key is left. */
@Composable
internal fun rememberAppBackStack(start: NavKey): NavBackStack<NavKey> =
    rememberNavBackStack(NavKeysConfiguration, start)

/** Setup is done (or abandoned): Home is the one screen left, whatever was under it. */
internal fun NavBackStack<NavKey>.openHome() {
    clear()
    add(Home)
}

/** A page of the phone's bottom navigation was chosen. Only Home exists; the others are not in the bar until built. */
internal fun NavBackStack<NavKey>.select(destination: TopDestination) {
    when (destination) {
        TopDestination.Home -> if (lastOrNull() != Home) openHome()
        else -> Unit
    }
}

/** Adding another add-on from Home: Setup goes on top, and Back returns to Home. */
internal fun NavBackStack<NavKey>.openSetup() {
    if (lastOrNull() != Setup) add(Setup)
}

/**
 * What Home does with a title. Detail, Streams and Player are built by later milestones (M5b, M6b), which register
 * their entries and push their keys here; until then a card's click leads nowhere, and nothing can crash on a key
 * without an entry.
 */
@Composable
internal fun rememberHomeNavigation(backStack: NavBackStack<NavKey>): HomeNavigation =
    remember(backStack) {
        HomeNavigation(
            onOpenTitle = { _: ContentType, _: String -> },
            onPlayTitle = { _: ContentType, _: String -> },
            onResume = { _: ContentType, _: String -> },
            onAddAddon = backStack::openSetup,
        )
    }
