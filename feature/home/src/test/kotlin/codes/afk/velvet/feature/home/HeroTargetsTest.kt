package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.toSummary
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the phone's hero pager holds, and the meta line under each title, as the Home mock has them. */
class HeroTargetsTest {
    private fun row(heading: String, type: ContentType, vararg ids: String) =
        RowUi(
            key = heading,
            heading = heading,
            source = "Cinemeta",
            titles = ids.map { metaPreview(it, type = type) }.toImmutableList(),
            canLoadMore = false,
            catalog = CatalogKey(AddonKey("cinemeta"), type, "top"),
        )

    private val movies = row("Popular Movies", ContentType.Movie, "tt1", "tt2", "tt3", "tt4")
    private val series = row("Popular Series", ContentType.Series, "tt5", "tt6", "tt7")

    private fun card(videoId: String) =
        ContinueCardModel(
            videoId = videoId,
            titleId = videoId.substringBefore(':'),
            type = ContentType.Movie,
            name = "Title",
            label = "31 min left",
            timeLeft = "31 min left",
            fraction = .4f,
            artwork = null,
        )

    private fun loaded(vararg rows: RowUi, cards: List<ContinueCardModel> = emptyList()) =
        HomeContent.Loaded(cards.toImmutableList(), rows.toList().toImmutableList(), persistentListOf(), false)

    private fun List<HeroTarget>.titles() = map { (it as HeroTarget.Title) }

    @Test
    fun `the pager takes the first two rows in turn, five titles in all, each saying where it ranks`() {
        val targets = pagerTargets(loaded(movies, series)).titles()
        assertEquals(listOf("tt1", "tt5", "tt2", "tt6", "tt3"), targets.map { it.id })
        assertEquals(
            listOf(
                "#1 in Popular Movies",
                "#1 in Popular Series",
                "#2 in Popular Movies",
                "#2 in Popular Series",
                "#3 in Popular Movies",
            ),
            targets.map { it.eyebrow },
        )
    }

    @Test
    fun `a title in both rows is in the pager once, where it ranks first`() {
        val twice = row("Popular Series", ContentType.Movie, "tt1", "tt9")
        assertEquals(listOf("tt1", "tt2", "tt9", "tt3", "tt4"), pagerTargets(loaded(movies, twice)).map { it.id })
    }

    @Test
    fun `a title being watched keeps its place and resumes`() {
        val targets = pagerTargets(loaded(movies, cards = listOf(card("tt2")))).titles()
        assertEquals(listOf(null, "tt2", null, null), targets.map { it.resume?.videoId })
    }

    @Test
    fun `with no catalog to rank from, the pager holds what is being watched`() {
        val targets = pagerTargets(loaded(cards = listOf(card("tt8"), card("tt9"))))
        assertEquals(listOf("tt8", "tt9"), targets.map { (it as HeroTarget.Resume).card.videoId })
    }

    @Test
    fun `nothing is in the pager while loading`() {
        assertEquals(emptyList<HeroTarget>(), pagerTargets(HomeContent.Loading))
    }

    @Test
    fun `the TV's resting hero is the first thing to continue, else number one of the first row`() {
        assertEquals("tt8", restingTarget(loaded(movies, cards = listOf(card("tt8"))))?.id)
        val first = restingTarget(loaded(movies, series)) as HeroTarget.Title
        assertEquals("tt1", first.id)
        assertEquals("#1 in Popular Movies", first.eyebrow)
        assertNull(restingTarget(HomeContent.NoAddons))
    }

    @Test
    fun `the meta line is up to two genres, the year and the runtime`() {
        val detail = metaDetail("tt1").copy(runtime = "166 min")
        assertEquals(
            "Sci-Fi · Adventure · 2024 · 2 h 46 min",
            metaLine(ContentType.Movie, listOf("Sci-Fi", "Adventure", "Drama"), "2024", detail.toSummary()),
        )
        assertEquals(
            "Drama · 2023 · 3 h",
            metaLine(ContentType.Movie, listOf("Drama"), "2023", detail.copy(runtime = "180 min").toSummary()),
        )
    }

    @Test
    fun `a series says its seasons, not counting specials, and its first year`() {
        fun episode(season: Int) = Video("tt5:$season:1", "Episode", season, 1, null, null, null)
        val detail = metaDetail("tt5", type = ContentType.Series).copy(videos = listOf(0, 1, 1, 2).map(::episode))
        assertEquals(
            "Drama · History · 2024 · 2 seasons",
            metaLine(ContentType.Series, listOf("Drama", "History"), "2024–", detail.toSummary()),
        )
        val one = detail.copy(videos = listOf(episode(1)))
        assertEquals("Drama · 2024 · 1 season", metaLine(ContentType.Series, listOf("Drama"), "2024", one.toSummary()))
    }

    @Test
    fun `what is not known yet is left out`() {
        assertEquals("2024", metaLine(ContentType.Movie, emptyList(), "2024", null))
        assertNull(metaLine(ContentType.Series, emptyList(), null, null))
    }
}
