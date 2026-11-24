package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.Browse
import codes.afk.velvet.core.data.CatalogInfo
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.GenreTitles
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.IntroTimingsRepository
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.QualityRepository
import codes.afk.velvet.core.data.SearchRepository
import codes.afk.velvet.core.data.SearchState
import codes.afk.velvet.core.data.SubtitleRepository
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Subtitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** An in-memory [AddonRepository]: [addons] is what the test sets; the operations edit it as the real one does. */
public class FakeAddonRepository(initial: List<Addon> = emptyList()) : AddonRepository {
    private val state = MutableStateFlow(initial)

    /** What [add] answers. A success also installs the add-on. */
    public var addOutcome: Outcome<Addon> = Outcome.Failure(DomainError.NotAnAddon)

    /** What [refreshManifests] answers. */
    public var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)

    /** How many times [refreshManifests] was called, and with which `force`. */
    public val refreshCalls: MutableList<Boolean> = mutableListOf()

    /** The AIOStreams choice passed to each [add]: null when the caller left it to the manifest. */
    public val addRequests: MutableList<Boolean?> = mutableListOf()

    private val healths = mutableMapOf<AddonKey, MutableStateFlow<AddonHealth>>()

    /** What [check] answers. */
    public var checkOutcome: Outcome<Unit> = Outcome.Success(Unit)

    /** The add-ons [check] was asked about, by key (never the link). */
    public val checkCalls: MutableList<AddonKey> = mutableListOf()

    override val installed: Flow<List<Addon>> = state

    override val addons: Flow<List<Addon>> = state.map { list -> list.filter { it.isEnabled } }

    /** Says how [addon] has been answering, as the health record would. */
    public fun setHealth(addon: AddonKey, health: AddonHealth) {
        healthOf(addon).value = health
    }

    private fun healthOf(addon: AddonKey) = healths.getOrPut(addon) { MutableStateFlow(AddonHealth.Unknown) }

    override suspend fun setEnabled(url: AddonUrl, enabled: Boolean): Outcome<Unit> {
        state.update { list -> list.map { if (it.url == url) it.copy(isEnabled = enabled) else it } }
        return Outcome.Success(Unit)
    }

    override suspend fun check(url: AddonUrl): Outcome<Unit> {
        checkCalls += AddonKey.of(url)
        return checkOutcome
    }

    override fun health(addon: AddonKey): Flow<AddonHealth> = healthOf(addon)

    /** Installs [added] directly, as if the user had added them. */
    public fun install(vararg added: Addon) {
        state.update { it + added }
    }

    override suspend fun add(rawUrl: String, isAiostreams: Boolean?): Outcome<Addon> {
        addRequests += isAiostreams
        val outcome = addOutcome
        if (outcome is Outcome.Success) state.update { it + outcome.value }
        return outcome
    }

    override suspend fun remove(url: AddonUrl): Outcome<Unit> {
        state.update { list -> list.filterNot { it.url == url } }
        return Outcome.Success(Unit)
    }

    override suspend fun reorder(url: AddonUrl, toIndex: Int): Outcome<Unit> {
        state.update { list ->
            val moved = list.firstOrNull { it.url == url } ?: return@update list
            val rest = list - moved
            rest.take(toIndex.coerceIn(0, rest.size)) + moved + rest.drop(toIndex.coerceIn(0, rest.size))
        }
        return Outcome.Success(Unit)
    }

    override suspend fun markAiostreams(url: AddonUrl?): Outcome<Unit> {
        state.update { list -> list.map { it.copy(isAiostreams = url != null && it.url == url) } }
        return Outcome.Success(Unit)
    }

    override suspend fun refreshManifests(force: Boolean): Outcome<Unit> {
        refreshCalls += force
        return refreshOutcome
    }
}

/**
 * A [CatalogRepository] that shows whatever [rows] holds, answers [titlesInGenre] from what the test registers with
 * [respondGenre] (anything else: not found), and records the requests.
 */
