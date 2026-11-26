package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.serving
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.MetaStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.Cacheable
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

private const val TAG = "Meta"

/** The first add-on that had the title, and what it said. */
private class Answer(val addon: Addon, val meta: Cacheable<MetaDetail>)

internal class DefaultMetaRepository
@Inject
constructor(
    private val addons: AddonRepository,
    private val client: AddonClient,
    private val store: MetaStore,
    private val clock: Clock,
    private val logger: Logger,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : MetaRepository {
    override fun meta(type: ContentType, id: String): Flow<Outcome<MetaDetail>> = flow {
        val cached = (storage { store.get(type, id) } as? Outcome.Success)?.value
        val state = cached?.state(clock.instant(), CacheDefaults.Meta)
        // What is on screen before the refresh: an expired copy is not shown, so it can't stand for the answer.
        val shown = cached?.value?.takeIf { state != CacheState.Expired }
        if (shown != null) emit(Outcome.Success(shown))
        if (state == CacheState.Fresh) return@flow
        when (val fetched = fetchFirst(type, id)) {
            is Outcome.Success -> {
                remember(type, id, fetched.value)
                // Emitted unless it is what is already shown: the flow always says something, as `first()` expects.
                if (fetched.value.meta.value != shown) emit(Outcome.Success(fetched.value.meta.value))
            }
            is Outcome.Failure -> emitFallback(cached, state, fetched)
        }
    }
        .flowOn(defaultDispatcher)

    /**
     * What to show when the refresh failed: nothing new when a stale copy is already on screen; an expired copy only
     * within `staleError`; otherwise the failure.
     */
    private suspend fun FlowCollector<Outcome<MetaDetail>>.emitFallback(
        cached: Cached<MetaDetail>?,
        state: CacheState?,
        failure: Outcome.Failure,
    ) {
        when {
            cached == null -> emit(failure)
            state != CacheState.Expired -> Unit
            cached.usableOnError(clock.instant(), CacheDefaults.Meta) -> emit(Outcome.Success(cached.value))
            else -> emit(failure)
        }
    }

    /** Asks the add-ons that serve the title in the user's order; the first that has it wins. */
    private suspend fun fetchFirst(type: ContentType, id: String): Outcome<Answer> {
        var firstError: DomainError? = null
        for (addon in addons.addons.first().serving(ResourceKind.Meta, type, id)) {
            when (val outcome = client.meta(addon, type, id)) {
                is Outcome.Success -> return Outcome.Success(Answer(addon, outcome.value))
                // "Not found" says less than a timeout, so the first real error is the one worth reporting.
                is Outcome.Failure ->
                    if (firstError == null && outcome.error != DomainError.NotFound) firstError = outcome.error
            }
        }
        return Outcome.Failure(firstError ?: DomainError.NotFound)
    }

    private suspend fun remember(type: ContentType, id: String, answer: Answer) {
        val outcome = storage {
            store.put(answer.addon.key, type, id, Cached(answer.meta.value, clock.instant(), answer.meta.freshness))
        }
        if (outcome is Outcome.Failure) logger.warn(TAG, "Meta of $id not cached: ${outcome.error}")
    }
}
