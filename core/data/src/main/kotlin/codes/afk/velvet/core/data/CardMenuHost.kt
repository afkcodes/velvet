package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.CardSubject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The long-press menu of one screen, for its ViewModel to hold: opened for a card, closed when the viewer chooses an
 * action or dismisses it. [menu] is part of the screen's state. A [CardAction.Go] only closes the menu (the screen's
 * route navigates); an [CardAction.Edit] is done in [scope], and the lists the screen shows follow the change by
 * themselves.
 */
public class CardMenuHost(private val actions: CardActions, private val scope: CoroutineScope) {
    private val current = MutableStateFlow<CardMenu?>(null)
    private var opening: Job? = null

    /** The open menu, or null. */
    public val menu: StateFlow<CardMenu?> = current

    /** Opens the menu of [subject] once it is worked out; a menu already opening is replaced. */
    public fun open(subject: CardSubject) {
        opening?.cancel()
        opening = scope.launch { current.value = actions.menuFor(subject) }
    }

    /** Closes the menu without doing anything. */
    public fun dismiss() {
        opening?.cancel()
        current.value = null
    }

    /** The viewer chose [action]: the menu closes and an [CardAction.Edit] is carried out. */
    public fun choose(action: CardAction) {
        dismiss()
        if (action is CardAction.Edit) scope.launch { actions.perform(action) }
    }
}
