package codes.afk.velvet.feature.detail.preview

import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.core.ui.sources.SourceCard
import codes.afk.velvet.core.ui.sources.SourceClip
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceFilterUi
import codes.afk.velvet.core.ui.sources.SourceRowUi
import codes.afk.velvet.core.ui.sources.SourceStall
import codes.afk.velvet.core.ui.sources.SourceStatus
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.SourcesUi
import codes.afk.velvet.feature.detail.AboutUi
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.EpisodeProgress
import codes.afk.velvet.feature.detail.EpisodeUi
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.FactUi
import codes.afk.velvet.feature.detail.MoreUi
import codes.afk.velvet.feature.detail.PlayStatus
import codes.afk.velvet.feature.detail.PlayUi
import codes.afk.velvet.feature.detail.SeasonUi
import codes.afk.velvet.feature.detail.SeeAllTarget
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.TitleUi
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Made-up title pages for previews and screenshot tests: invented titles on `img.example.net`, which no real artwork
 * answers, so a screenshot never depends on the network or on somebody's poster. The words are as long as the Title
 * mock's, so the layout is measured against it.
 */
internal object DetailSamples {
    private const val IMG = "https://img.example.net"
    private const val RATING = 7.4
    private val badges = persistentListOf("4K", "Dolby Vision", "Atmos", "CC")

    private val moreTitles =
        listOf("Harbour Lights", "The Quiet Mile", "Northern Static", "Paper Moons", "Glass Orchard", "Low Tide")
            .mapIndexed { i, name ->
                MetaPreview("tt20$i", ContentType.Movie, name, "$IMG/more$i.jpg", "2024", RATING, listOf("Drama"))
            }
            .toImmutableList()

    private val more =
        MoreUi(
            genre = "Drama",
            heading = "More Drama",
            titles = moreTitles,
            seeAll = SeeAllTarget(CatalogKey(AddonKey("genres"), ContentType.Movie, "top"), "Drama"),
        )

    /** The Title mock's sources, best first: the first is what Play starts by itself. */
    val found =
        SourcesContent.Found(
            found = 6,
            filters =
                persistentListOf(
                    SourceFilterUi(SourceFilter.All, "All", 6, selected = true),
                    SourceFilterUi(SourceFilter.Only(Resolution.Uhd), "4K", 3, selected = false),
                    SourceFilterUi(SourceFilter.Only(Resolution.FullHd), "1080p", 2, selected = false),
                    SourceFilterUi(SourceFilter.Only(Resolution.Hd), "720p", 1, selected = false),
                ),
            rows =
                persistentListOf(
                    row(
                        "a/0",
                        listOf("4K", "Dolby Vision", "Atmos"),
                        "78.9",
                        "The.Long.Shore.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.7.1.Atmos",
                        SourceStatus.Ready,
                        pick = true,
                    ),
                    row(
                        "a/1",
                        listOf("4K", "Dolby Vision", "Atmos"),
                        "26.4",
                        "The.Long.Shore.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265",
                        SourceStatus.Ready,
                    ),
                    row(
                        "a/2",
                        listOf("4K", "HDR10", "5.1"),
                        "21.7",
                        "The.Long.Shore.2024.2160p.BluRay.x265.10bit.HDR.DTS-HD.MA.5.1",
                        SourceStatus.Ready,
                    ),
                    row(
                        "a/3",
                        listOf("1080p", "Atmos"),
                        "9.8",
                        "The.Long.Shore.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264",
                        SourceStatus.Ready,
                        // A fake, flagged as the mocks flag it.
                        clip = SourceClip(episode = false, length = "2:00"),
                    ),
                    row(
                        "b/0",
                        listOf("1080p", "5.1"),
                        "14.2",
                        "The.Long.Shore.2024.1080p.BluRay.x264.DTS-HD.MA.5.1",
                        SourceStatus.NotCached,
                        via = "Torrentio",
                    ),
                    row(
                        "c/0",
                        listOf("720p"),
                        "2.1",
                        "The.Long.Shore.2024.720p.WEB-DL.x264.AAC",
                        SourceStatus.Unknown,
                        via = "Open Shelf",
                    ),
                ),
            notices = persistentListOf(),
            isSearching = false,
        )

