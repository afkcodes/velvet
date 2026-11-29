package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.NavKeysConfiguration
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.feature.home.HomeNavigation
import codes.afk.velvet.feature.player.PlayerNavigation
import kotlinx.coroutines.launch

/** The app's back stack, saved and restored with the activity. Back leaves the app when one key is left. */
@Composable
internal fun rememberAppBackStack(start: NavKey): NavBackStack<NavKey> =
    rememberNavBackStack(NavKeysConfiguration, start)

/** Setup is done (or abandoned): Home is the one screen left, whatever was under it. */
internal fun NavBackStack<NavKey>.openHome() {
    clear()
    add(Home)
}

/** Adding another add-on from Home: Setup goes on top, and Back returns to Home. */
internal fun NavBackStack<NavKey>.openSetup() {
    if (lastOrNull() !is Setup) add(Setup(another = true))
}

/** Goes to [key] unless it is already the screen on top (a double tap must not stack it twice). */
internal fun NavBackStack<NavKey>.push(key: NavKey) {
    if (lastOrNull() != key) add(key)
}

/**
 * The viewer wants another release, or the one chosen is gone (the process restarted): the player goes, and the title's
 * page shows the sources of the video it was playing. The page under the player when it is that title's (it was opened
 * from there), else a page of its own in the player's place.
 */
internal fun AppNavigator.chooseAnother(from: Player) {
    val titleId = titleIdOf(from.videoId)
    back()
    val under = top as? Detail
    if (under != null && under.type == from.type && under.id == titleId) {
        replaceTop(under.copy(sources = from.videoId))
    } else {
        push(Detail(from.type, titleId, sources = from.videoId))
    }
}

/** What the player does: leave, or show the title's sources instead. */
@Composable
internal fun rememberPlayerNavigation(navigator: AppNavigator, key: Player): PlayerNavigation =
    remember(navigator, key) {
        PlayerNavigation(onBack = { navigator.back() }, onChooseAnother = { navigator.chooseAnother(key) })
    }

/**
 * What Home does with a title. A poster or card opens the title's page; Play buttons and continue-watching cards go
 * straight to the player with the best release ([PlayLauncher]). Looking the title and its releases up takes a moment,
 * so it runs off the click. [seeAll] is whether the app has the See all page (the phone); without it Home shows no "See
 * all".
 */
@Composable
internal fun rememberHomeNavigation(navigator: AppNavigator, launcher: PlayLauncher, seeAll: Boolean): HomeNavigation {
    val scope = rememberCoroutineScope()
    return remember(navigator, launcher, scope, seeAll) {
        HomeNavigation(
            onOpenTitle = { type: ContentType, titleId: String, cover: String? ->
                navigator.openDetail(type, titleId, cover)
            },
            onPlayTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(navigator::push) }
            },
            onResume = { type: ContentType, videoId: String ->
                scope.launch { navigator.push(launcher.forVideo(type, videoId, resume = true)) }
            },
            onAddAddon = navigator::openSetup,
            onSelectDestination = navigator::select,
            onSeeAll = if (seeAll) { catalog: CatalogKey -> navigator.openSeeAll(catalog) } else null,
            onToggleWatchlist = { type: ContentType, titleId: String ->
                scope.launch { launcher.toggleWatchlist(type, titleId) }
            },
        )
    }
}
