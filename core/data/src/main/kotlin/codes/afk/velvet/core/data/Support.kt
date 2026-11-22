package codes.afk.velvet.core.data

import android.database.SQLException
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** How many add-ons are asked at once, as in `AddonClient`: enough to be quick, few enough not to flood the network. */
internal const val MAX_CONCURRENT_REQUESTS = 8

/**
 * Runs [block] over the device's own storage and reports a failure to read or write it as [DomainError.Storage]. Only
 * the failures storage can cause are caught: cancellation and programming errors propagate.
 */
internal inline fun <T> storage(block: () -> T): Outcome<T> =
    try {
        Outcome.Success(block())
    } catch (_: IOException) {
        Outcome.Failure(DomainError.Storage)
    } catch (_: SQLException) {
        Outcome.Failure(DomainError.Storage)
    }

/** Like [storage] for a [block] that itself ends in an [Outcome]. */
internal inline fun <T> storageOutcome(block: () -> Outcome<T>): Outcome<T> =
    when (val outcome = storage(block)) {
        is Outcome.Success -> outcome.value
        is Outcome.Failure -> outcome
    }

/** Maps every element in parallel, at most [MAX_CONCURRENT_REQUESTS] at a time; the results keep the input order. */
internal suspend fun <T, R> List<T>.mapParallel(transform: suspend (T) -> R): List<R> = coroutineScope {
    val slots = Semaphore(MAX_CONCURRENT_REQUESTS)
    map { element -> async { slots.withPermit { transform(element) } } }.awaitAll()
}