    /**
     * The same film's sources on a connection that sustains about 25 Mb/s: what it carries first, and the releases that
     * need more say that they may stall.
     */
    val foundOnSlowConnection =
        SourcesContent.Found(
            found = 5,
            filters =
                persistentListOf(
                    SourceFilterUi(SourceFilter.All, "All", 5, selected = true),
                    SourceFilterUi(SourceFilter.Only(Resolution.Uhd), "4K", 3, selected = false),
                    SourceFilterUi(SourceFilter.Only(Resolution.FullHd), "1080p", 2, selected = false),
                ),
            rows =
                persistentListOf(
                    row(
                        "a/1",
                        listOf("4K", "Dolby Vision", "Atmos"),
                        "14.8",
                        "The.Long.Shore.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265",
                        SourceStatus.Ready,
                        pick = true,
                    ),
                    row(
                        "a/3",
                        listOf("1080p", "Atmos"),
                        "9.8",
                        "The.Long.Shore.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264",
                        SourceStatus.Ready,
                    ),
                    row(
                        "a/0",
                        listOf("4K", "Dolby Vision", "Atmos"),
                        "78.9",
                        "The.Long.Shore.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.7.1.Atmos",
                        SourceStatus.Ready,
                        stall = SourceStall(needsMbps = 68, givesMbps = 25),
                    ),
                    row(
                        "a/2",
                        listOf("4K", "HDR10", "5.1"),
                        "41.7",
                        "The.Long.Shore.2024.2160p.BluRay.x265.10bit.HDR.DTS-HD.MA.5.1",
                        SourceStatus.Ready,
                        stall = SourceStall(needsMbps = 36, givesMbps = 25),
                    ),
                    row(
                        "b/0",
                        listOf("1080p", "5.1"),
                        "14.2",
                        "The.Long.Shore.2024.1080p.BluRay.x264.DTS-HD.MA.5.1",
                        SourceStatus.NotCached,
                        via = "Torrentio",
                    ),
                ),
            notices = persistentListOf(),
            isSearching = false,
        )

    private fun row(
        key: String,
        badges: List<String>,
        size: String,
        name: String,
        status: SourceStatus,
        via: String = "TorBox",
        pick: Boolean = false,
        stall: SourceStall? = null,
        clip: SourceClip? = null,
    ) =
        SourceRowUi(
            key,
            badges.toImmutableList(),
            FileSize(size, "GB"),
            name,
            status,
            via,
            SourceCard.PlayPicks.takeIf { pick },
            stall,
            clip,
            // What Play picks says what it is in a line, as the title page shows it.
            pickLine = if (pick) persistentListOf("2160p", "Dolby Vision", "Atmos") else persistentListOf(),
            made = "REMUX".takeIf { pick },
        )

    val movie =
        DetailUiState.Loaded(
            title =
                TitleUi(
                    name = "The Long Shore",
                    kicker = "Movie",
                    logo = "$IMG/hero-light-logo.png",
                    logoIsDark = false,
                    art = "$IMG/hero-shore.jpg",
                    poster = "$IMG/shore.jpg",
                    rating = "8.4",
                    facts = persistentListOf("2024", "2 h 47 min", "Adventure"),
                ),
            badges = badges,
            play = PlayUi("tt9000", "Play", line = null, progress = null),
            onMyList = true,
            about =
                AboutUi(
                    overview =
                        "A lighthouse keeper's daughter returns to the island she left as a child, and " +
                            "finds the town keeping a secret about the night her father vanished. Facing the " +
                            "sea and the people who stayed, she must choose between the life she built and " +
                            "the truth the tide keeps bringing back.",
                    facts =
                        persistentListOf(
                            FactUi("Director", "Maren Holt"),
                            FactUi("Starring", "Ines Calder, Tomas Reyne, Ada Mbeki"),
                            FactUi("Writers", "Maren Holt, Jon Avery"),
                        ),
                ),
            episodes = null,
            cast = null,
            more = more,
            sources = SourcesUi("The Long Shore", found),
            starting = null,
            menu =
                persistentListOf(
                    TitleAction.WatchTrailer("aaaaaaaaaaa"),
                    TitleAction.MarkWatched(persistentListOf("tt9000")),
                ),
        )

    private val airDates = listOf("Jan 17", "Jan 24", "Jan 31", "Feb 7", "Feb 14", "Feb 21")
    private val aired = listOf("17 Jan 2025", "24 Jan 2025", "31 Jan 2025", "7 Feb 2025", "14 Feb 2025", "21 Feb 2025")

    private val episodeNames =
        listOf("Night Shift", "The Second Edition", "Who Is Calling?", "Deadline", "Off the Record", "Late Wire")

