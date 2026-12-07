package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHead
import codes.afk.velvet.core.designsystem.component.sheetHeadArtSize
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.TitleUi
import codes.afk.velvet.feature.detail.ui.rememberMenuItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The phone title mock's `.pt-bar`: 44 dp circles 4 under the status bar, 16 in from the sides, each carrying its own
// dark over the picture. They answer in 48 dp, so the padding is the mock's less the 2 dp that adds each side.
private val TopCircle = 44.dp
private val TopGlyph = 22.dp
private val BarBleed = (MinimumTouchTarget - TopCircle) / 2
private val BarTop = 4.dp - BarBleed
private val BarSide = 16.dp - BarBleed

/**
 * The top row: Back, and "⋯" when there is something it offers. They float over the page as it scrolls, each carrying
 * its own dark over the picture ([kind] [ButtonKind.Over]; a page with no picture under them passes Secondary).
 */
@Composable
internal fun TitleTopBar(
    onBack: () -> Unit,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Over,
) {
    Box(modifier.fillMaxWidth().statusBarsPadding().padding(start = BarSide, end = BarSide, top = BarTop)) {
        CircleButton(
            VelvetGlyph.ChevronLeft,
            stringResource(R.string.detail_back),
            onBack,
            Modifier.align(Alignment.CenterStart).testTag("btn:back"),
            kind = kind,
            diameter = TopCircle,
            glyph = TopGlyph,
        )
        onMore?.let {
            CircleButton(
                VelvetGlyph.More,
                stringResource(R.string.detail_more_actions),
                it,
                Modifier.align(Alignment.CenterEnd).testTag("btn:more"),
                kind = kind,
                diameter = TopCircle,
                glyph = TopGlyph,
            )
        }
    }
}

/**
 * What "⋯" raises: the shared sheet with the title at its head and [menu]'s actions, each handed to [actions]. Null
 * when the menu is empty or there is no sheet, so the page offers no "⋯".
 */
@Composable
internal fun rememberShowMenu(title: TitleUi, menu: ImmutableList<TitleAction>, actions: DetailActions): (() -> Unit)? {
    val sheet = LocalSheet.current
    val items = rememberMenuItems(menu)
    val size = sheetHeadArtSize(wide = false)
    val poster = rememberArtwork(title.poster, size.width, size.height)
    val rows =
        rememberUpdatedState(
            items.map { SheetAction(it.icon, it.label, onClick = { actions.onAction(it.action) }) }.toImmutableList()
        )
    val line = title.facts.joinToString(" · ").ifEmpty { null }
    val show =
        remember(sheet, title.name, line, poster) {
            {
                sheet?.show(
                    SheetContent(head = { SheetHead(title.name, line = line, art = poster) }, actions = rows.value)
                )
                Unit
            }
        }
    return show.takeIf { sheet != null && items.isNotEmpty() }
}
