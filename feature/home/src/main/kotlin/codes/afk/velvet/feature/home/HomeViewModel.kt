package codes.afk.velvet.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CardMenuHost
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.data.withArt
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.continueCardOf
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Focus moves fast; the add-on is asked about a title only once focus has rested on it this long. */
internal const val FOCUS_REST_MILLIS = 150L

/** How long a phone hero waits for its title's detail before it shows what the catalogs say. */
internal const val HERO_DETAIL_WAIT_MILLIS = 1_500L

/** Cinemeta's manifest: the usual catalog add-on, and a public link (not a secret like the viewer's own add-ons). */
internal const val CINEMETA_MANIFEST_URL = "https://v3-cinemeta.strem.io/manifest.json"

private fun <T : Any> Flow<T>.startingWithNull(): Flow<T?> = flow {
    emit(null)
    emitAll(this@startingWithNull)
}

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest and transformLatest: a newer focus or list replaces the old
@HiltViewModel
internal class HomeViewModel
@Inject
constructor(
    private val addons: AddonRepository,
    private val catalogs: CatalogRepository,
    private val art: TitleArtRepository,
    progress: ProgressRepository,
    private val watchlist: WatchlistRepository,
    private val titles: TitleDetails,
    private val badges: HeroBadges,
    cardActions: CardActions,
) : ViewModel() {
    private val tab = MutableStateFlow(HomeTab.All)

    /** Bumped by Retry: Home asks the catalogs again, as when it opens. */
    private val attempt = MutableStateFlow(0)

    /** How adding Cinemeta from the empty Home is going. */
    private val cinemeta = MutableStateFlow(CinemetaAdd.Idle)

    /** The long-press menu of a card; the route hands it to the screen as its menu controls. */
    val menu = CardMenuHost(cardActions, viewModelScope)
    private val focus = MutableStateFlow<HeroTarget?>(null)

    /** The heroes (`type:id`) whose page the phone has shown, so their badges are asked for. */
    private val shown = MutableStateFlow<Set<String>>(emptySet())

    private var sources: Map<String, CatalogSource> = emptyMap()
    private val growing = mutableSetOf<String>()

    /**
     * The card that had focus last, so a screen that comes back (from a title's page) can put focus where it was. It is
     * not part of the state: it changes on every focus move and nothing is drawn from it.
     */
    var lastFocusedKey: String? = null
        private set

    private val cards: Flow<List<ContinueCardModel>> = progress.continueWatching().flatMapLatest(::cardsOf)

    private val rows =
        attempt
            .flatMapLatest { catalogs.homeRows() }
            .flatMapLatest { home -> home.withArt(art) }
            .onEach { home -> sources = home.rows.associate { it.source.rowKey to it.source } }
            .startingWithNull()

    private val content: Flow<HomeContent> =
        combine(
                tab,
                addons.addons.map { it.addonSet() }.startingWithNull(),
                rows,
                cards.startingWithNull(),
                cinemeta,
                ::contentOf,
            )
            .distinctUntilChanged()

    private val hero: Flow<HeroUi?> =
        combine(content, focus) { content, focused -> focused ?: restingTarget(content) }
            .distinctUntilChanged()
            .transformLatest { target ->
                if (target == null) {
                    emit(null)
                    return@transformLatest
                }
                emit(heroOf(target, null))
                delay(FOCUS_REST_MILLIS)
                emit(heroOf(target, titles.info(target.type, target.id)))
            }

    private val heroes: Flow<ImmutableList<HeroUi>> =
        content.map(::pagerTargets).distinctUntilChanged().flatMapLatest(::heroesOf).let(::withBadges)

    /** The titles on the watchlist, as hero keys (`type:id`), so a hero can say whether it is on it. */
    private val listed: Flow<Set<String>> =
        watchlist.items
            .map { items -> items.mapTo(mutableSetOf()) { "${it.type.value}:${it.id}" } }
            .distinctUntilChanged()

    val state: StateFlow<HomeUiState> =
        combine(tab, content, hero, heroes, listed) { tab, content, hero, heroes, listed ->
                HomeUiState(
                    tab,
                    content,
                    hero?.copy(onWatchlist = hero.key in listed),
                    heroes.map { it.copy(onWatchlist = it.key in listed) }.toImmutableList(),
                )
            }
            .combine(menu.menu) { state, open -> state.copy(menu = open) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState())

    fun onTabSelected(selected: HomeTab) {
        if (tab.value == selected) return
        focus.value = null
        tab.value = selected
    }

    /** A continue-watching card has focus (TV): the hero is about it. */
    fun onContinueFocused(card: ContinueCardModel) {
        lastFocusedKey = "continue/${card.videoId}"
        focus.value = HeroTarget.Resume(card)
    }

    /** A poster of [row] has focus (TV): the hero is about it. */
    fun onTitleFocused(row: RowUi, title: MetaPreview) {
        lastFocusedKey = "${row.key}/${title.id}"
        focus.value = HeroTarget.Title(title)
    }

    /** Ask the catalogs again, as when Home opens. */
    fun onRetry() {
        attempt.update { it + 1 }
    }

    /**
     * Install Cinemeta, the usual catalog add-on, as Settings' "Add an add-on" installs any link: through
     * [AddonRepository.add], not marked as AIOStreams. Home fills as its catalogs arrive; a failure is shown, and the
     * offer stays. Asked again while it is working, it does nothing.
     */
    fun onAddCinemeta() {
        if (cinemeta.getAndUpdate { CinemetaAdd.Adding } == CinemetaAdd.Adding) return
        viewModelScope.launch {
            val outcome = addons.add(CINEMETA_MANIFEST_URL, isAiostreams = false)
            cinemeta.value = if (outcome is Outcome.Success) CinemetaAdd.Idle else CinemetaAdd.Failed
        }
    }

    /** The phone's hero pager has settled on the page of hero [key] (`type:id`): its badges are asked for, once. */
    fun onHeroShown(key: String) {
        shown.update { it + key }
    }

    /** The row [rowKey] has shown its last title: fetch the page after it, once at a time. */
    fun onLoadMore(rowKey: String) {
        val source = sources[rowKey] ?: return
        if (!growing.add(rowKey)) return
        viewModelScope.launch {
            catalogs.loadMore(source)
            growing.remove(rowKey)
        }
    }

    /**
     * The pager's heroes, each [HeroUi.settled] once its title's detail has come (or nobody could say), so the phone
     * shows a page once, as it will stay: its art, logo and words never change under the eye. A title whose detail is
     * slower than [HERO_DETAIL_WAIT_MILLIS] is shown as the catalogs have it. Details already known are there at once.
     */
    private fun heroesOf(targets: List<HeroTarget>): Flow<ImmutableList<HeroUi>> = channelFlow {
        // A title nobody could say anything about is known too, as null: it is shown as the catalogs have it.
        val known =
            MutableStateFlow<Map<String, TitleInfo?>>(
                targets.mapNotNull { t -> titles.known(t.type, t.id)?.let { t.id to it } }.toMap()
            )
        val waited = MutableStateFlow(false)
        targets
            .filterNot { it.id in known.value }
            .forEach { target ->
                launch {
                    val info = titles.info(target.type, target.id)
                    known.update { it + (target.id to info) }
                }
            }
        launch {
            delay(HERO_DETAIL_WAIT_MILLIS)
            waited.value = true
        }
        combine(known, waited) { infos, late ->
                targets.map { heroOf(it, infos[it.id]).copy(settled = late || it.id in infos) }.toImmutableList()
            }
            .collect(::send)
    }

    /**
     * [pages] with their quality badges, which join a hero when they arrive, so the hero itself never waits. A hero's
     * badges are asked for once the phone has shown its page ([onHeroShown]), once while it stays in the pager; a title
     * that leaves the pager stops being asked about, and everything stops with the screen's state.
     */
    private fun withBadges(pages: Flow<ImmutableList<HeroUi>>): Flow<ImmutableList<HeroUi>> = channelFlow {
        val answers = MutableStateFlow<Map<String, ImmutableList<String>>>(emptyMap())
        val asking = mutableMapOf<String, Job>()
        combine(pages, shown, answers) { pager, shownKeys, known -> Triple(pager, shownKeys, known) }
            .collect { (pager, shownKeys, known) ->
                val wanted = pager.filter { it.key in shownKeys }.associateBy { it.key }
                (asking.keys - wanted.keys).forEach { key -> asking.remove(key)?.cancel() }
                (wanted - asking.keys).forEach { (key, hero) ->
                    asking[key] = launch {
                        val found = badges.of(hero)
                        answers.update { it + (key to found) }
                    }
                }
                send(
                    pager
                        .map { hero -> known[hero.key]?.let { hero.copy(badges = it, badgesKnown = true) } ?: hero }
                        .toImmutableList()
                )
            }
    }

    /** Cards at once from what was remembered, then again as each title's detail arrives. */
    private fun cardsOf(items: List<WatchProgress>): Flow<List<ContinueCardModel>> = channelFlow {
        val known = MutableStateFlow<Map<String, MetaDetail>>(emptyMap())
        items
            .map { it.title }
            .distinctBy { it.id }
            .forEach { title ->
                launch { titles.detail(title.type, title.id)?.let { got -> known.update { it + (title.id to got) } } }
            }
        known.collect { details -> send(items.map { continueCardOf(it, details[it.title.id]) }) }
    }
}
