package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AddonKey
import kotlin.time.Duration

/**
 * Told after every request that [AddonClient] sent to one add-on and that ran to its end (a request cancelled because
 * the screen went away is not reported). It sees the add-on by its key only, never its link, so what it keeps is safe
 * to store.
 */
public fun interface AddonCallObserver {
    /** [answered] says whether the add-on gave an answer (see [answeredBy]); [elapsed] is how long the request took. */
    public fun onCall(addon: AddonKey, answered: Boolean, elapsed: Duration)

    public companion object {
        /** Observes nothing. */
        public val None: AddonCallObserver = AddonCallObserver { _, _, _ -> }
    }
}

/**
 * Whether the add-on answered: it gave a result, or said it has nothing for the request (an add-on that answers "not
 * found" is reachable). A timeout, a broken connection, an error status or an answer that can't be read is no answer.
 */
internal fun Outcome<*>.answeredBy(): Boolean =
    when (this) {
        is Outcome.Success -> true
        is Outcome.Failure -> error == DomainError.NotFound
    }
