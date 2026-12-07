package codes.afk.velvet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.motion.rememberReducedMotion
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.navigation.AddonPage
import codes.afk.velvet.core.navigation.AddonsPage
import codes.afk.velvet.core.navigation.AppearancePage
import codes.afk.velvet.core.navigation.Backup
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.PersonPage
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.SeeAll
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.SubtitleStylePage
import codes.afk.velvet.core.navigation.stage.PageStage
import codes.afk.velvet.core.navigation.stage.StageMetadata
import codes.afk.velvet.core.navigation.stage.StageState
import codes.afk.velvet.core.navigation.stage.rememberStageEntries
import codes.afk.velvet.core.navigation.stage.rememberStageState
import codes.afk.velvet.core.navigation.stage.stageChrome
import codes.afk.velvet.core.navigation.stage.stageChromeTouch
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.feature.detail.DetailPhoneRoute
import codes.afk.velvet.feature.detail.person.PersonPhoneRoute
import codes.afk.velvet.feature.home.HomePhoneRoute
import codes.afk.velvet.feature.home.seeall.SeeAllPhoneRoute
import codes.afk.velvet.feature.library.LibraryPhoneRoute
import codes.afk.velvet.feature.player.PlayerPhoneRoute
import codes.afk.velvet.feature.search.SearchPhoneRoute
import codes.afk.velvet.feature.settings.AppearancePhoneRoute
import codes.afk.velvet.feature.settings.SettingsPhoneRoute
import codes.afk.velvet.feature.settings.addon.AddonPagePhoneRoute
import codes.afk.velvet.feature.settings.addons.AddonsPhoneRoute
import codes.afk.velvet.feature.settings.backup.BackupPhoneRoute
import codes.afk.velvet.feature.settings.subtitles.SubtitleStylePhoneRoute
import codes.afk.velvet.feature.setup.SetupPhoneRoute

/**
 * The phone app: Uta's page stage (ADR 0016) over a back stack per tab, on the paper's ground, and over it, on the
 * tabs' roots, Hanji's tab bar: the paper with a hairline on top across the foot of the screen (ADR 0020). Pages push
 * in from the right, pop back, cross-fade between tabs and follow the finger on the back gesture; a page opened over a
 * tab's root takes the tab bar under with the root. Pages are portrait and the player landscape ([PhoneOrientation]).
 * Edge to edge: the pages draw under the status bar and the tab bar themselves and end with room to scroll clear of it.
 * Over everything is the one sheet ([SheetHost]), which a page raises through `LocalSheet`.
 */
@Composable
internal fun PhoneApp(start: NavKey, launcher: PlayLauncher, hasAddons: Boolean) {
    val navigator = rememberPhoneNavigator(start)
    // Add-ons from Settings or a restore take the viewer off the first run.
    LaunchedEffect(hasAddons) { navigator.followAddons(hasAddons) }
    val entries = rememberStageEntries(navigator.stacks, rememberPhoneEntries(navigator, launcher))
    // The pages, which the sheet frosts.
    val pages = rememberBackdrop()
    val stage = rememberStageState()
    // The one sheet, over the pages and the tab bar, that any page raises (Sources, "⋯").
    val sheet = rememberSheetState()
    // A sheet belongs to the page it was raised on: leaving it lowers the sheet.
    LaunchedEffect(navigator.stacks.top) { sheet.dismiss() }
    VelvetTheme(FormFactor.Phone) {
        CompositionLocalProvider(LocalSheet provides sheet) {
            Box(Modifier.fillMaxSize().background(VelvetTheme.colors.bg)) {
                PageStage(
                    stage,
                    entries,
                    onBack = navigator::back,
                    reduced = rememberReducedMotion(),
                    modifier = Modifier.fillMaxSize().backdropSource(pages),
                )
                val current = navigator.stacks.current
                if (showsTabBar(PhoneDestinations, current)) PhoneChrome(navigator, stage)
                SheetHost(sheet, pages)
                PhoneOrientation(navigator.stacks.top)
            }
        }
    }
}

/** The tab bar, standing on the tab root it belongs to. */
@Composable
private fun PhoneChrome(navigator: PhoneNavigator, stage: StageState) {
    val current = navigator.stacks.current.topDestination() ?: return
    Box(Modifier.fillMaxSize().stageChrome(stage)) {
        PhoneTabBar(
            PhoneDestinations,
            current = current,
            onSelect = navigator::select,
            modifier = Modifier.align(Alignment.BottomCenter).stageChromeTouch(stage),
        )
    }
}

/** Every page the phone has, and what each does. */
@Composable
private fun rememberPhoneEntries(navigator: PhoneNavigator, launcher: PlayLauncher): (NavKey) -> NavEntry<NavKey> {
    val navigation = rememberHomeNavigation(navigator, launcher, seeAll = true)
    val searchNavigation = rememberSearchNavigation(navigator, launcher, seeAll = true)
    val libraryNavigation = rememberLibraryNavigation(navigator, launcher)
    val settingsNavigation = rememberSettingsNavigation(navigator, phone = true)
    val seeAllNavigation = rememberSeeAllNavigation(navigator, launcher)
    val addonsNavigation = rememberAddonsNavigation(navigator)
    val addonNavigation = rememberAddonPageNavigation(navigator)
    val backupNavigation = rememberBackupNavigation(navigator)
    val subtitleStyleNavigation = rememberSubtitleStyleNavigation(navigator)
    val appearanceNavigation = rememberAppearanceNavigation(navigator)
    return entryProvider {
        entry<Setup> { key -> SetupPhoneRoute(rememberSetupNavigation(navigator, key)) }
        entry<Home> { HomePhoneRoute(navigation) }
        entry<Search> { SearchPhoneRoute(searchNavigation) }
        entry<Library> { LibraryPhoneRoute(libraryNavigation) }
        entry<Settings> { SettingsPhoneRoute(settingsNavigation) }
        // See all belongs to the tab it was opened on, as a title's page does: the tab bar stays over it.
        entry<SeeAll>(metadata = StageMetadata.keepsTabBar()) { key ->
            SeeAllPhoneRoute(key.addon, key.type, key.catalogId, seeAllNavigation, genre = key.genre)
        }
        entry<AddonsPage> { AddonsPhoneRoute(addonsNavigation) }
        entry<AddonPage> { key -> AddonPagePhoneRoute(key.addon, addonNavigation) }
        entry<Backup> { key -> BackupPhoneRoute(backupNavigation, restoreAtOnce = key.restore) }
        entry<SubtitleStylePage> { SubtitleStylePhoneRoute(subtitleStyleNavigation) }
        entry<AppearancePage> { AppearancePhoneRoute(appearanceNavigation) }
        // A title's page belongs to the tab it was opened on: the tab bar stays over it, and holds still as it comes
        // in.
        entry<Detail>(metadata = StageMetadata.keepsTabBar()) { key ->
            DetailPhoneRoute(
                key.type,
                key.id,
                rememberDetailNavigation(navigator, seeAll = true),
                cover = key.cover,
                sourcesFor = key.sources,
            )
        }
        // A person's page belongs to the tab it was opened on, as the title's page that led to it.
        entry<PersonPage>(metadata = StageMetadata.keepsTabBar()) { key ->
            PersonPhoneRoute(key.id, key.name, key.photo, rememberPersonNavigation(navigator))
        }
        // The player turns the screen as it opens: it cross-fades in and out rather than sliding (ADR 0016).
        entry<Player>(metadata = StageMetadata.crossFade()) { key ->
            PlayerPhoneRoute(key.type, key.videoId, key.title, key.resume, rememberPlayerNavigation(navigator, key))
        }
    }
}
