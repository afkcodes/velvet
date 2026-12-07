package codes.afk.velvet.feature.home.preview

import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.feature.home.CinemetaAdd
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeTab
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.RowUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Made-up screens for previews and screenshot tests: invented titles on `img.example.net`, which no real artwork
 * answers, so a screenshot never depends on the network or on somebody's poster. States are built the way the ViewModel
 * builds them.
 */
internal object HomeSamples {
    private const val IMG = "https://img.example.net"
    private const val RATING = 7.4

    private fun movie(id: String, name: String) =
        MetaPreview(id, ContentType.Movie, name, "$IMG/$id.jpg", "2025", RATING, listOf("Drama"))

    private val movieNames =
        listOf(
            "Harbour Lights",
            "The Quiet Mile",
            "Northern Static",
            "Paper Moons",
            "Glass Orchard",
            "Low Tide",
            "Iron Meadow",
            "Velvet Hour",
        )
    private val seriesNames =
        listOf(
            "Slow Current",
            "The Night Desk",
            "Salt & Ember",
            "Fallow",
            "Midwinter",
            "Copper Lane",
            "Open Water",
            "Stillwater",
        )

    val movies =
        RowUi(
            key = "cinemeta/movie/top",
            heading = "Popular Movies",
            source = "Cinemeta",
            titles = movieNames.mapIndexed { i, name -> movie("tt10$i", name) }.toImmutableList(),
            canLoadMore = true,
            catalog = CatalogKey(AddonKey("cinemeta"), ContentType.Movie, "top"),
        )

    val series =
        RowUi(
            key = "cinemeta/series/top",
            heading = "Popular Series",
            source = "Cinemeta",
            titles =
                seriesNames
                    .mapIndexed { i, name -> movie("tt20$i", name).copy(type = ContentType.Series) }
                    .toImmutableList(),
            canLoadMore = false,
            catalog = CatalogKey(AddonKey("cinemeta"), ContentType.Series, "top"),
        )

    private fun card(id: String, name: String, label: String, fraction: Float) =
        ContinueCardModel(
            videoId = id,
            titleId = id.substringBefore(':'),
            type = ContentType.Series,
            name = name,
            label = label,
            timeLeft = label.substringAfterLast(" · "),
            fraction = fraction,
            artwork = "$IMG/$id-still.jpg",
        )

    val continueWatching =
        persistentListOf(
            card("tt300:6:4", "Slow Current", "S6, E4 · 3 min left", 0.9f),
            card("tt301:2:3", "The Night Desk", "S2, E3 · 31 min left", 0.35f),
            card("tt302:1:1", "Salt & Ember", "S1, E1 · 38 min left", 0.12f),
            card("tt303:4:6", "Fallow", "S4, E6 · 44 min left", 0.05f),
        )

    private val resumeHero =
        HeroUi(
            key = "series:tt300",
            type = ContentType.Series,
            titleId = "tt300",
            resumeVideoId = "tt300:6:4",
            name = "Slow Current",
            backdrop = "$IMG/hero-bg.jpg",
            logo = "$IMG/hero-light-logo.png",
            logoIsDark = false,
            eyebrow = null,
            resumeLabel = "Resume S6 · E4",
            rating = "7.6",
            year = "2022",
            runtime = null,
            genres = "Drama, Thriller",
            overview =
                "Lamb tries to work out who Frank is working for. " +
                    "Sid, River and Coe do everything to evade the hit squad.",
            timeLeft = "3 min left",
            meta = "Drama · Thriller · 2022 · 6 seasons",
        )

    private val titleHero =
        resumeHero.copy(
            key = "movie:tt100",
            type = ContentType.Movie,
            titleId = "tt100",
            resumeVideoId = null,
            name = "Harbour Lights",
            eyebrow = "#1 in Popular Movies",
            resumeLabel = null,
            rating = "8.4",
            year = "2026",
            runtime = "2 h 53 min",
            genres = "Action, Adventure",
            overview =
                "A lighthouse keeper's last winter turns into a race against the weather " +
                    "and the people who want the lamp dark.",
            timeLeft = null,
            meta = "Sci-Fi · Adventure · 2024 · 2 h 46 min",
            badges = persistentListOf("4K", "Dolby Vision", "Atmos", "CC"),
        )