public class FakeCatalogRepository(initial: HomeRows = HomeRows(emptyList(), emptyList(), isRefreshing = false)) :
    CatalogRepository {
    /** The rows [homeRows] emits; set `value` to push new ones. */
    public val rows: MutableStateFlow<HomeRows> = MutableStateFlow(initial)

    /** What [loadMore] answers. */
    public var loadMoreOutcome: Outcome<Int> = Outcome.Success(0)

    /** The sources [loadMore] was asked for. */
    public val loadMoreRequests: MutableList<CatalogSource> = mutableListOf()

    private val genres = mutableMapOf<Pair<ContentType, String>, Outcome<GenreTitles>>()

    /** The `(type, genre)` pairs [titlesInGenre] was asked for. */
    public val genreRequests: MutableList<Pair<ContentType, String>> = mutableListOf()

    /** Makes [titlesInGenre] answer [outcome] for [genre] of [type], as listed by [catalog]. */
    public fun respondGenre(
        type: ContentType,
        genre: String,
        outcome: Outcome<List<MetaPreview>>,
        catalog: CatalogKey = CatalogKey(AddonKey("genre-catalogs"), type, "top"),
    ) {
        genres[type to genre] = outcome.map { GenreTitles(catalog, genre, it) }
    }

    /** What [info] answers for each catalog; a catalog not listed is not found. */
    public val infos: MutableMap<CatalogKey, CatalogInfo> = mutableMapOf()

    private val pages = mutableMapOf<Triple<CatalogKey, String?, Int>, Outcome<List<MetaPreview>>>()

    /** The `(genre, skip)` pairs [page] was asked for, per catalog. */
    public val pageRequests: MutableList<Triple<CatalogKey, String?, Int>> = mutableListOf()

    /** Makes [page] answer [outcome] for [genre] and [skip]; any other page is empty (the end). */
    public fun respondPage(catalog: CatalogKey, genre: String?, skip: Int, outcome: Outcome<List<MetaPreview>>) {
        pages[Triple(catalog, genre, skip)] = outcome
    }

    /** How many times [homeRows] was collected. */
    public var homeRowsCollections: Int = 0
        private set

    override fun homeRows(): Flow<HomeRows> {
        homeRowsCollections++
        return rows
    }

    override suspend fun info(catalog: CatalogKey): CatalogInfo? = infos[catalog]

    override suspend fun page(catalog: CatalogKey, genre: String?, skip: Int): Outcome<List<MetaPreview>> {
        val request = Triple(catalog, genre, skip)
        pageRequests += request
        return pages[request] ?: Outcome.Success(emptyList())
    }

    override suspend fun titlesInGenre(type: ContentType, genre: String): Outcome<GenreTitles> {
        genreRequests += type to genre
        return genres[type to genre] ?: Outcome.Failure(DomainError.NotFound)
    }

    override suspend fun loadMore(source: CatalogSource): Outcome<Int> {
        loadMoreRequests += source
        return loadMoreOutcome
    }

    /** What [browse] answers: null, no catalog lists its genres, until the test says otherwise. */
    public var browse: Browse? = null

    /** How many times [browse] was asked. */
    public var browseRequests: Int = 0
        private set

    override suspend fun browse(): Browse? {
        browseRequests++
        return browse
    }
}

/** A [MetaRepository] answering from what the test registers with [respond]; anything else is not found. */
public class FakeMetaRepository : MetaRepository {
    private val responses = mutableMapOf<Pair<ContentType, String>, Flow<Outcome<MetaDetail>>>()

    /** Makes [meta] emit [outcomes] for title [id]. */
    public fun respond(type: ContentType, id: String, vararg outcomes: Outcome<MetaDetail>) {
        responses[type to id] = flowOf(*outcomes)
    }

    /** Makes [meta] answer title [id] with [answers], for a detail that comes when the test says. */
    public fun respond(type: ContentType, id: String, answers: Flow<Outcome<MetaDetail>>) {
        responses[type to id] = answers
    }

    override fun meta(type: ContentType, id: String): Flow<Outcome<MetaDetail>> =
        responses[type to id] ?: flowOf(Outcome.Failure(DomainError.NotFound))
}

/**
 * A [TitleArtRepository] that fills a title's art from [art] (a title's backdrop and logo by its id) where it lacks
 * them, in one answer, and records what it was asked.
 */
public class FakeTitleArtRepository : TitleArtRepository {
    /** The backdrop and the logo of each title, by its id. */
    public val art: MutableMap<String, Pair<String?, String?>> = mutableMapOf()

    /** Every list of titles asked about, in order. */
    public val asked: MutableList<List<MetaPreview>> = mutableListOf()

    override fun withArt(titles: List<MetaPreview>): Flow<List<MetaPreview>> {
        asked += titles
        return flowOf(
            titles.map { title ->
                val (background, logo) = art[title.id] ?: (null to null)
                title.copy(background = title.background ?: background, logo = title.logo ?: logo)
            }
        )
    }
}

/** A [SubtitleRepository] that answers [outcome] and records what it was asked. */
public class FakeSubtitleRepository : SubtitleRepository {
    /** What [subtitles] answers. */
    public var outcome: Outcome<Map<String, List<Subtitle>>> = Outcome.Success(emptyMap())

    /** The video ids [subtitles] was asked for. */
    public val requests: MutableList<String> = mutableListOf()

    override suspend fun subtitles(
        type: ContentType,
        videoId: String,
        extras: Map<String, String>,
    ): Outcome<Map<String, List<Subtitle>>> {
        requests += videoId
        return outcome
    }
}