    private val episodes =
        episodeNames
            .mapIndexed { i, name ->
                EpisodeUi(
                    videoId = "tt9100:2:${i + 1}",
                    number = i + 1,
                    title = name,
                    still = "$IMG/still-desk-${i + 1}.jpg",
                    meta = "${airDates[i]} · 49 min",
                    overview = "The desk chases a story that will not stay still, and Mara finds a name she knows.",
                    progress =
                        when (i) {
                            0,
                            1 -> EpisodeProgress.Watched
                            2 -> EpisodeProgress.InProgress(.37f, "31 min left")
                            else -> EpisodeProgress.Unwatched
                        },
                    isOut = true,
                    aired = aired[i],
                )
            }
            .toImmutableList()

    val series =
        movie.copy(
            title =
                TitleUi(
                    name = "The Night Desk",
                    kicker = "Series",
                    logo = "$IMG/hero2-dark-logo.png",
                    logoIsDark = true,
                    art = "$IMG/hero-desk.jpg",
                    poster = "$IMG/desk.jpg",
                    rating = "8.6",
                    facts = persistentListOf("2022", "2 seasons", "Mystery"),
                ),
            play =
                PlayUi(
                    "tt9100:2:3",
                    "Resume",
                    line = "Who Is Calling? · 31 min left",
                    progress = .37f,
                    episode = "S2 · E3",
                ),
            about =
                AboutUi(
                    overview =
                        "Mara runs the overnight desk of a city paper whose stories have started to come true the " +
                            "morning after they are printed. When a colleague files one about her, the desk sets out " +
                            "to find who is writing tomorrow.",
                    facts =
                        persistentListOf(
                            FactUi("Starring", "Ines Calder, Tomas Reyne, Ada Mbeki"),
                            FactUi("Genres", "Drama, Mystery, Sci-Fi"),
                        ),
                ),
            episodes =
                EpisodesUi(
                    seasons = persistentListOf(SeasonUi(1, "Season 1", 8), SeasonUi(2, "Season 2", 6)),
                    season = 2,
                    episodes = episodes,
                ),
            cast = null,
            more = null,
            sources = SourcesUi("S2 · E3 · Who Is Calling?", found),
            menu =
                persistentListOf(
                    TitleAction.StartOver("tt9100:2:3"),
                    TitleAction.MarkWatched(persistentListOf("tt9100:2:3"), season = 2),
                    TitleAction.RemoveFromContinue("tt9100:2:3"),
                ),
        )

    /** The series page whose sources are those of episode [number] of the season shown, as [content] says. */
    fun episodeSources(number: Int, content: SourcesContent = found) =
        series.copy(sources = SourcesUi("S2 · E$number · ${episodeNames[number - 1]}", content, "tt9100:2:$number"))

    /** The film on a connection that can't carry its remux (see [foundOnSlowConnection]). */
    val slowConnection = movie.copy(sources = SourcesUi("The Long Shore", foundOnSlowConnection))

    /** The film part-watched, as the phone title mock shows it: Resume, how far in, and Start over after it. */
    val movieResuming =
        movie.copy(
            play = PlayUi("tt9000", "Resume", line = "1 h 12 min left", progress = .57f),
            menu =
                persistentListOf(
                    TitleAction.WatchTrailer("aaaaaaaaaaa"),
                    TitleAction.StartOver("tt9000"),
                    TitleAction.MarkWatched(persistentListOf("tt9000")),
                ),
        )

    /** Play looking for a release, past the eight seconds after which it says so. */
    val stillLooking = movie.copy(play = movie.play?.copy(status = PlayStatus.Finding(slow = true)))

    /**
     * A film whose logo the add-on names but cannot be loaded, as metahub answers many films' logos with a 404: its
     * name stands in the logo's place. A logo that cannot be loaded is not dark.
     */
    val missingLogo = movie.copy(title = movie.title.copy(logo = "$IMG/missing-logo.png", logoIsDark = false))

    /** Every add-on answered and none has it; what Play plays was known to carry no badges, so it keeps no row. */
    val nothingToPlay =
        movie.copy(
            badges = persistentListOf(),
            badgeRow = false,
            play = movie.play?.copy(status = PlayStatus.NothingToPlay),
            sources = SourcesUi("The Long Shore", SourcesContent.NoneFound(persistentListOf())),
        )

    /** The picture of the card that opened the page, which stands in until the title has come. */
    const val COVER = "$IMG/hero-shore.jpg"
}
