package codes.afk.velvet.feature.player.preview

import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.core.ui.sources.PLAYING_KEY
import codes.afk.velvet.core.ui.sources.SourceCard
import codes.afk.velvet.core.ui.sources.SourceClip
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceFilterUi
import codes.afk.velvet.core.ui.sources.SourceRowUi
import codes.afk.velvet.core.ui.sources.SourceStall
import codes.afk.velvet.core.ui.sources.SourceStatus
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.SourcesUi
import codes.afk.velvet.feature.player.PlayerPanel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The player's sources with the approved mock's words: the one playing, a fake one, and one not cached. */
internal object SourcesSamples {
    private const val SUBJECT = "Who Is Alive?"
    private const val FOUND = 6
    private const val UHD = 3
    private const val FULL_HD = 2
    private const val NEEDS = 68
    private const val GIVES = 25

    private val playing =
        row(PLAYING_KEY, "Severance.S02E03.2160p.ATVP.WEB-DL.DV.HDR.DDP5.1", "14.2", "4K", "Dolby Vision", "Atmos")
            .copy(card = SourceCard.PlayingNow)

    private val others =
        listOf(
            row("a/2", "Severance.S02E03.2160p.WEB.HDR.DDP5.1.x265", "9.8", "4K", "HDR10", "5.1"),
            row("a/3", "Severance.S02E03.1080p.ATVP.WEB-DL.DDP5.1.H.264", "4.1", "1080p", "5.1"),
            row("a/4", "Severance.S02E03.2160p.WEB-DL.DV.HDR.DDP5.1", "16.0", "4K", "Dolby Vision", "Atmos")
                .copy(clip = SourceClip(episode = true, "0:30")),
            row("a/5", "Severance.S02E03.1080p.BluRay.REMUX.TrueHD", "11.6", "1080p", "Atmos")
                .copy(status = SourceStatus.NotCached, stall = SourceStall(NEEDS, GIVES)),
            row("b/0", "Severance.S02E03.720p.WEB.x264", "1.2", "720p", "5.1")
                .copy(status = SourceStatus.Unknown, via = "Torrentio"),
        )

    private fun row(key: String, name: String, size: String, vararg badges: String) =
        SourceRowUi(
            key,
            badges.toList().toImmutableList(),
            FileSize(size, "GB"),
            name,
            SourceStatus.Ready,
            "TorBox",
        )

    private val found =
        SourcesContent.Found(
            found = FOUND,
            filters =
                persistentListOf(
                    SourceFilterUi(SourceFilter.All, "All", FOUND, selected = true),
                    SourceFilterUi(SourceFilter.Only(Resolution.Uhd), "4K", UHD, selected = false),
                    SourceFilterUi(SourceFilter.Only(Resolution.FullHd), "1080p", FULL_HD, selected = false),
                    SourceFilterUi(SourceFilter.Only(Resolution.Hd), "720p", 1, selected = false),
                ),
            rows = (listOf(playing) + others).toImmutableList(),
            notices = persistentListOf("No answer from Comet"),
            isSearching = false,
        )

    val phone = PhoneSamples.playing.copy(panel = PlayerPanel.Sources, sources = SourcesUi(SUBJECT, found))
    val phoneLooking = phone.copy(sources = SourcesUi(SUBJECT, SourcesContent.Searching))
    val phoneNone = phone.copy(sources = SourcesUi(SUBJECT, SourcesContent.NoneFound(persistentListOf())))

    /** Opened from "About this release", so with the way back to it. */
    val phoneFromAbout = phone.copy(panelFrom = PlayerPanel.About)

    /** Over a release that failed, or plays without sound: their cards step away while the panel is up. */
    val phoneFailed = PhoneSamples.failed.copy(panel = PlayerPanel.Sources, sources = phone.sources)
    val phoneNoSound = PhoneSamples.noSound.copy(panel = PlayerPanel.Sources, sources = phone.sources)

    val tv = PlayerSamples.playing.copy(panel = PlayerPanel.Sources, sources = SourcesUi("Lost & Found", found))
    val tvLooking = tv.copy(sources = SourcesUi("Lost & Found", SourcesContent.Searching))
    val tvNone = tv.copy(sources = SourcesUi("Lost & Found", SourcesContent.Failed(persistentListOf())))
}
