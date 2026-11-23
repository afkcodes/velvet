package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchedTitle

/**
 * What every screen with cards offers its cards: the long press (a long OK on TV) that opens a menu, choosing in it,
 * and closing it. A screen's actions interface extends this, and its route supplies it with [cardMenuControls].
 */
public interface CardMenuControls {
    /** A card was long-pressed: its menu opens. */
    public fun onLongPress(subject: CardSubject)

    /** [action] was chosen in the open menu: it closes, and the action is done or navigated to. */
    public fun onMenuAction(action: CardAction)

    /** The menu was dismissed (a tap outside, or Back). */
    public fun onDismissMenu()
}

/** [CardMenuControls] that do nothing: for previews and tests of screens whose menu is not the point. */
public object NoCardMenu : CardMenuControls {
    override fun onLongPress(subject: CardSubject): Unit = Unit

    override fun onMenuAction(action: CardAction): Unit = Unit

    override fun onDismissMenu(): Unit = Unit
}

/**
 * The controls of a screen: [host] holds the menu; a [CardAction.Go] chosen in it is handed to the screen's own
 * navigation ([onOpenTitle], [onPlayTitle], [onResume]), an edit is done by the host.
 */
public fun cardMenuControls(
    host: CardMenuHost,
    onOpenTitle: (ContentType, String) -> Unit,
    onPlayTitle: (ContentType, String) -> Unit,
    onResume: (ContentType, String) -> Unit,
): CardMenuControls =
    object : CardMenuControls {
        override fun onLongPress(subject: CardSubject) = host.open(subject)

        override fun onMenuAction(action: CardAction) {
            host.choose(action)
            if (action is CardAction.Go) action.dispatch(onOpenTitle, onPlayTitle, onResume)
        }

        override fun onDismissMenu() = host.dismiss()
    }

/** The card subject of a title as a catalog lists it. */
public fun MetaPreview.toSubject(inContinue: Boolean = false): CardSubject =
    CardSubject(WatchedTitle(id, type, name, poster), inContinue)
