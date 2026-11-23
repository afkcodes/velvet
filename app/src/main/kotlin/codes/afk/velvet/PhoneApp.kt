package codes.afk.velvet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.ChromeFade
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.motion.rememberReducedMotion
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.Streams
import codes.afk.velvet.core.navigation.stage.PageStage
import codes.afk.velvet.core.navigation.stage.StageMetadata
import codes.afk.velvet.core.navigation.stage.StageState
import codes.afk.velvet.core.navigation.stage.rememberStageEntries
import codes.afk.velvet.core.navigation.stage.rememberStageState
import codes.afk.velvet.core.navigation.stage.stageChrome
import codes.afk.velvet.core.navigation.stage.stageChromeTouch
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.feature.detail.DetailPhoneRoute
import codes.afk.velvet.feature.home.HomePhoneRoute
import codes.afk.velvet.feature.library.LibraryPhoneRoute
import codes.afk.velvet.feature.player.PlayerPhoneRoute
import codes.afk.velvet.feature.search.SearchPhoneRoute
import codes.afk.velvet.feature.settings.SettingsPhoneRoute
import codes.afk.velvet.feature.setup.SetupPhoneRoute
import codes.afk.velvet.feature.streams.StreamsPhoneRoute

/**
 * The phone app: Uta's page stage (ADR 0016) over a back stack per tab, and over it, on the tabs' roots, the floating
 * tab bar: a capsule of frost over a soft strip that blurs and darkens what scrolls under it. Pages push in from the
 * right, pop back, cross-fade between tabs and follow the finger on the back gesture; a page opened over a tab's root
 * takes the tab bar under with the root. Pages are portrait and the player landscape ([PhoneOrientation]). Edge to
 * edge: the pages draw under the status bar and the tab bar themselves and end with room to scroll clear of it.
 */
@Composable
internal fun PhoneApp(start: NavKey, launcher: PlayLauncher) {
    val navigator = rememberPhoneNavigator(start)
    val entries = rememberStageEntries(navigator.stacks, rememberPhoneEntries(navigator, launcher))
    // The pages, which the tab bar and the strip under it frost.
    val pages = rememberBackdrop()
    val stage = rememberStageState()
    VelvetTheme(FormFactor.Phone) {
        Box(Modifier.fillMaxSize().background(VelvetColors.page)) {
            PageStage(
                stage,
                entries,
                onBack = navigator::back,
                reduced = rememberReducedMotion(),
                modifier = Modifier.fillMaxSize().backdropSource(pages),
            )
            val current = navigator.stacks.current
            if (showsTabBar(PhoneDestinations, current)) PhoneChrome(navigator, stage, pages)
            PhoneOrientation(navigator.stacks.top)
        }
    }
}

/** The tab bar and the strip under it, standing on the tab root they belong to. */
@Composable
private fun PhoneChrome(navigator: PhoneNavigator, stage: StageState, pages: Backdrop) {
    val current = navigator.stacks.current.topDestination() ?: return
    Box(Modifier.fillMaxSize().stageChrome(stage)) {
        ChromeFade(pages, Modifier.align(Alignment.BottomCenter))
        PhoneTabBar(
            PhoneDestinations,
            current = current,
            onSelect = navigator::select,
            backdrop = pages,
            modifier = Modifier.align(Alignment.BottomCenter).stageChromeTouch(stage),
        )
    }
}

/** Every page the phone has, and what each does. */
@Composable
private fun rememberPhoneEntries(navigator: PhoneNavigator, launcher: PlayLauncher): (NavKey) -> NavEntry<NavKey> {
    val navigation = rememberHomeNavigation(navigator, launcher)
    val searchNavigation = rememberSearchNavigation(navigator, launcher)
    val libraryNavigation = rememberLibraryNavigation(navigator, launcher)
    val settingsNavigation = rememberSettingsNavigation(navigator)
    return entryProvider {
        entry<Setup> { SetupPhoneRoute(onContinue = navigator::openHome) }
        entry<Home> { HomePhoneRoute(navigation) }
        entry<Search> { SearchPhoneRoute(searchNavigation) }
        entry<Library> { LibraryPhoneRoute(libraryNavigation) }
        entry<Settings> { SettingsPhoneRoute(settingsNavigation) }
        entry<Detail> { key -> DetailPhoneRoute(key.type, key.id, rememberDetailNavigation(navigator)) }
        entry<Streams> { key ->
            StreamsPhoneRoute(key.type, key.videoId, key.title, rememberStreamsNavigation(navigator, key))
        }
        // The player turns the screen as it opens: it cross-fades in and out rather than sliding (ADR 0016).
        entry<Player>(metadata = StageMetadata.crossFade()) { key ->
            PlayerPhoneRoute(key.type, key.videoId, key.title, rememberPlayerNavigation(navigator, key))
        }
    }
}
