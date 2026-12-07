package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.MetaJson
import codes.afk.velvet.core.addons.serving
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.database.MetaStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.Cacheable
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaSummary
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val TAG = "Meta"

/** The first add-on that had the title: what it wrote (as it is cached), and what was read of it. */
private class Answer<T>(val addon: Addon, val meta: Cacheable<MetaJson>, val value: T)

/**
 * The details of titles: kept as their add-on wrote them ([MetaJson]) in the cache, read whole for a title's page and
 * without the episodes for cards and heroes, whose summaries are also kept in memory ([SummaryMemory]) for the whole
 * app, so a screen that comes back or a focus that returns asks nobody again.
 */
@Singleton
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
    private val summaries = SummaryMemory(clock, CoroutineScope(SupervisorJob() + defaultDispatcher))

    override fun meta(type: ContentType, id: String): Flow<Outcome<MetaDetail>> = flow {
        val cached =
            cachedJson(type, id)?.let { json ->
                json.value.detail()?.let { Cached(it, json.fetchedAt, json.freshness) }
            }
        val state = cached?.state(clock.instant(), CacheDefaults.Meta)
        // What is on screen before the refresh: an expired copy is not shown, so it can't stand for the answer.
        val shown = cached?.value?.takeIf { state != CacheState.Expired }
        if (shown != null) emit(Outcome.Success(shown))
        if (state == CacheState.Fresh) return@flow
        when (val fetched = fetchFirst(type, id) { it.detail() }) {
            is Outcome.Success -> {
                remember(type, id, fetched.value)
                // Emitted unless it is what is already shown: the flow always says something, as `first()` expects.
                if (fetched.value.value != shown) emit(Outcome.Success(fetched.value.value))
            }
            is Outcome.Failure -> emitFallback(cached, state, fetched)
        }
    }
        .flowOn(defaultDispatcher)

    override suspend fun summary(type: ContentType, id: String, videoId: String?): MetaSummary? {
        val key = SummaryKey(type, id, videoId)
        return summaries.get(key) { tracedAsync("meta.summary.load") { loadSummary(key) } }
    }

    override suspend fun knownSummary(type: ContentType, id: String, videoId: String?): MetaSummary? {
        val key = SummaryKey(type, id, videoId)
        summaries.remembered(key)?.let {
            return it.summary
        }
        return withContext(defaultDispatcher) {
            cachedJson(type, id)
                ?.takeIf { it.state(clock.instant(), CacheDefaults.Meta) != CacheState.Expired }
                ?.value
                ?.summary(videoId)
                ?.also { summaries.remember(key, it) }
        }
    }

    /**
     * A summary from the cache while it is fresh or stale (a card or a hero shows a stale detail as it is: the title's
     * page refreshes it when opened), else from the add-ons; an expired copy only when they fail, within `staleError`.
     */
    private suspend fun loadSummary(key: SummaryKey): MetaSummary? {
        val cached = cachedJson(key.type, key.id)
        val state = cached?.state(clock.instant(), CacheDefaults.Meta)
        if (state != null && state != CacheState.Expired)
            cached.value.summary(key.videoId)?.let {
                return it
            }
        return when (val fetched = fetchFirst(key.type, key.id) { it.summary(key.videoId) }) {
            is Outcome.Success -> fetched.value.value.also { remember(key.type, key.id, fetched.value) }
            is Outcome.Failure ->
                cached?.takeIf { it.usableOnError(clock.instant(), CacheDefaults.Meta) }?.value?.summary(key.videoId)
        }
    }

    private suspend fun cachedJson(type: ContentType, id: String): Cached<MetaJson>? =
        (storage { store.get(type, id) } as? Outcome.Success)?.value?.let {
            Cached(MetaJson(it.value), it.fetchedAt, it.freshness)
        }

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

    /**
     * Asks the add-ons that serve the title in the user's order; the first whose answer [read] can read wins. An answer
     * it can't read counts as a parse failure, and the next add-on is asked.
     */
    private suspend fun <T : Any> fetchFirst(
        type: ContentType,
        id: String,
        read: (MetaJson) -> T?,
    ): Outcome<Answer<T>> {
        var firstError: DomainError? = null
        for (addon in addons.addons.first().serving(ResourceKind.Meta, type, id)) {
            val outcome =
                client.meta(addon, type, id).flatMap { meta ->
                    read(meta.value)?.let { Outcome.Success(Answer(addon, meta, it)) }
                        ?: Outcome.Failure(DomainError.Parse("The meta could not be read"))
                }
            when (outcome) {
                is Outcome.Success -> return outcome
                // "Not found" says less than a timeout, so the first real error is the one worth reporting.
                is Outcome.Failure ->
                    if (firstError == null && outcome.error != DomainError.NotFound) firstError = outcome.error
            }
        }
        return Outcome.Failure(firstError ?: DomainError.NotFound)
    }

    /** Caches what [answer]'s add-on wrote, and forgets the summaries read from an older copy. */
    private suspend fun remember(type: ContentType, id: String, answer: Answer<*>) {
        summaries.forget(type, id)
        val cached = Cached(answer.meta.value.text, clock.instant(), answer.meta.freshness)
        val outcome = storage { store.put(answer.addon.key, type, id, cached) }
        if (outcome is Outcome.Failure) logger.warn(TAG, "Meta of $id not cached: ${outcome.error}")
    }
}
