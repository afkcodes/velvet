package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.NavKeysConfiguration
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.Streams
import codes.afk.velvet.feature.home.HomeNavigation
import codes.afk.velvet.feature.player.PlayerNavigation
import codes.afk.velvet.feature.streams.StreamsNavigation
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
    if (lastOrNull() != Setup) add(Setup)
}

/** Goes to [key] unless it is already the screen on top (a double tap must not stack it twice). */
internal fun NavBackStack<NavKey>.push(key: NavKey) {
    if (lastOrNull() != key) add(key)
}

/** A release was chosen in the stream list (it is in the holder, not in the key): the player opens over the list. */
internal fun NavBackStack<NavKey>.openPlayer(from: Streams) {
    push(Player(from.type, from.videoId, from.title))
}

/**
 * The viewer wants another release, or the one chosen is gone: the stream list of the same video replaces the player,
 * and so is where Back from the list leads on from.
 */
internal fun NavBackStack<NavKey>.chooseAnother(from: Player) {
    removeLastOrNull()
    push(Streams(from.type, from.videoId, from.title))
}

/** What the stream list does: open the player over itself, or leave. */
@Composable
internal fun rememberStreamsNavigation(backStack: NavBackStack<NavKey>, key: Streams): StreamsNavigation =
    remember(backStack, key) {
        StreamsNavigation(onPlay = { backStack.openPlayer(key) }, onBack = { backStack.removeLastOrNull() })
    }

/** What the player does: leave, or show the stream list instead. */
@Composable
internal fun rememberPlayerNavigation(backStack: NavBackStack<NavKey>, key: Player): PlayerNavigation =
    remember(backStack, key) {
        PlayerNavigation(onBack = { backStack.removeLastOrNull() }, onChooseAnother = { backStack.chooseAnother(key) })
    }

/**
 * What Home does with a title. Play buttons and continue-watching cards open the stream list, or the player itself when
 * the release is still in memory ([PlayLauncher]); a title's own page arrives with Detail (M5b), until then a poster's
 * click leads nowhere. Looking the title up takes a moment (it is cached), so it runs off the click.
 */
@Composable
internal fun rememberHomeNavigation(backStack: NavBackStack<NavKey>, launcher: PlayLauncher): HomeNavigation {
    val scope = rememberCoroutineScope()
    return remember(backStack, launcher, scope) {
        HomeNavigation(
            onOpenTitle = { _: ContentType, _: String -> },
            onPlayTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(backStack::push) }
            },
            onResume = { type: ContentType, videoId: String ->
                scope.launch { backStack.push(launcher.forResume(type, videoId)) }
            },
            onAddAddon = backStack::openSetup,
            onSelectDestination = backStack::select,
            onToggleWatchlist = { type: ContentType, titleId: String ->
                scope.launch { launcher.toggleWatchlist(type, titleId) }
            },
        )
    }
}
