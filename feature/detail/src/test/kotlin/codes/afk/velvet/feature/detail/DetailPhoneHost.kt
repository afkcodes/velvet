package codes.afk.velvet.feature.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.detail.ui.phone.DetailPhoneScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers

/** The POCO's own insets: a 77 px status bar, and 66 px of gesture navigation with nothing to tap in it. */
internal val PocoInsets: WindowInsetsCompat =
    WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 77, 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 66))
        .build()

/**
 * A title's page in the phone app's frame, as `PhoneApp` hosts it: under the tab bar (Home active, the page keeps it)
 * and the one sheet, with the POCO's insets. The hero's look is baked where the test runs, so the screen it captures
 * once idle has it.
 */
@Composable
internal fun DetailPhoneHost(
    state: DetailUiState,
    actions: DetailActions,
    cover: String? = null,
    openSources: Boolean = false,
    seeAll: Boolean = false,
    paper: Paper = Paper.Ink,
    accent: Accent = Accent.Scarlet,
    onSheet: (SheetState) -> Unit = {},
) {
    val sheet = rememberSheetState()
    onSheet(sheet)
    DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(PocoInsets)) {
        VelvetTheme(FormFactor.Phone, paper, accent) {
            val pages = rememberBackdrop()
            CompositionLocalProvider(LocalSheet provides sheet) {
                Box(Modifier.fillMaxSize()) {
                    DetailPhoneScreen(
                        state,
                        actions,
                        Modifier.backdropSource(pages),
                        cover = cover,
                        openSources = openSources,
                        seeAll = seeAll,
                        heroBaking = { Dispatchers.Unconfined },
                    )
                    PhoneTabBar(
                        persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library),
                        TopDestination.Home,
                        {},
                        pages,
                        Modifier.align(Alignment.BottomCenter),
                    )
                    SheetHost(sheet, pages)
                }
            }
        }
    }
}
