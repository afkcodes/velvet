package codes.afk.velvet.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CardMenuHost
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.ReadingWarmUp
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.MetaSummary
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.continueCardOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Focus moves fast; the TV's hero follows the card in focus only once focus has rested on it this long (the mock's ~400
 * ms settle): the hero's words, its stage and the title's detail change once, for the card the viewer stopped on, and
 * never for the cards focus only passes over.
 */
internal const val HERO_FOLLOW_MILLIS = 400L

/** How long a phone hero waits for its title's detail before it shows what the catalogs say. */
internal const val HERO_DETAIL_WAIT_MILLIS = 1_500L

/** Cinemeta's manifest: the usual catalog add-on, and a public link (not a secret like the viewer's own add-ons). */
internal const val CINEMETA_MANIFEST_URL = "https://v3-cinemeta.strem.io/manifest.json"

/** Which Home the ViewModel serves: each asks only for what it shows. */
internal enum class HomeLayout {
    /** The TV's: one hero, about the card in focus once focus rests; its tiles cut from each title's backdrop. */
    Tv,

    /** The phone's: a pager of heroes, and tiles cut from each title's backdrop with its logo. */
    Phone,
}

/**
 * The card in focus on TV, the cards beside it in its row, which are looked up once focus has rested, and its row
 * ([RowItem.key]), near which the catalogs are loaded. [moved] is true when focus brought it (the hero follows it once
 * focus rests), false for the title the hero is about while nothing has focus (shown at once).
 */