    /** The phone's pager takes the first two rows in turn: #1 of each, then #2 of each. */
    private val moreHeroes =
        persistentListOf(
            resumeHero.copy(
                key = "series:tt200",
                titleId = "tt200",
                resumeVideoId = null,
                name = "Slow Current",
                backdrop = "$IMG/hero2-bg.jpg",
                logo = "$IMG/hero2-light-logo.png",
                eyebrow = "#1 in Popular Series",
                resumeLabel = null,
                timeLeft = null,
                meta = "Drama · History · 2024 · 1 season",
                badges = persistentListOf("4K", "Dolby Vision", "5.1", "CC"),
            ),
            titleHero.copy(
                key = "movie:tt101",
                titleId = "tt101",
                name = "The Quiet Mile",
                backdrop = "$IMG/hero3-bg.jpg",
                eyebrow = "#2 in Popular Movies",
            ),
            titleHero.copy(
                key = "movie:tt102",
                titleId = "tt102",
                name = "Northern Static",
                eyebrow = "#3 in Popular Movies",
            ),
        )

    /** The phone's pager: [first] heroes, then the next titles of the first row. */
    private fun pagerOf(vararg first: HeroUi) = (first.toList() + moreHeroes).toImmutableList()

    private val notices = persistentListOf("No answer from Cinemeta · Popular Series")

    private fun loaded(
        hero: HeroUi?,
        heroes: ImmutableList<HeroUi>,
        cards: Boolean,
        rows: List<RowUi>,
        notices: ImmutableList<String> = persistentListOf(),
        refreshing: Boolean = false,
        tab: HomeTab = HomeTab.All,
    ) =
        HomeUiState(
            tab = tab,
            content =
                HomeContent.Loaded(
                    continueWatching = if (cards) continueWatching else persistentListOf(),
                    rows = rows.toImmutableList(),
                    notices = notices,
                    isRefreshing = refreshing,
                ),
            hero = hero,
            heroes = heroes,
        )

    /** Everything arrived: something to continue, two catalogs. */
    val full: HomeUiState =
        loaded(resumeHero, pagerOf(resumeHero, titleHero), cards = true, rows = listOf(movies, series))

    /** The hero of a title nobody is resuming, as the phone shows it first. */
    val fullWithTitleHero: HomeUiState =
        loaded(titleHero, pagerOf(titleHero), cards = false, rows = listOf(movies, series))

    /** The phone as the Home mock draws it: a ranked pager, something to continue, two catalogs. */
    val phone: HomeUiState = loaded(titleHero, pagerOf(titleHero), cards = true, rows = listOf(movies, series))

    /** The same, with the front title on the watchlist. */
    val phoneSaved: HomeUiState = phone.copy(heroes = pagerOf(titleHero.copy(onWatchlist = true)))

    /** The first catalog has not come yet (it loads as the viewer nears it): a skeleton under its heading. */
    val waitingRow: HomeUiState =
        loaded(
            titleHero,
            pagerOf(titleHero),
            cards = false,
            rows = listOf(movies.copy(titles = persistentListOf(), canLoadMore = false, isWaiting = true), series),
        )

    /** One catalog answered, another did not: its row is missing and a line says so. */
    val partialFailure: HomeUiState =
        loaded(titleHero, pagerOf(titleHero), cards = false, rows = listOf(movies), notices = notices)

    val loading: HomeUiState = HomeUiState(content = HomeContent.Loading)

    val noAddons: HomeUiState = HomeUiState(content = HomeContent.NoAddons)

    /** Add-ons are installed but gave nothing to show. */
    val empty: HomeUiState = HomeUiState(content = HomeContent.Empty(notices))

    /** Add-ons are installed but none has a catalog: Home offers Cinemeta. */
    val noCatalogs: HomeUiState = HomeUiState(content = HomeContent.NoCatalogs())

    /** The same, with Cinemeta being added. */
    val addingCinemeta: HomeUiState = HomeUiState(content = HomeContent.NoCatalogs(CinemetaAdd.Adding))

    /** The same, after adding Cinemeta failed. */
    val cinemetaFailed: HomeUiState = HomeUiState(content = HomeContent.NoCatalogs(CinemetaAdd.Failed))

    /** No connection, and nothing remembered. */
    val offline: HomeUiState = HomeUiState(content = HomeContent.Offline)

    /** No connection: Home shows what it remembers, and says so. */
    val offlineRemembered: HomeUiState =
        phone.copy(content = (phone.content as HomeContent.Loaded).copy(isOffline = true))
}
