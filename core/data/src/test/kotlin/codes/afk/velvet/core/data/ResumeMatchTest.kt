package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.VideoCodec
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.stream
import org.junit.Assert.assertEquals
import org.junit.Test

/** What a Resume finds of the release its video last played on, among the add-ons' answers. */
class ResumeMatchTest {
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val other = addon("Other")
    private val device = FakePlaybackCapabilities()

    // The owner's case: a remux chosen in Sources, where Play ranks a WEB-DL first.
    private val webDl =
        stream(
            "[TB+] Dune.2021.2160p.WEB-DL.DDP5.1.Atmos.DV.HDR10.H.265-FLUX",
            url = "https://cdn.example.net/w.mkv",
            bingeGroup = "aio|web",
            filename = "Dune.2021.2160p.WEB-DL.DDP5.1.Atmos.DV.HDR10.H.265-FLUX.mkv",
        )
    private val remux =
        stream(
            "[TB+] Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos-GRP",
            url = "https://cdn.example.net/r.mkv",
            bingeGroup = "aio|remux",
            filename = "Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos-GRP.mkv",
        )
    private val download =
        stream(
            "[RD download] Dune.2021.2160p.UHD.BluRay.REMUX.HEVC-GRP",
            url = "https://cdn.example.net/d.mkv",
            bingeGroup = "aio|download",
            filename = "Dune.2021.2160p.UHD.BluRay.REMUX.HEVC-GRP.mkv",
        )

    private fun Stream.from(addon: Addon, position: Int = 0) = releaseOf(addon, position, this, null)

    private fun results(vararg answers: Pair<Addon, List<Stream>>, pending: List<Addon> = emptyList()) =
        StreamResults(
            AddonResponses(answers.map { (addon, found) -> AddonResponse(addon, Outcome.Success(found)) }, pending),
            SearchDetails.NotConfigured,
        )

    @Test
    fun `the release it last played on is found though Play ranks another first`() {
        val ranked = listOf(webDl.from(aio, 0), remux.from(aio, 1))
        val played = playedReleaseOf(remux.from(aio, 1))

        assertEquals(
            ResumeMatch.Found(ranked[1]),
            resumeMatchOf(played, results(aio to listOf(webDl, remux)), ranked, device),
        )
    }

    @Test
    fun `its add-on answered without it, so it is gone and Play's pick stands`() {
        val played = playedReleaseOf(remux.from(aio, 1))

        assertEquals(
            ResumeMatch.Instead(NotResumed.Gone),
            resumeMatchOf(played, results(aio to listOf(webDl)), listOf(webDl.from(aio)), device),
        )
    }

    @Test
    fun `while its add-on hasn't answered it waits, and once all have without it, it is gone`() {
        val played = playedReleaseOf(remux.from(other))
        val ranked = listOf(webDl.from(aio))

        assertEquals(
            ResumeMatch.Waiting,
            resumeMatchOf(played, results(aio to listOf(webDl), pending = listOf(other)), ranked, device),
        )
        assertEquals(ResumeMatch.Waiting, resumeMatchOf(played, null, emptyList(), device))
        assertEquals(
            ResumeMatch.Instead(NotResumed.Gone),
            resumeMatchOf(played, results(aio to listOf(webDl), other to emptyList()), ranked, device),
        )
    }

    @Test
    fun `a release this device can't play is not resumed`() {
        val noHevc =
            FakePlaybackCapabilities(maxHeight = mapOf(VideoCodec.Hevc to 0), screen = DynamicRange.entries.toSet())
        val ranked = listOf(remux.from(aio))

        assertEquals(
            ResumeMatch.Instead(NotResumed.WontPlay),
            resumeMatchOf(playedReleaseOf(ranked[0]), results(aio to listOf(remux)), ranked, noHevc),
        )
    }

    @Test
    fun `a release its debrid service would have to download is not resumed`() {
        val ranked = listOf(webDl.from(aio, 0), download.from(aio, 1))

        assertEquals(
            ResumeMatch.Instead(NotResumed.NeedsDownload),
            resumeMatchOf(playedReleaseOf(ranked[1]), results(aio to listOf(webDl, download)), ranked, device),
        )
    }

    @Test
    fun `with nothing remembered Play's pick stands`() {
        assertEquals(
            ResumeMatch.Instead(NotResumed.NothingRemembered),
            resumeMatchOf(null, results(aio to listOf(webDl)), listOf(webDl.from(aio)), device),
        )
    }
}
