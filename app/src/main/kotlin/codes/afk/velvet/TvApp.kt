package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import codes.afk.velvet.core.designsystem.focus.DepthFocusStyle
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.focus.LoupeFocusStyle
import codes.afk.velvet.core.designsystem.focus.ProjectorFocusStyle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.TvFocusStyle
import codes.afk.velvet.core.navigation.Backup
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.PersonPage
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.feature.detail.DetailTvRoute
import codes.afk.velvet.feature.detail.person.PersonTvRoute
import codes.afk.velvet.feature.home.HomeTvRoute
import codes.afk.velvet.feature.library.LibraryTvRoute
import codes.afk.velvet.feature.player.PlayerTvRoute
import codes.afk.velvet.feature.search.SearchTvRoute
import codes.afk.velvet.feature.settings.SettingsTvRoute
import codes.afk.velvet.feature.settings.backup.BackupTvRoute
import codes.afk.velvet.feature.setup.SetupTvRoute

/**
 * The TV app: its own navigation display over an app-owned back stack. Back is handled by Navigation 3 through
 * NavigationEvent; a screen with something to undo (Home's tab, the row focus) handles it first, and the app leaves
 * when one screen is left. Each screen draws its own top navigation over its artwork.
 */
@Composable
internal fun TvApp(start: NavKey, launcher: PlayLauncher, focusStyle: TvFocusStyle, hasAddons: Boolean) {
    val backStack = rememberAppBackStack(start)
    val navigator = remember(backStack) { TvNavigator(backStack) }
    // Add-ons from Settings take the viewer off the first run.
    LaunchedEffect(hasAddons) { navigator.followAddons(hasAddons) }
    // The TV has no See all or add-on pages yet: Home shows no "See all", Settings keeps its choices.
    val navigation = rememberHomeNavigation(navigator, launcher, seeAll = false)
    val searchNavigation = rememberSearchNavigation(navigator, launcher)
    val libraryNavigation = rememberLibraryNavigation(navigator, launcher)
    val settingsNavigation = rememberSettingsNavigation(navigator, phone = false)
    val backupNavigation = rememberBackupNavigation(navigator)
    VelvetTheme(FormFactor.Tv, focusStyle = focusStyle.toStyle()) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators =
                listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            entryProvider =
                entryProvider {
                    entry<Setup> { key -> SetupTvRoute(rememberSetupNavigation(navigator, key)) }
                    entry<Home> { HomeTvRoute(TvDestinations, navigation) }
                    entry<Search> { SearchTvRoute(TvDestinations, searchNavigation) }
                    entry<Library> { LibraryTvRoute(TvDestinations, libraryNavigation) }
                    entry<Settings> { SettingsTvRoute(TvDestinations, settingsNavigation) }
                    entry<Backup> { key -> BackupTvRoute(backupNavigation, restoreAtOnce = key.restore) }
                    entry<Detail> { key ->
                        DetailTvRoute(key.type, key.id, rememberDetailNavigation(navigator), sourcesFor = key.sources)
                    }
                    entry<PersonPage> { key ->
                        PersonTvRoute(key.id, key.name, key.photo, rememberPersonNavigation(navigator))
                    }
                    entry<Player> { key ->
                        PlayerTvRoute(
                            key.type,
                            key.videoId,
                            key.title,
                            key.resume,
                            rememberPlayerNavigation(navigator, key),
                        )
                    }
                },
        )
    }
}

/** The focus look the viewer chose in Settings, as the design system draws it. */
internal fun TvFocusStyle.toStyle(): FocusStyle =
    when (this) {
        TvFocusStyle.Projector -> ProjectorFocusStyle
        TvFocusStyle.Loupe -> LoupeFocusStyle
        TvFocusStyle.Depth -> DepthFocusStyle
    }
