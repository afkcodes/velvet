package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.library.LibraryNavigation
import codes.afk.velvet.feature.search.SearchNavigation
import codes.afk.velvet.feature.settings.SettingsNavigation
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

// The top-level pages: which the navigation bars offer, how choosing one changes the stack, and what each does.

/** The pages of the TV's top bar. Home, Movies and Series are tabs of the Home screen; the others are screens. */
internal val TvDestinations =
    persistentListOf(
        TopDestination.Home,
        TopDestination.Movies,
        TopDestination.Series,
        TopDestination.Library,
        TopDestination.Search,
        TopDestination.Settings,
    )

/** The pages of the phone's bottom navigation: the four top-level screens. */
internal val PhoneDestinations =
    persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library, TopDestination.Settings)

/**
 * Whether the phone shows its bottom bar over [top]: on a top-level screen, and only when there are at least two
 * [destinations] to choose between.
 */
internal fun showsBottomBar(destinations: List<TopDestination>, top: NavKey?): Boolean =
    destinations.size >= 2 && destinations.any { it.key() == top }

/** The screen a page of the bottom navigation leads to; null for the pages that are only tabs of Home. */
internal fun TopDestination.key(): NavKey? =
    when (this) {
        TopDestination.Home -> Home
        TopDestination.Search -> Search
        TopDestination.Library -> Library
        TopDestination.Settings -> Settings
        TopDestination.Movies,
        TopDestination.Series -> null
    }

/** The page of the bottom navigation this screen belongs to; null for full screens (Setup, the list, the player). */
internal fun NavKey.topDestination(): TopDestination? = PhoneDestinations.firstOrNull { it.key() == this }

/**
 * A page of the phone's bottom navigation was chosen. The pages are top level: choosing one replaces the stack, with
 * Home under every other page, so Back from Library, Search or Settings goes to Home and Back from Home leaves.
 */
internal fun NavBackStack<NavKey>.select(destination: TopDestination) {
    val target = destination.key() ?: return
    if (lastOrNull() == target) return
    clear()
    add(Home)
    if (target != Home) add(target)
}

/**
 * What Search does with a result. Until a title's own page arrives (Detail, M5b) a result opens its stream list, the
 * way a play button does; looking the title up takes a moment (it is cached), so it runs off the click.
 */
@Composable
internal fun rememberSearchNavigation(backStack: NavBackStack<NavKey>, launcher: PlayLauncher): SearchNavigation {
    val scope = rememberCoroutineScope()
    return remember(backStack, launcher, scope) {
        SearchNavigation(
            onOpenTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(backStack::push) }
            },
            onSelectDestination = backStack::select,
        )
    }
}

/** What the Library does with a poster: open the title as Search does, or resume the video the viewer was in. */
@Composable
internal fun rememberLibraryNavigation(backStack: NavBackStack<NavKey>, launcher: PlayLauncher): LibraryNavigation {
    val scope = rememberCoroutineScope()
    return remember(backStack, launcher, scope) {
        LibraryNavigation(
            onOpenTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(backStack::push) }
            },
            onResume = { type: ContentType, videoId: String ->
                scope.launch { backStack.push(launcher.forResume(type, videoId)) }
            },
            onSelectDestination = backStack::select,
        )
    }
}

/** What Settings does: adding an add-on goes through the same Setup screen as the first one. */
@Composable
internal fun rememberSettingsNavigation(backStack: NavBackStack<NavKey>): SettingsNavigation =
    remember(backStack) {
        SettingsNavigation(onAddAddon = backStack::openSetup, onSelectDestination = backStack::select)
    }
