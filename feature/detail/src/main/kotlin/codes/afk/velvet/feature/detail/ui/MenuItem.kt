package codes.afk.velvet.feature.detail.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.TitleAction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One thing "⋯" offers, with its glyph and words. */
internal class MenuItem(val action: TitleAction, val icon: VelvetGlyph, val label: String)

/** What "⋯" offers, as rows; My List is not among them, it has its own button. */
@Composable
internal fun rememberMenuItems(menu: ImmutableList<TitleAction>): ImmutableList<MenuItem> {
    val resources = LocalResources.current
    return remember(menu, resources) {
        menu
            .mapNotNull { action ->
                val (icon, label) =
                    when (action) {
                        is TitleAction.WatchTrailer -> VelvetGlyph.Trailer to R.string.detail_watch_trailer
                        is TitleAction.StartOver -> VelvetGlyph.History to R.string.detail_start_over
                        is TitleAction.MarkWatched ->
                            VelvetGlyph.Watched to
                                if (action.season != null) R.string.detail_mark_season_watched
                                else R.string.detail_mark_watched
                        is TitleAction.MarkUnwatched -> VelvetGlyph.EyeOff to R.string.detail_mark_unwatched
                        is TitleAction.RemoveFromContinue -> VelvetGlyph.Close to R.string.detail_remove_from_continue
                        TitleAction.ToggleMyList -> return@mapNotNull null
                    }
                MenuItem(action, icon, resources.getString(label))
            }
            .toImmutableList()
    }
}