internal data class Focused(
    val target: HeroTarget,
    val neighbours: List<HeroTarget> = emptyList(),
    val rowKey: String? = null,
    val moved: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest and transformLatest: a newer focus or list replaces the old
@HiltViewModel(assistedFactory = HomeViewModel.Factory::class)
internal class HomeViewModel
@AssistedInject
constructor(
    @Assisted private val layout: HomeLayout,
    private val addons: AddonRepository,
    private val catalogs: CatalogRepository,
    art: TitleArtRepository,
    progress: ProgressRepository,
    private val watchlist: WatchlistRepository,
    private val titles: TitleDetails,
    private val badges: HeroBadges,
    cardActions: CardActions,
    private val readingWarmUp: ReadingWarmUp,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(layout: HomeLayout): HomeViewModel
    }

    private val tab = MutableStateFlow(HomeTab.All)

    /** Bumped by Retry: Home asks the catalogs again, as when it opens. */
    private val attempt = MutableStateFlow(0)

    /** How adding Cinemeta from the empty Home is going. */
    private val cinemeta = MutableStateFlow(CinemetaAdd.Idle)

    /** The long-press menu of a card; the route hands it to the screen as its menu controls. */
    val menu = CardMenuHost(cardActions, viewModelScope)
    private val focus = MutableStateFlow<Focused?>(null)

    /** The heroes (`type:id`) whose page the phone has shown, so their badges are asked for. */
    private val shown = MutableStateFlow<Set<String>>(emptySet())

    /** What is on screen: the phone's rows, and the tiles lacking art; the route hands it to the screen. */
    val onScreen = OnScreen(art)

    /** The catalogs near what the viewer sees, nearest first: the only ones the rows load ([catalogsNear]). */
    private val near = MutableStateFlow<List<CatalogKey>>(emptyList())

    /** The rows the viewer is at: on TV the one in focus (none: the first), on the phone those on screen. */
    private val anchors: Flow<Set<String>> =
        if (layout == HomeLayout.Tv) focus.map { setOfNotNull(it?.rowKey) }.distinctUntilChanged()
        else onScreen.rowsOnScreen

    private val rowUis = RowUis()

    private var sources: Map<String, CatalogSource> = emptyMap()
    private val growing = mutableSetOf<String>()

    /**
     * The card that had focus last, so a screen that comes back (from a title's page) can put focus where it was. It is
     * not part of the state: it changes on every focus move and nothing is drawn from it.
     */
    var lastFocusedKey: String? = null
        private set

    // Each part keeps its last value while the screen is away (a title's page over it): coming back shows Home as it
    // was at once, while each part starts again behind it (the catalogs refreshed when they are due) and changes only
    // what changed. Null until a part's first answer.
    private val addonSet: StateFlow<AddonSet?> = addons.addons.map { it.addonSet() }.keptIn(viewModelScope)

    private val cards: StateFlow<List<ContinueCardModel>?> =
        progress.continueWatching().flatMapLatest(::cardsOf).keptIn(viewModelScope)

    private val rows: StateFlow<HomeRows?> =
        attempt
            .flatMapLatest { catalogs.homeRows(near) }
            .onEach { home -> sources = home.rows.associate { it.source.rowKey to it.source } }
            .let(onScreen::fill)
            .keptIn(viewModelScope)

    // Traced (ENGINEERING_STANDARDS.md, "Tracing on a device"): the rows and cards made into the screen's form as
    // `home.content`, the screen's state as `home.state`, the continue-watching cards as `home.continue.cards`. Once
    // Home has something to show, reading streams is warmed up behind it (ReadingWarmUp), so the first title opened
    // doesn't pay for it.
    private val content: StateFlow<HomeContent> =
        combine(tab, addonSet, rows, cards, cinemeta) { tab, set, rows, cards, add ->
                traced("home.content") { contentOf(tab, set, rows, cards, add, rowUis) }
            }
            .onEach { if (it.isShown) readingWarmUp.afterFirstContent() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeContent.Loading)

    /** [content] as the viewer sees it: where they are tells the rows which catalogs are near, and so which to load. */
    private val seen: Flow<HomeContent> =
        combine(content, anchors) { content, anchors ->
            near.value = catalogsNear(content, anchors)
            content
        }

    private val hero: Flow<HeroUi?> =
        if (layout != HomeLayout.Tv) flowOf(null)
        else
            combine(content, focus) { content, focused ->
                    focused ?: restingTarget(content)?.let { Focused(it, moved = false) }
                }
                .distinctUntilChanged()
                .transformLatest { focused -> if (focused == null) emit(null) else emitAll(titles.heroFor(focused)) }

    private val heroes: Flow<ImmutableList<HeroUi>> =
        if (layout != HomeLayout.Phone) flowOf(persistentListOf())
        else content.map(::pagerTargets).distinctUntilChanged().flatMapLatest(::heroesOf).let(::withBadges)

    /** The titles on the watchlist, as hero keys (`type:id`), so a hero can say whether it is on it. */
    private val listed: Flow<Set<String>> =
        watchlist.items
            .map { items -> items.mapTo(mutableSetOf()) { "${it.type.value}:${it.id}" } }
            .distinctUntilChanged()

    val state: StateFlow<HomeUiState> =
        combine(tab, seen, hero, heroes, listed) { tab, content, hero, heroes, listed ->
                traced("home.state") {
                    HomeUiState(
                        tab,
                        content,
                        hero?.copy(onWatchlist = hero.key in listed),
                        heroes.map { it.copy(onWatchlist = it.key in listed) }.toImmutableList(),
                    )
                }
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
        val row = (state.value.content as? HomeContent.Loaded)?.continueWatching.orEmpty()
        val neighbours = row.besides(card).map { HeroTarget.Resume(it) }
        focus.value = Focused(HeroTarget.Resume(card), neighbours, RowItem.CONTINUE_KEY)
    }

    /** A tile of [row] has focus (TV): the hero is about it, its eyebrow the row it is in. */
    fun onTitleFocused(row: RowUi, title: MetaPreview) {
        lastFocusedKey = "${row.key}/${title.id}"
        val neighbours = row.titles.besides(title).map { HeroTarget.Title(it, eyebrow = row.heading) }
        focus.value = Focused(HeroTarget.Title(title, eyebrow = row.heading), neighbours, row.key)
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
                targets.mapNotNull { t -> titles.known(t)?.let { t.id to it } }.toMap()
            )
        val waited = MutableStateFlow(false)
        targets
            .filterNot { it.id in known.value }
            .forEach { target ->
                launch {
                    val info = titles.info(target)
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

    /**
     * Cards at once from what is known (remembered, or what was looked up before), then again as each title's detail
     * arrives, so a screen that comes back draws them as they were.
     */
    private fun cardsOf(items: List<WatchProgress>): Flow<List<ContinueCardModel>> = channelFlow {
        val known =
            MutableStateFlow<Map<String, MetaSummary>>(
                items.mapNotNull { item -> titles.knownCard(item)?.let { item.videoId to it } }.toMap()
            )
        items
            .filterNot { it.videoId in known.value }
            .forEach { item ->
                launch { titles.card(item)?.let { got -> known.update { it + (item.videoId to got) } } }
            }
        known.collect { summaries ->
            send(traced("home.continue.cards") { items.map { continueCardOf(it, summaries[it.videoId]) } })
        }
    }
}

/**
 * Each part of Home's state is kept in [scope] while the screen is away (a title's page over it) and starts again
 * behind its last value when the screen comes back; null until its first answer.
 */
private fun <T : Any> Flow<T>.keptIn(scope: CoroutineScope): StateFlow<T?> =
    stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

/**
 * The TV's hero for [focused]: a card focus brought once focus has rested on it ([HERO_FOLLOW_MILLIS]), with what is
 * known of it, then with what its detail says if that was not known. The title the hero is about while nothing has
 * focus shows at once with what is known, and its detail is asked once that rest has passed too, so a Home left at once
 * asks nothing. Then the cards beside it are looked up, so a step to one shows it whole. A focus that moves on cancels
 * all of it.
 */
private fun TitleDetails.heroFor(focused: Focused): Flow<HeroUi> = flow {
    if (focused.moved) delay(HERO_FOLLOW_MILLIS)
    val target = focused.target
    val known = known(target)
    emit(heroOf(target, known))
    if (known == null) {
        if (!focused.moved) delay(HERO_FOLLOW_MILLIS)
        emit(heroOf(target, info(target)))
    }
    focused.neighbours.forEach { info(it) }
}

/** The items just before and after [item] in this list, which focus reaches with one step. */
private fun <T> List<T>.besides(item: T): List<T> {
    val at = indexOf(item)
    return if (at < 0) emptyList() else listOfNotNull(getOrNull(at - 1), getOrNull(at + 1))
}

/** Whether this is what Home shows once it has asked: rows, or why there are none (not before, nor with no add-on). */
private val HomeContent.isShown: Boolean
    get() = this !is HomeContent.Loading && this !is HomeContent.NoAddons
