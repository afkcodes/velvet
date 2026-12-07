package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.AddonsPage
import codes.afk.velvet.core.navigation.AppearancePage
import codes.afk.velvet.core.navigation.Backup
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.SubtitleStylePage
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.library.LibraryNavigation
import codes.afk.velvet.feature.search.SearchNavigation
import codes.afk.velvet.feature.settings.SettingsNavigation
import codes.afk.velvet.feature.setup.SetupNavigation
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

/** The tabs of the phone's navigation. Settings is not one: Home's top row opens it. */
internal val PhoneDestinations = persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library)

/**
 * Whether the phone shows its tab bar over [top]: on a tab, and only when there are at least two [destinations] to
 * choose between.
 */
internal fun showsTabBar(destinations: List<TopDestination>, top: NavKey?): Boolean =
    destinations.size >= 2 && destinations.any { it.key() == top }

/** The screen a top-level page leads to; null for the pages that are only tabs of Home on TV. */
internal fun TopDestination.key(): NavKey? =
    when (this) {
        TopDestination.Home -> Home
        TopDestination.Search -> Search
        TopDestination.Library -> Library
        TopDestination.Settings -> Settings
        TopDestination.Movies,
        TopDestination.Series -> null
    }

/** The tab this screen belongs to; null for the others (Setup, Settings, the stream list, the player). */
internal fun NavKey.topDestination(): TopDestination? = PhoneDestinations.firstOrNull { it.key() == this }

/**
 * A top-level page was chosen: a tab, or Settings from Home's top row. Choosing one replaces the stack, with Home under
 * every other page, so Back from Library, Search or Settings goes to Home and Back from Home leaves.
 */
internal fun NavBackStack<NavKey>.select(destination: TopDestination) {
    val target = destination.key() ?: return
    if (lastOrNull() == target) return
    clear()
    add(Home)
    if (target != Home) add(target)
}

/**
 * What Search does with a result: it opens the title's page. Play and Resume in a card's menu go straight to the player
 * with the best release ([PlayLauncher]); looking it up takes a moment, so it runs off the click. Where See all is
 * registered ([seeAll], the phone), a genre's tile of Browse opens its catalog on that genre.
 */
@Composable
internal fun rememberSearchNavigation(
    navigator: AppNavigator,
    launcher: PlayLauncher,
    seeAll: Boolean = false,
): SearchNavigation {
    val scope = rememberCoroutineScope()
    return remember(navigator, launcher, scope, seeAll) {
        SearchNavigation(
            onOpenTitle = { type: ContentType, titleId: String, cover: String? ->
                navigator.openDetail(type, titleId, cover)
            },
            onPlayTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(navigator::push) }
            },
            onResume = { type: ContentType, videoId: String ->
                scope.launch { navigator.push(launcher.forVideo(type, videoId, resume = true)) }
            },
            onSelectDestination = navigator::select,
            onBrowse =
                if (seeAll) { catalog: CatalogKey, genre: String -> navigator.openSeeAll(catalog, genre) } else null,
        )
    }
}

/**
 * What the Library does with a poster: open the title's page as Search does, or play the video the viewer was in (which
 * asks whether to resume, as a poster doesn't say it resumes); a continue-watching card or a menu's Resume resumes.
 */
@Composable
internal fun rememberLibraryNavigation(navigator: AppNavigator, launcher: PlayLauncher): LibraryNavigation {
    val scope = rememberCoroutineScope()
    return remember(navigator, launcher, scope) {
        LibraryNavigation(
            onOpenTitle = { type: ContentType, titleId: String, cover: String? ->
                navigator.openDetail(type, titleId, cover)
            },
            onPlayTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(navigator::push) }
            },
            onResume = { type: ContentType, videoId: String ->
                scope.launch { navigator.push(launcher.forVideo(type, videoId, resume = true)) }
            },
            onPlayVideo = { type: ContentType, videoId: String ->
                scope.launch { navigator.push(launcher.forVideo(type, videoId, resume = false)) }
            },
            onSelectDestination = navigator::select,
        )
    }
}

/**
 * What Settings does: adding an add-on goes through the same Setup screen as the first one, and About opens the Backup
 * page (on a TV with no document picker it keeps backups in Velvet's folder). On the phone ([phone]) it also has Back
 * and opens the Add-ons page, the subtitle style and Appearance; the TV keeps its choices for those (the add-ons and
 * Appearance are panes of its Settings).
 */
@Composable
internal fun rememberSettingsNavigation(navigator: AppNavigator, phone: Boolean): SettingsNavigation =
    remember(navigator, phone) {
        SettingsNavigation(
            onAddAddon = navigator::openSetup,
            onSelectDestination = navigator::select,
            onBack = { navigator.back() },
            onOpenAddons =
                if (phone) {
                    { navigator.push(AddonsPage) }
                } else null,
            onOpenBackup = { navigator.push(Backup()) },
            onOpenSubtitleStyle =
                if (phone) {
                    { navigator.push(SubtitleStylePage) }
                } else null,
            onOpenAppearance =
                if (phone) {
                    { navigator.push(AppearancePage) }
                } else null,
        )
    }

/**
 * What Setup does. On the first run ([Setup.another] false) it reaches Settings, so a new device can set things up
 * before it has an add-on, and goes straight to restoring a backup (the Backup page opens on the file picker, or, on a
 * TV with no picker, on the list of Velvet's folder). Opened to add one more add-on it has neither: Back returns.
 */
@Composable
internal fun rememberSetupNavigation(navigator: AppNavigator, key: Setup): SetupNavigation =
    remember(navigator, key) {
        val first = !key.another
        SetupNavigation(
            onContinue = navigator::openHome,
            onOpenSettings = if (first) ({ navigator.push(Settings) }) else null,
            onRestore = if (first) ({ navigator.push(Backup(restore = true)) }) else null,
        )
    }
