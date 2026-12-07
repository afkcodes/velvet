package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel

/** A [HomeActions] that writes down what the screen asked for, in order. */
internal class RecordingActions : HomeActions {
    override fun onLongPress(subject: CardSubject) {
        calls += "longPress:${subject.title.id}"
        subjects += subject
    }

    /** The cards long-pressed, in order. */
    val subjects = mutableListOf<CardSubject>()

    override fun onMenuAction(action: CardAction) {
        calls += "menuAction:${action::class.simpleName}"
    }

    override fun onDismissMenu() {
        calls += "dismissMenu"
    }

    val calls = mutableListOf<String>()

    /** The ids of the titles whose tiles are on screen lacking their art (kept apart from [calls]). */
    val artOnScreen = mutableSetOf<String>()

    override fun onContinueFocused(card: ContinueCardModel) {
        calls += "continueFocused:${card.videoId}"
    }

    override fun onTitleFocused(row: RowUi, title: MetaPreview) {
        calls += "titleFocused:${row.key}/${title.id}"
    }

    override fun onHeroShown(key: String) {
        calls += "heroShown:$key"
    }

    override fun onLoadMore(rowKey: String) {
        calls += "loadMore:$rowKey"
    }

    override fun onArtShown(title: MetaPreview) {
        artOnScreen += title.id
    }

    override fun onArtHidden(title: MetaPreview) {
        artOnScreen -= title.id
    }

    override fun onRowShown(rowKey: String) {
        rowsOnScreen += rowKey
    }

    override fun onRowHidden(rowKey: String) {
        rowsOnScreen -= rowKey
    }

    /** The keys of the rows on screen (kept apart from [calls]). */
    val rowsOnScreen = mutableSetOf<String>()

    override fun onOpenTitle(type: ContentType, titleId: String, cover: String?) {
        calls += "open:${type.value}:$titleId"
    }

    override fun onPlayTitle(type: ContentType, titleId: String) {
        calls += "play:${type.value}:$titleId"
    }

    override fun onResume(type: ContentType, videoId: String) {
        calls += "resume:${type.value}:$videoId"
    }

    override val onSeeAll: ((RowUi) -> Unit) = { row -> calls += "seeAll:${row.key}" }

    override val onToggleWatchlist: ((ContentType, String) -> Unit) = { type, id ->
        calls += "watchlist:${type.value}:$id"
    }

    override fun onRetry() {
        calls += "retry"
    }

    override fun onAddAddon() {
        calls += "addAddon"
    }

    override fun onAddCinemeta() {
        calls += "addCinemeta"
    }

    override fun onOpenSettings() {
        calls += "settings"
    }
}
