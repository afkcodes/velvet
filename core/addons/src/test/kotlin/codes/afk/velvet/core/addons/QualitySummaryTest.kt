package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** How the releases of one video become the best it is offered in. Names and links are invented. */
class QualitySummaryTest {
    private val aiostreams = addon("aiostreams", isAiostreams = true)
    private val torrentio = addon("torrentio")
    private val comet = addon("comet")
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun release(
        name: String?,
        description: String? = null,
        filename: String? = null,
        source: StreamSource = StreamSource.Url("https://cdn.example.net/fake-token/${name.hashCode()}.mkv"),
    ) = Stream(source, name, description, emptyList(), hints.copy(filename = filename))

    private fun answer(addon: Addon, vararg streams: Stream) = AddonResponse(addon, Outcome.Success(streams.toList()))

    private fun details(
        source: StreamSource?,
        resolution: String? = null,
        visualTags: List<String> = emptyList(),
        audioTags: List<String> = emptyList(),
        filename: String? = null,
    ) =
        SearchResult(
            source = source,
            filename = filename,
            bingeGroup = null,
            resolution = resolution,
            quality = null,
            encode = null,
            visualTags = visualTags,
            audioTags = audioTags,
            releaseGroup = null,
            sizeBytes = null,
            bitrate = null,
            seeders = null,
            service = null,
            cached = null,
            indexer = null,
        )

    private fun summary(
        vararg answers: AddonResponse<List<Stream>>,
        details: List<SearchResult> = emptyList(),
        captions: Boolean = false,
        device: PlaybackCapabilities = PlaysEverything,
    ) = summarizeQuality(answers.toList(), details, captions, device)

    private fun quality(resolution: Resolution?, range: DynamicRange?, audio: AudioFormat?, captions: Boolean = false) =
        QualitySummary(resolution, range, audio, captions)

    @Test
    fun `each part is the best any release offers, on its own`() {
        val result =
            summary(
                answer(torrentio, release("Torrentio\n4k | HDR", "Dune.Part.Two.2024.2160p.WEB-DL.HDR10.DDP5.1.mkv")),
                answer(comet, release("[TB⚡] Comet 1080p", "Dune.Part.Two.2024.1080p.BluRay.DV.TrueHD.7.1-GRP")),
            )

        assertEquals(quality(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Surround71), result)
    }

    @Test
    fun `what the add-ons say in their own styles`() {
        val torrentioStyle =
            release(
                "[RD+] Torrentio\n4k DV | HDR",
                "Dune.Part.Two.2024.2160p.WEB-DL.DV.HDR.mkv\n👤 214 💾 24.6 GB ⚙️ ThePirateBay",
            )
        val cometStyle =
            release(
                "[TB⚡] Comet 1080p",
                "Dune Part Two 2024 1080p WEB-DL DDP5 1 Atmos H 264-FLUX\n💿 WEB-DL | H.264 | DDP | Atmos\n💾 9.1 GB",
            )

        val result = summary(answer(torrentio, torrentioStyle), answer(comet, cometStyle))

        assertEquals(quality(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos), result)
    }

    @Test
    fun `AIOStreams' Search API describes its releases where the text says nothing`() {
        val link = StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-aaaa/Dune.mkv")
        val stream = release("[TB+] AIOStreams", source = link)
        val known = details(link, "2160p", listOf("DV", "HDR10"), listOf("TrueHD", "Atmos"))

        val result = summary(answer(aiostreams, stream), details = listOf(known))

        assertEquals(quality(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos), result)
    }

    @Test
    fun `a part the Search API names wins over the text, and a part it leaves out comes from the text`() {
        val link = StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-bbbb/Movie.mkv")
        val stream = release("[TB+] AIOStreams 4K", "Movie.2160p.WEB-DL.DV.DDP5.1.H.265", source = link)
        val known = details(link, resolution = "Unknown", visualTags = listOf("HDR10+"), audioTags = listOf("DD+"))

        val result = summary(answer(aiostreams, stream), details = listOf(known))

        assertEquals(quality(Resolution.Uhd, DynamicRange.Hdr10Plus, AudioFormat.Surround51), result)
    }

    @Test
    fun `a bare HDR tag from the Search API is HDR10`() {
        val link = StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-cccc/Movie.mkv")
        val known = details(link, "2160p", visualTags = listOf("HDR"))

        val result = summary(answer(aiostreams, release("[TB+] AIOStreams", source = link)), details = listOf(known))

        assertEquals(DynamicRange.Hdr10, result?.dynamicRange)
    }

    @Test
    fun `AIOStreams' 2160p does not hide a release that says it is 8K, as it rounds 4320p down to 2160p`() {
        val link = StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-eeee/Obsession.mkv")
        val upscale =
            release("[RD+] AIOStreams 4K", "Obsession (2025) 4320p HDR Ai Upscale 7.1 Atmos -Mesc", source = link)
        val known = details(link, "2160p", listOf("HDR"))

        assertEquals(Resolution.EightK, summary(answer(aiostreams, upscale), details = listOf(known))?.resolution)
        assertEquals(Resolution.EightK, resolutionOf(upscale, known))
    }

