package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.CatalogResponseDto
import codes.afk.velvet.core.addons.protocol.ManifestDto
import codes.afk.velvet.core.addons.protocol.StreamsResponseDto
import codes.afk.velvet.core.addons.protocol.SubtitlesResponseDto
import codes.afk.velvet.core.addons.protocol.metaAnswerOf
import codes.afk.velvet.core.addons.protocol.toModel
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.Cacheable
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.network.HttpFetcher
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

private const val DEFAULT_MAX_CONCURRENT_REQUESTS = 8

/**
 * Speaks the Stremio add-on protocol: fetches manifests, catalogs, meta, streams and subtitles from one add-on, and
 * asks many add-ons for streams at once. Every call is main-safe, has its own timeout from [timeouts], and returns an
 * [Outcome] instead of throwing; callers see only [DomainError]s, never URLs.
 */
public class AddonClient(
    private val fetcher: HttpFetcher,
    private val timeouts: AddonTimeouts = AddonTimeouts(),
    private val maxConcurrentRequests: Int = DEFAULT_MAX_CONCURRENT_REQUESTS,
    private val observer: AddonCallObserver = AddonCallObserver.None,
) {
    init {
        require(maxConcurrentRequests > 0) { "maxConcurrentRequests must be positive" }
    }

    /** Fetches the manifest at [url], which is how an add-on is added and later refreshed. */
    public suspend fun manifest(url: AddonUrl): Outcome<AddonManifest> =
        observed(url, timeouts.manifest) {
            fetcher.getJson(manifestUrl(url), ManifestDto.serializer(), label = "addon.manifest").map { it.toModel() }
        }

    /**
     * One page of a catalog with the freshness the add-on sent; [extras] are the catalog's extra arguments, such as
     * `search`, `genre` and `skip`.
     */
    public suspend fun catalog(
        addon: Addon,
        type: ContentType,
        catalogId: String,
        extras: Map<String, String> = emptyMap(),
    ): Outcome<Cacheable<List<MetaPreview>>> =
        observed(addon.url, timeouts.catalog) {
            fetcher
                .getJson(
                    catalogUrl(addon.url, type, catalogId, extras),
                    CatalogResponseDto.serializer(),
                    label = "addon.catalog",
                )
                .map { traced("addon.catalog.model") { it.toModel() } }
        }

    /**
     * The detail of a title as the add-on wrote it ([MetaJson]: read as far as the caller needs), with its freshness;
     * [DomainError.NotFound] when the add-on answers without one.
     */
    public suspend fun meta(addon: Addon, type: ContentType, id: String): Outcome<Cacheable<MetaJson>> =
        observed(addon.url, timeouts.meta) {
            fetcher.getText(metaUrl(addon.url, type, id), label = "addon.meta", read = ::metaAnswerOf)
        }

    /**
     * The streams [addon] offers for [videoId] (a movie id or an episode id such as `tt0903747:1:1`), already filtered
     * to what Velvet shows (see [shownFrom]), in the add-on's own order.
     */
    public suspend fun streams(addon: Addon, type: ContentType, videoId: String): Outcome<List<Stream>> =
        observed(addon.url, timeouts.streams) { fetchStreams(addon, type, videoId) }

    /**
     * Streams from every add-on in [addons] that serves [type] and [videoId], asked in parallel. Emits a snapshot each
     * time an add-on answers (see [AddonResponses]); an add-on that fails or times out is an answer, not an error.
     */
    public fun streamsFromAddons(
        addons: List<Addon>,
        type: ContentType,
        videoId: String,
    ): Flow<AddonResponses<List<Stream>>> =
        fanOut(addons.serving(ResourceKind.Stream, type, videoId), timeouts.streams, maxConcurrentRequests, ::report) {
            fetchStreams(it, type, videoId)
        }

    /**
     * The titles matching [query] from every add-on in [addons] that has a search catalog (see [searchCatalogs]); the
     * others are not asked. Emits a snapshot each time an add-on answers (see [AddonResponses]). An add-on's answer is
     * the titles of all its search catalogs, in the catalog order, with the catalogs that failed ([SearchAnswer]); it
     * fails only when every one of its catalogs failed, and a catalog that has no match is an empty answer, not a
     * failure.
     */
    public fun searchAddons(addons: List<Addon>, query: String): Flow<AddonResponses<SearchAnswer>> =
        fanOut(addons.filter { it.searchCatalogs().isNotEmpty() }, timeouts.search, maxConcurrentRequests) {
            searchOne(it, it.searchCatalogs(), query)
        }

    /**
     * Asks only [catalogs] of [addon] for [query] again, under the search deadline: what a search keeps to try again
     * after some of its catalogs did not answer.
     */
    public suspend fun searchCatalogs(
        addon: Addon,
        catalogs: List<CatalogDefinition>,
        query: String,
    ): Outcome<SearchAnswer> = withDeadline(timeouts.search) { searchOne(addon, catalogs, query) }

    /** Subtitles [addon] offers; [extras] describe the file (`videoHash`, `videoSize`, `filename`). */
    public suspend fun subtitles(
        addon: Addon,
        type: ContentType,
        videoId: String,
        extras: Map<String, String> = emptyMap(),
    ): Outcome<List<Subtitle>> =
        observed(addon.url, timeouts.subtitles) {
            fetcher
                .getJson(
                    subtitlesUrl(addon.url, type, videoId, extras),
                    SubtitlesResponseDto.serializer(),
                    label = "addon.subtitles",
                )
                .map { it.toModel() }
        }

    /** [block] under [timeout], reported to the observer with how long it took. */
    private suspend fun <T> observed(url: AddonUrl, timeout: Duration, block: suspend () -> Outcome<T>): Outcome<T> {
        val started = TimeSource.Monotonic.markNow()
        val outcome = withDeadline(timeout, block)
        observer.onCall(AddonKey.of(url), outcome.answeredBy(), started.elapsedNow())
        return outcome
    }

    private fun report(addon: Addon, outcome: Outcome<*>, elapsed: Duration) {
        observer.onCall(AddonKey.of(addon.url), outcome.answeredBy(), elapsed)
    }

    private suspend fun fetchStreams(addon: Addon, type: ContentType, videoId: String): Outcome<List<Stream>> =
        fetcher
            .getJson(streamUrl(addon.url, type, videoId), StreamsResponseDto.serializer(), label = "addon.stream")
            .map {
                traced("addon.stream.model") { it.toModel().shownFrom(addon) }
            }
}

/**
 * Asks [catalogs] of [addon] for [query] at once and puts their titles together. Fails only when every one of them
 * failed; a catalog that failed beside others that answered is in [SearchAnswer.missed].
 */
private suspend fun AddonClient.searchOne(
    addon: Addon,
    catalogs: List<CatalogDefinition>,
    query: String,
): Outcome<SearchAnswer> {
    val outcomes = coroutineScope {
        catalogs
            .map { catalog ->
                async { catalog(addon, catalog.type, catalog.id, mapOf("search" to query)).map { it.value } }
            }
            .awaitAll()
    }
    val answers = outcomes.filterIsInstance<Outcome.Success<List<MetaPreview>>>()
    if (answers.isEmpty()) return outcomes.first() as Outcome.Failure
    val missed = catalogs.filterIndexed { i, _ -> outcomes[i] is Outcome.Failure }
    return Outcome.Success(SearchAnswer(answers.flatMap { it.value }, missed))
}
