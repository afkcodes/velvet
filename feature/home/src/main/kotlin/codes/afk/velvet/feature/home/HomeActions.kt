package codes.afk.velvet.feature.home

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel

/**
 * Everything the user can do on Home, as the screens call it. The route implements it by handing each call to the
 * ViewModel or to the app (navigation); a test implements it by recording. One object instead of a dozen lambdas keeps
 * the screens' signatures short and the screens skippable.
 */
@Stable
internal interface HomeActions : CardMenuControls, PhoneScreenControls {
    /** A continue-watching card has focus (TV): the hero is about it. */
    fun onContinueFocused(card: ContinueCardModel)

    /** A poster of [row] has focus (TV): the hero is about it. */
    fun onTitleFocused(row: RowUi, title: MetaPreview)

    /** The phone's hero pager has settled on the page of hero [key] (`type:id`, as `HeroUi.key`): show its badges. */
    fun onHeroShown(key: String)

    /** The last title of row [rowKey] is on screen: fetch the next page. */
    fun onLoadMore(rowKey: String)

    /** Open the page of a title; [cover] is the picture of what was tapped, which the page shows until its own art. */
    fun onOpenTitle(type: ContentType, titleId: String, cover: String? = null)

    /** Play a title from a catalog: the host works out which video (a movie, or a series' next episode). */
    fun onPlayTitle(type: ContentType, titleId: String)

    /** Resume [videoId], the movie or episode the user was in. */
    fun onResume(type: ContentType, videoId: String)

    /**
     * Open the full list of [RowUi]'s catalog, or null while the app has no such screen: Home then shows no "See all".
     */
    val onSeeAll: ((RowUi) -> Unit)?

    /** Add the hero's title to the watchlist or take it off, or null while there is no watchlist (no + then). */
    val onToggleWatchlist: ((ContentType, String) -> Unit)?

    /** Ask the add-ons again (the Retry of the offline states). */
    fun onRetry()

    /** Open the screen where add-ons are added. */
    fun onAddAddon()

    /** Install Cinemeta, the usual catalog add-on (the offer of the Home that has no catalogs). */
    fun onAddCinemeta()

    /** Open Settings: on the phone it is the top row's button, no longer a tab. */
    fun onOpenSettings()
}
