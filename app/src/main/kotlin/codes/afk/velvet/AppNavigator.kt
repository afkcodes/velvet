package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.NavKeysConfiguration
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.stage.TabStacks
import codes.afk.velvet.core.ui.TopDestination

/**
 * How the screens move between pages. The TV keeps one back stack ([TvNavigator]); the phone keeps one per tab, as Uta
 * does ([PhoneNavigator]), so a tab left and come back to is as it was. The screens' navigation callbacks are written
 * once, over this.
 */
internal interface AppNavigator {
    /** The page on screen. */
    val top: NavKey?

    /** [key] opens over the page on screen, unless it is already the page on screen. */
    fun push(key: NavKey)

    /** The page on screen is replaced by [key]. */
    fun replaceTop(key: NavKey)

    /** Back, as the page's own back button does. */
    fun back()

    /** A top-level page was chosen: a tab, or Settings from Home's top row. */
    fun select(destination: TopDestination)

    /** Whether the app is still on its first run: Setup is the root of the stack, and no tabs or Home are under it. */
    val isFirstRun: Boolean

    /** Another add-on is to be added: Setup opens over the page, and Back returns from it. */
    fun openSetup()

    /** Setup is done (or abandoned): Home, at its root. */
    fun openHome()
}

/** The TV's navigation: one back stack, with Home under every top-level page. */
internal class TvNavigator(private val backStack: NavBackStack<NavKey>) : AppNavigator {
    override val top: NavKey?
        get() = backStack.lastOrNull()

    override fun push(key: NavKey) = backStack.push(key)

    override fun replaceTop(key: NavKey) {
        backStack.removeLastOrNull()
        backStack.push(key)
    }

    override fun back() {
        backStack.removeLastOrNull()
    }

    override val isFirstRun: Boolean
        get() = backStack.firstOrNull() is Setup

    override fun select(destination: TopDestination) = backStack.select(destination)

    override fun openSetup() = backStack.openSetup()

    override fun openHome() = backStack.openHome()
}

/**
 * The phone's navigation (ADR 0016): a stack for each tab, Home, Search and Library, and on the first run a stack of
 * Setup alone, with no tabs, until an add-on is added. A page opens on the tab it was asked from (Settings, from Home's
 * top row, opens on Home); choosing the tab you are on takes it back to its root.
 */
@Stable
internal class PhoneNavigator(
    private val tabs: TabStacks,
    private val firstRun: TabStacks,
    private val tabbed: MutableState<Boolean>,
) : AppNavigator {
    /** The stacks on screen. */
    val stacks: TabStacks
        get() = if (tabbed.value) tabs else firstRun

    override val top: NavKey
        get() = stacks.top

    override val isFirstRun: Boolean
        get() = !tabbed.value

    override fun push(key: NavKey) = stacks.push(key)

    override fun replaceTop(key: NavKey) = stacks.replaceTop(key)

    override fun back() {
        stacks.goBack()
    }

    override fun select(destination: TopDestination) {
        val key = destination.key() ?: return
        if (key == Settings) push(Settings) else stacks.selectTab(key)
    }

    override fun openSetup() = push(Setup(another = true))

    override fun openHome() {
        if (!tabbed.value) {
            tabbed.value = true
            return
        }
        // Home selected, then chosen again: back to its root.
        if (tabs.current != Home) tabs.selectTab(Home)
        tabs.selectTab(Home)
    }
}

/** The tabs of the phone, in order: Home is first, which makes it where back ends up. */
internal val PhoneTabRoots: List<NavKey> = listOf(Home, Search, Library)

/** The phone's stacks, saved with the activity, starting at [start]: Setup on the first run, Home otherwise. */
@Composable
internal fun rememberPhoneNavigator(start: NavKey): PhoneNavigator {
    val home = rememberNavBackStack(NavKeysConfiguration, Home)
    val search = rememberNavBackStack(NavKeysConfiguration, Search)
    val library = rememberNavBackStack(NavKeysConfiguration, Library)
    val setup = rememberNavBackStack(NavKeysConfiguration, Setup())
    val selected = rememberSaveable { mutableIntStateOf(0) }
    val tabbed = rememberSaveable { mutableStateOf(start !is Setup) }
    return remember(home, search, library, setup, selected, tabbed) {
        PhoneNavigator(
            tabs = TabStacks(PhoneTabRoots, mapOf(Home to home, Search to search, Library to library), selected),
            firstRun = TabStacks(listOf(Setup()), mapOf(Setup() to setup), mutableIntStateOf(0)),
            tabbed = tabbed,
        )
    }
}

/**
 * The app follows whether it has an add-on (called as that changes). On the first run the viewer can leave Setup for
 * Settings or its Backup page; the moment the first add-on is there, however it came (added in Settings, restored from
 * a backup), the page over Setup gives way to Home, so nobody is left on Setup with add-ons installed. When it comes
 * while Setup itself is on screen the page stays: it lists what was added and Continue is the viewer's to press
 * (Settings from there is a choice, not bounced). Removing the last add-on later does not pull the viewer off the page
 * they are on (Home offers to add one); the next start opens on Setup, which reaches Settings and a restore.
 */
internal fun AppNavigator.followAddons(hasAddons: Boolean) {
    if (hasAddons && isFirstRun && top !is Setup) openHome()
}
