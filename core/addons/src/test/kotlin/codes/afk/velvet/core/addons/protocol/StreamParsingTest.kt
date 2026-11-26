package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.addons.fixture
import codes.afk.velvet.core.model.ClearKeyInfo
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.network.velvetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamParsingTest {
    private fun streams(name: String) =
        velvetJson.decodeFromString(StreamsResponseDto.serializer(), fixture(name)).toModel()

    @Test
    fun `reads a playable url stream with every hint`() {
        val stream = streams("aiostreams-streams.json").first()

        assertEquals(
            StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-aaaa/Dune.Part.Two.2160p.mkv"),
            stream.source,
        )
        assertEquals("[TB+] AIOStreams 4K", stream.name)
        assertEquals(
            StreamHints(
                bingeGroup = "aiostreams|torbox|2160p|remux|GRP",
                filename = "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD.Atmos.7.1-GRP.mkv",
                videoSize = 84_183_982_080,
                videoHash = "8465d5a8c8b3d6d0",
                requestHeaders = mapOf("User-Agent" to "Velvet-Test", "Referer" to "https://aio.example.net/"),
                responseHeaders = mapOf("Content-Type" to "video/x-matroska"),
                countryWhitelist = listOf("us", "gb"),
            ),
            stream.hints,
        )
        assertEquals(
            listOf(Subtitle("s1", "https://subs.example.org/dune-eng.srt", "eng")),
            stream.subtitles,
        )
    }

    @Test
    fun `a stream without hints has empty ones`() {
        val stream = streams("aiostreams-streams.json")[1]

        assertEquals(
            StreamHints(
                bingeGroup = "aiostreams|torbox|1080p|web|GRP",
                filename = null,
                videoSize = 9_126_805_504,
                videoHash = null,
                requestHeaders = emptyMap(),
                responseHeaders = emptyMap(),
                countryWhitelist = emptyList(),
            ),
            stream.hints,
        )
        assertEquals(emptyList<Subtitle>(), stream.subtitles)
    }

    @Test
    fun `reads a torrent with its file index and sources, and the older title field as description`() {
        val torrent = streams("aiostreams-streams.json")[2]

        assertEquals(
            StreamSource.Torrent(
                infoHash = "0123456789abcdef0123456789abcdef01234567",
                fileIndex = 2,
                sources =
                    listOf(
                        "tracker:udp://tracker.example.org:1337/announce",
                        "dht:0123456789abcdef0123456789abcdef01234567",
                    ),
            ),
            torrent.source,
        )
        assertEquals("Dune.Part.Two.2024.1080p.BluRay.x265-GRP\n👤 120", torrent.description)
    }

    @Test
    fun `reads external and youtube sources and drops an entry that has no source`() {
        val all = streams("aiostreams-streams.json")

        assertEquals(5, all.size)
        assertEquals(StreamSource.External("https://www.example.org/watch/dune-part-two"), all[3].source)
        assertEquals(StreamSource.YouTube("Way9Dexny3w"), all[4].source)
    }

    @Test
    fun `reads Torrentio style streams`() {
        val all = streams("torrentio-streams.json")

        assertEquals(3, all.size)
        assertEquals(StreamSource.Torrent("a".repeat(40), 0, emptyList()), all[0].source)
        assertEquals("torrentio|4k|dv", all[0].hints.bingeGroup)
        assertEquals(StreamSource.Torrent("b".repeat(40), null, emptyList()), all[1].source)
        assertEquals(
            StreamSource.Url("https://torrentio.example.org/resolve/realdebrid/fake-key-cccc/bbbbbbbb/null/0/Dune.mkv"),
            all[2].source,
        )
    }

    @Test
    fun `reads subtitles and tolerates one without a language`() {
        val subtitles =
            velvetJson.decodeFromString(SubtitlesResponseDto.serializer(), fixture("subtitles.json")).toModel()

        assertEquals(
            listOf(
                Subtitle("1001", "https://subs.example.org/1001.srt", "eng"),
                Subtitle("1002", "https://subs.example.org/1002.srt", "spa"),
                Subtitle("1003", "https://subs.example.org/1003.srt", "und"),
            ),
            subtitles,
        )
    }

    @Test
    fun `reads ClearKey credentials from behaviorHints`() {
        val stream = streams("clearkey-stream.json").first()

        assertEquals(
            ClearKeyInfo(
                keyId = "00112233445566778899aabbccddeeff",
                key = "ffeeddccbbaa99887766554433221100",
            ),
            stream.hints.clearKey,
        )
    }

    @Test
    fun `a ClearKey with blank key id is dropped`() {
        val stream = streams("clearkey-stream.json")[1]
        assertNull(stream.hints.clearKey)
    }

    @Test
    fun `a ClearKey with a missing key is dropped`() {
        val stream = streams("clearkey-stream.json")[2]
        assertNull(stream.hints.clearKey)
    }

    @Test
    fun `a ClearKey that is not 16 bytes of hex is dropped, so it never reaches the player`() {
        val streams = streams("clearkey-stream.json")
        assertNull(streams[3].hints.clearKey)
        assertNull(streams[4].hints.clearKey)
    }

    @Test
    fun `a ClearKey key id written as a UUID is read as its 32 hex digits`() {
        assertEquals(
            ClearKeyInfo(keyId = "00112233445566778899aabbccddeeff", key = "ffeeddccbbaa99887766554433221100"),
            streams("clearkey-stream.json")[5].hints.clearKey,
        )
    }

    @Test
    fun `an empty or missing stream list is empty`() {
        assertEquals(
            emptyList<Any>(),
            velvetJson.decodeFromString(StreamsResponseDto.serializer(), """{"streams":[]}""").toModel(),
        )
        assertEquals(
            emptyList<Any>(),
            velvetJson.decodeFromString(StreamsResponseDto.serializer(), "{}").toModel(),
        )
    }
}
