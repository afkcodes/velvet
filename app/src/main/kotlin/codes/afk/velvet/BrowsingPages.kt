package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.AddonPage
import codes.afk.velvet.core.navigation.SeeAll
import codes.afk.velvet.feature.home.seeall.SeeAllNavigation
import codes.afk.velvet.feature.settings.AppearanceNavigation
import codes.afk.velvet.feature.settings.addon.AddonPageNavigation
import codes.afk.velvet.feature.settings.addons.AddonsNavigation
import codes.afk.velvet.feature.settings.backup.BackupNavigation
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleNavigation
import kotlinx.coroutines.launch

// The pages opened over a tab's root on the phone: a catalog in full (from Home), the Add-ons page and an add-on's own
// page, the Backup page, the subtitle style and Appearance (from Settings). The TV has the Backup page only.

/**
 * A catalog in full opens over the page that asked (Home's row, a title's "More Drama"), on [genre] if one is given.
 */
internal fun AppNavigator.openSeeAll(catalog: CatalogKey, genre: String? = null) {
    push(SeeAll(catalog.addon.value, catalog.type.value, catalog.catalogId, genre))
}

/**
 * What See all does with a title: a poster opens the title's page, a card's menu plays or resumes through
 * [PlayLauncher], and Back leaves.
 */
@Composable
internal fun rememberSeeAllNavigation(navigator: AppNavigator, launcher: PlayLauncher): SeeAllNavigation {
    val scope = rememberCoroutineScope()
    return remember(navigator, launcher, scope) {
        SeeAllNavigation(
            onOpenTitle = { type: ContentType, titleId: String, cover: String? ->
                navigator.openDetail(type, titleId, cover)
            },
            onPlayTitle = { type: ContentType, titleId: String ->
                scope.launch { launcher.forTitle(type, titleId)?.let(navigator::push) }
            },
            onResume = { type: ContentType, videoId: String ->
                scope.launch { navigator.push(launcher.forVideo(type, videoId, resume = true)) }
            },
            onBack = { navigator.back() },
        )
    }
}

/** What the Backup page does: leave, and once a backup is restored, go home with the add-ons it brought. */
@Composable
internal fun rememberBackupNavigation(navigator: AppNavigator): BackupNavigation =
    remember(navigator) { BackupNavigation(onBack = { navigator.back() }, onRestored = navigator::openHome) }

/**
 * What the Add-ons page does: leave, back to Settings at its Add-ons row; open an add-on's own page; and add one
 * through the same Setup screen as the first.
 */
@Composable
internal fun rememberAddonsNavigation(navigator: AppNavigator): AddonsNavigation =
    remember(navigator) {
        AddonsNavigation(
            onBack = { navigator.back() },
            onOpenAddon = { key: String -> navigator.push(AddonPage(key)) },
            onAddAddon = navigator::openSetup,
        )
    }

/** What an add-on's page does: leave, which it also does by itself once the add-on is removed. */
@Composable
internal fun rememberAddonPageNavigation(navigator: AppNavigator): AddonPageNavigation =
    remember(navigator) { AddonPageNavigation(onBack = { navigator.back() }) }

/** What the subtitle style page does: leave. */
@Composable
internal fun rememberSubtitleStyleNavigation(navigator: AppNavigator): SubtitleStyleNavigation =
    remember(navigator) { SubtitleStyleNavigation(onBack = { navigator.back() }) }

/** What the Appearance page does: leave. */
@Composable
internal fun rememberAppearanceNavigation(navigator: AppNavigator): AppearanceNavigation =
    remember(navigator) { AppearanceNavigation(onBack = { navigator.back() }) }
