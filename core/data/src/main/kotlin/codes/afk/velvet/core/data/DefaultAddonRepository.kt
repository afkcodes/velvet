package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.database.VelvetDatabase
import codes.afk.velvet.core.datastore.AddonHealthStore
import codes.afk.velvet.core.datastore.InstalledAddonsStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.health
import codes.afk.velvet.core.model.looksLikeAiostreams
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

private const val TAG = "Addons"

/** How much of an add-on's key a log line shows: enough to tell add-ons apart. */
private const val KEY_PREFIX = 8

internal class DefaultAddonRepository
@Inject
constructor(
    private val store: InstalledAddonsStore,
    private val database: VelvetDatabase,
    private val calls: AddonHealthStore,
    private val client: AddonClient,
    private val clock: Clock,
    private val logger: Logger,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : AddonRepository {
    // Decoding the cached manifests is CPU work, so it runs on the default dispatcher, never the collector's.
    override val installed: Flow<List<Addon>> =
        combine(store.addons, database.manifests.observeAll()) { list, manifests ->
                list.mapNotNull { item ->
                    manifests[AddonKey.of(item.url)]?.let {
                        Addon(item.url, it.value, item.isAiostreams, item.isEnabled)
                    }
                }
            }
            .distinctUntilChanged()
            .flowOn(defaultDispatcher)

    override val addons: Flow<List<Addon>> =
        installed.map { list -> list.filter { it.isEnabled } }.distinctUntilChanged()

    override suspend fun setEnabled(url: AddonUrl, enabled: Boolean): Outcome<Unit> = storage {
        store.update { list -> list.map { if (it.url == url) it.copy(isEnabled = enabled) else it } }
    }

    override suspend fun check(url: AddonUrl): Outcome<Unit> = refresh(url)

    override fun health(addon: AddonKey): Flow<AddonHealth> =
        calls.calls.map { it[addon].orEmpty().health(clock.instant()) }.distinctUntilChanged()

    override suspend fun add(rawUrl: String, isAiostreams: Boolean?): Outcome<Addon> {
        val url = AddonUrl.parse(rawUrl) ?: return Outcome.Failure(DomainError.NotAnAddon)
        return fetchUsableManifest(url).flatMap { manifest -> install(url, manifest, isAiostreams) }
    }

    override suspend fun remove(url: AddonUrl): Outcome<Unit> = storage {
        store.update { list -> list.filterNot { it.url == url } }
        database.forgetAddon(AddonKey.of(url))
        calls.update { it - AddonKey.of(url) }
    }

    override suspend fun reorder(url: AddonUrl, toIndex: Int): Outcome<Unit> = storage {
        store.update { list -> list.movedTo(url, toIndex) }
    }

    override suspend fun markAiostreams(url: AddonUrl?): Outcome<Unit> = storage {
        store.update { list -> list.map { it.copy(isAiostreams = url != null && it.url == url) } }
    }

    override suspend fun refreshManifests(force: Boolean): Outcome<Unit> = storageOutcome {
        val cached = database.manifests.observeAll().first()
        val now = clock.instant()
        val due =
            store.addons.first().filter { item ->
                force || cached[AddonKey.of(item.url)]?.state(now, CacheDefaults.Manifest) != CacheState.Fresh
            }
        val failures = due.mapParallel { refresh(it.url) }.filterIsInstance<Outcome.Failure>()
        if (due.isNotEmpty() && failures.size == due.size) failures.first() else Outcome.Success(Unit)
    }

    private suspend fun install(url: AddonUrl, manifest: AddonManifest, isAiostreams: Boolean?): Outcome<Addon> =
        storage {
            // The manifest goes in first so the add-on is never listed without one.
            database.manifests.put(AddonKey.of(url), manifest, clock.instant())
            store.update { list ->
                list.withInstalled(
                    url,
                    isAiostreams ?: (manifest.looksLikeAiostreams() && list.none { it.isAiostreams }),
                )
            }
            val marked = store.addons.first().first { it.url == url }.isAiostreams
            Addon(url, manifest, marked)
        }

    private suspend fun refresh(url: AddonUrl): Outcome<Unit> =
        fetchUsableManifest(url)
            .flatMap { manifest -> storage { database.manifests.put(AddonKey.of(url), manifest, clock.instant()) } }
            .also { outcome ->
                if (outcome is Outcome.Failure) {
                    logger.warn(
                        TAG,
                        "Manifest of add-on ${AddonKey.of(url).value.take(KEY_PREFIX)} not refreshed: ${outcome.error}",
                    )
                }
            }

    /** The manifest at [url], or [DomainError.NotAnAddon] when what answers there isn't one Velvet can use. */
    private suspend fun fetchUsableManifest(url: AddonUrl): Outcome<AddonManifest> =
        when (val outcome = client.manifest(url)) {
            is Outcome.Failure ->
                if (outcome.error is DomainError.Parse) Outcome.Failure(DomainError.NotAnAddon) else outcome
            is Outcome.Success ->
                // A manifest that offers no resource Velvet understands is valid JSON but no use to the app.
                if (outcome.value.resources.isEmpty()) Outcome.Failure(DomainError.NotAnAddon) else outcome
        }
}

/** This list with [url] installed: new add-ons go last, installed ones stay where they are. AIOStreams is exclusive. */
private fun List<InstalledAddon>.withInstalled(url: AddonUrl, isAiostreams: Boolean): List<InstalledAddon> {
    val existing = firstOrNull { it.url == url }
    val entry = InstalledAddon(url, isAiostreams || existing?.isAiostreams == true)
    val others = if (isAiostreams) map { it.copy(isAiostreams = false) } else this
    return if (existing == null) others + entry else others.map { if (it.url == url) entry else it }
}

/** This list with [url] moved to [toIndex] (clamped), the others keeping their order; unchanged if it isn't there. */
private fun List<InstalledAddon>.movedTo(url: AddonUrl, toIndex: Int): List<InstalledAddon> {
    val moved = firstOrNull { it.url == url } ?: return this
    val rest = filterNot { it.url == url }
    val index = toIndex.coerceIn(0, rest.size)
    return rest.take(index) + moved + rest.drop(index)
}
