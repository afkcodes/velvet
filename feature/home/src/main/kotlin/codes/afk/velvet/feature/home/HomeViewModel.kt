package codes.afk.velvet.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.ui.ContinueCardModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Focus moves fast; the add-on is asked about a title only once focus has rested on it this long. */
internal const val FOCUS_REST_MILLIS = 150L

/** The hero and the tint that goes with it. */
private data class HeroState(val hero: HeroUi?, val tint: TitleTint)

private fun <T : Any> Flow<T>.startingWithNull(): Flow<T?> = flow {
    emit(null)
    emitAll(this@startingWithNull)
}

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest and transformLatest: a newer focus or list replaces the old
@HiltViewModel
internal class HomeViewModel
@Inject
constructor(
    addons: AddonRepository,
    private val catalogs: CatalogRepository,
    progress: ProgressRepository,
    private val titles: TitleDetails,
) : ViewModel() {
    private val tab = MutableStateFlow(HomeTab.All)
    private val focus = MutableStateFlow<HeroTarget?>(null)
    private var sources: Map<String, CatalogSource> = emptyMap()
    private val growing = mutableSetOf<String>()
    private var lastTint = TitleTint.Default

    /**
     * The card that had focus last, so a screen that comes back (from a title's page) can put focus where it was. It is
     * not part of the state: it changes on every focus move and nothing is drawn from it.
     */
    var lastFocusedKey: String? = null
        private set

    private val cards: Flow<List<ContinueCardModel>> = progress.continueWatching().flatMapLatest(::cardsOf)

    private val rows =
        catalogs
            .homeRows()
            .onEach { home -> sources = home.rows.associate { it.source.rowKey to it.source } }
            .startingWithNull()

    private val content: Flow<HomeContent> =
        combine(tab, addons.addons.map { it.isEmpty() }.startingWithNull(), rows, cards.startingWithNull()) {
                tab,
                noAddons,
                rows,
                cards ->
                contentOf(tab, noAddons, rows, cards)
            }
            .distinctUntilChanged()

    private val heroState: Flow<HeroState> =
        combine(content, focus) { content, focused -> focused ?: defaultTarget(content) }
            .distinctUntilChanged()
            .transformLatest { target ->
                if (target == null) {
                    emit(HeroState(null, lastTint))
                    return@transformLatest
                }
                emit(HeroState(heroOf(target, null), lastTint))
                delay(FOCUS_REST_MILLIS)
                val hero = heroOf(target, titles.info(target.type, target.id))
                emit(HeroState(hero, lastTint))
                lastTint = titles.tintOf(hero.backdrop)
                emit(HeroState(hero, lastTint))
            }

    val state: StateFlow<HomeUiState> =
        combine(tab, content, heroState) { tab, content, hero -> HomeUiState(tab, content, hero.hero, hero.tint) }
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
     * What the hero is about when nothing has focus: the first thing to continue, or the first title of the first row.
     */
    private fun defaultTarget(content: HomeContent): HeroTarget? {
        val loaded = content as? HomeContent.Loaded
        val card = loaded?.continueWatching?.firstOrNull()
        val row = loaded?.rows?.firstOrNull()
        return when {
            card != null -> HeroTarget.Resume(card)
            row != null -> row.titles.firstOrNull()?.let { HeroTarget.Title(it, eyebrow = "#1 in ${row.heading}") }
            else -> null
        }
    }

    /** Cards at once from what was remembered, then again as each title's detail arrives. */
    private fun cardsOf(items: List<WatchProgress>): Flow<List<ContinueCardModel>> = channelFlow {
        val known = MutableStateFlow<Map<String, TitleInfo>>(emptyMap())
        items
            .map { it.title }
            .distinctBy { it.id }
            .forEach { title ->
                launch { titles.info(title.type, title.id)?.let { info -> known.update { it + (title.id to info) } } }
            }
        known.collect { infos -> send(items.map { cardOf(it, infos[it.title.id]) }) }
    }
}