    @Test
    fun `a file name's 4320p wins over a formatted name's 2160p, with or without AIOStreams' 2160p`() {
        val link = StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-ffff/Obsession.mkv")
        val upscale =
            release(
                "[RD+] AIOStreams 2160p",
                "HDR | Atmos",
                filename = "Obsession (2025) 4320p HDR Ai Upscale -Mesc.mkv",
                source = link,
            )
        val known = details(link, "2160p", listOf("HDR"))

        assertEquals(Resolution.EightK, resolutionOf(upscale, null))
        assertEquals(Resolution.EightK, resolutionOf(upscale, known))
        assertEquals(Resolution.EightK, summary(answer(aiostreams, upscale), details = listOf(known))?.resolution)
    }

    // Obsession (tt37287335) as Torrentio names it: an 8K AI upscale that names no codec, and 4K releases.
    private val upscale8k =
        release(
            "Torrentio\n4320p HDR",
            "Obsession (2025) 4320p HDR Ai Upscale 7.1 Atmos + 5.1 Multidub/Sub MKV -Mesc",
            "Obsession (2025) 4320p HDR Ai Upscale -Mesc.mkv",
        )
    private val remux4k =
        release(
            "Torrentio\n4k DV | HDR",
            "Obsession.2025.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi.TrueH…",
            "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi[Ben The Men].mkv",
        )
    private val web4k = release("Torrentio\n4k HDR", "Obsession.2025.HDR.2160p.WEB.h265-TRB")

    @Test
    fun `a release that won't play here is left out, one that plays reduced still counts`() {
        // On the phone the 8K upscale doesn't decode, and the Dolby Vision 7 remux plays as its HDR10 base layer.
        val result = summary(answer(torrentio, upscale8k, remux4k, web4k), device = Phone)

        assertEquals(quality(Resolution.Uhd, DynamicRange.DolbyVision, null), result)
    }

    @Test
    fun `on a device that decodes 8K the upscale counts`() {
        val result = summary(answer(torrentio, upscale8k, remux4k, web4k), device = PlaysEverything)

        assertEquals(quality(Resolution.EightK, DynamicRange.DolbyVision, AudioFormat.Atmos), result)
    }

    @Test
    fun `a video whose only release won't play here is summed up with nothing in it`() {
        val result = summary(answer(torrentio, upscale8k), captions = true, device = Phone)

        assertEquals(quality(null, null, null, captions = true), result)
    }

    @Test
    fun `details are matched by file name when the links differ`() {
        val stream = release("[TB+] AIOStreams", filename = "Movie.2024.mkv")
        val known = details(StreamSource.Url("https://aio.example.net/other"), "1080p", filename = "Movie.2024.mkv")

        assertEquals(Resolution.FullHd, summary(answer(aiostreams, stream), details = listOf(known))?.resolution)
    }

    @Test
    fun `other add-ons' releases are not described by AIOStreams' details`() {
        val link = StreamSource.Url("https://cdn.example.net/fake-token/same.mkv")
        val known = details(link, "2160p", listOf("DV"), listOf("Atmos"))

        val result = summary(answer(torrentio, release("Torrentio", source = link)), details = listOf(known))

        assertEquals(quality(null, null, null), result)
    }

    @Test
    fun `details join their release by its link first, then by its file name`() {
        val link = StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-dddd/a.mkv")
        val byLink = details(link, "2160p")
        val byName = details(null, "1080p", filename = "A.mkv")
        val named = release("A", filename = "A.mkv", source = link)

        assertSame(byLink, listOf(byName, byLink).detailsOf(named))
        assertSame(byName, listOf(byName).detailsOf(named))
        assertNull(listOf(byName).detailsOf(release("B")))
    }

    @Test
    fun `only releases the player can open count`() {
        val torrent = release("4k DV Atmos", source = StreamSource.Torrent("a".repeat(40), null, emptyList()))
        val external = release("4K HDR10+ 7.1", source = StreamSource.External("https://www.example.org/watch"))
        val trailer = release("2160p DV", source = StreamSource.YouTube("Way9Dexny3w"))

        val result = summary(answer(aiostreams, torrent, external, trailer, release("Movie.1080p.WEB-DL.mkv")))

        assertEquals(quality(Resolution.FullHd, null, null), result)
    }

    @Test
    fun `nothing playable is no summary at all`() {
        val torrent = release("4k DV", source = StreamSource.Torrent("b".repeat(40), null, emptyList()))

        assertNull(summary())
        assertNull(summary(answer(aiostreams, torrent), answer(torrentio)))
        assertNull(summary(AddonResponse(torrentio, Outcome.Failure(DomainError.Timeout))))
    }

    @Test
    fun `an add-on that failed does not hide what the others offer`() {
        val result =
            summary(AddonResponse(torrentio, Outcome.Failure(DomainError.Network)), answer(comet, release("1080p")))

        assertEquals(Resolution.FullHd, result?.resolution)
    }

    @Test
    fun `releases that name nothing still make a summary, with nothing in it`() {
        assertEquals(quality(null, null, null), summary(answer(torrentio, release("Some stream"))))
    }

    @Test
    fun `720p is known as 720p, not dropped`() {
        assertEquals(Resolution.Hd, summary(answer(torrentio, release("Movie.720p.WEB.x264")))?.resolution)
    }

    @Test
    fun `captions are what the caller found`() {
        assertEquals(true, summary(answer(torrentio, release("1080p")), captions = true)?.captions)
        assertEquals(false, summary(answer(torrentio, release("1080p")), captions = false)?.captions)
    }
}