/**
 * A [QualityRepository] that answers what the test registers with [respond] (anything else: nothing known) and records
 * what it was asked. Set [answering] to false to make requests wait until it is true again; [cancelled] lists the
 * videos whose caller gave up while waiting.
 */
public class FakeQualityRepository : QualityRepository {
    private val answers = mutableMapOf<String, QualitySummary?>()

    /** The `(type, videoId)` pairs [quality] was asked for. */
    public val requests: MutableList<Pair<ContentType, String>> = mutableListOf()

    /** The video ids whose request was cancelled before it answered. */
    public val cancelled: MutableList<String> = mutableListOf()

    /** While false, every request waits. */
    public val answering: MutableStateFlow<Boolean> = MutableStateFlow(true)

    /** What [known] tells, by video: what a test says is already kept. */
    private val kept = mutableMapOf<String, QualitySummary>()

    /** Makes [quality] answer [summary] for [videoId]. */
    public fun respond(videoId: String, summary: QualitySummary?) {
        answers[videoId] = summary
    }

    /** Makes [known] tell [summary] for [videoId], as an answer already kept (fresh or stale). */
    public fun keep(videoId: String, summary: QualitySummary) {
        kept[videoId] = summary
    }

    override suspend fun known(type: ContentType, videoId: String): QualitySummary? = kept[videoId]

    override suspend fun quality(type: ContentType, videoId: String): QualitySummary? {
        requests += type to videoId
        var answered = false
        try {
            answering.first { it }
            answered = true
        } finally {
            if (!answered) cancelled += videoId
        }
        return answers[videoId]
    }
}

/**
 * A [SearchRepository] that answers each query with what the test registers through [respond]; any other query that is
 * long enough finds nothing. Recent searches behave as in the real one.
 */
public class FakeSearchRepository : SearchRepository {
    private val answers = mutableMapOf<String, List<SearchState>>()
    private val recents = MutableStateFlow<List<String>>(emptyList())

    /** Every query [results] was asked for, trimmed. */
    public val queries: MutableList<String> = mutableListOf()

    /** Makes the search for [query] emit [states] in order. */
    public fun respond(query: String, vararg states: SearchState) {
        answers[query] = states.toList()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun results(queries: Flow<String>): Flow<SearchState> =
        queries
            .map { it.trim() }
            .distinctUntilChanged()
            .flatMapLatest { query ->
                this.queries += query
                if (query.length < SearchRepository.MIN_QUERY_LENGTH) flowOf(SearchState.Idle)
                else
                    (answers[query]
                            ?: listOf(SearchState.Results(query, emptyList(), emptyList(), null, emptyList(), false)))
                        .asFlow()
            }

    /** Every [SearchState.Results] [retry] was asked to ask again. */
    public val retried: MutableList<SearchState.Results> = mutableListOf()

    private var afterRetry: SearchState.Results? = null

    /** Makes [retry] answer [results]; with nothing set it answers what it was given, nothing missed. */
    public fun respondToRetry(results: SearchState.Results) {
        afterRetry = results
    }

    override suspend fun retry(results: SearchState.Results): SearchState.Results {
        retried += results
        return afterRetry ?: results.copy(missed = emptyList())
    }

    private val alternatives = mutableMapOf<String, List<String>>()

    /** Makes [suggestions] answer [alternatives] for [query]. */
    public fun suggest(query: String, vararg alternatives: String) {
        this.alternatives[query.trim()] = alternatives.toList()
    }

    override suspend fun suggestions(query: String): List<String> = alternatives[query.trim()].orEmpty()

    override val recent: Flow<List<String>> = recents

    override suspend fun remember(query: String): Outcome<Unit> {
        recents.update { list ->
            (listOf(query.trim()) + list.filterNot { it.equals(query.trim(), true) }).take(SearchRepository.MAX_RECENT)
        }
        return Outcome.Success(Unit)
    }

    override suspend fun forget(query: String): Outcome<Unit> {
        recents.update { list -> list.filterNot { it.equals(query.trim(), true) } }
        return Outcome.Success(Unit)
    }

    override suspend fun clearRecent(): Outcome<Unit> {
        recents.value = emptyList()
        return Outcome.Success(Unit)
    }
}

/** An [IntroTimingsRepository] that answers [timings] for every episode and records what it was asked. */
public class FakeIntroTimingsRepository(public var timings: IntroTimings = IntroTimings.None) : IntroTimingsRepository {
    /** The video ids [timings] was asked for. */
    public val requests: MutableList<String> = mutableListOf()

    override suspend fun timings(videoId: String): IntroTimings {
        requests += videoId
        return timings
    }
}
