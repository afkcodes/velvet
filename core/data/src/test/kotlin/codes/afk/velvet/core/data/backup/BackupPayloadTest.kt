package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.TmdbToken
import codes.afk.velvet.core.model.WatchlistItem
import codes.afk.velvet.core.testing.addonUrl
import codes.afk.velvet.core.testing.watchProgress
import codes.afk.velvet.core.testing.watchedTitle
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every part of a backup set away from its default, so a part the payload forgets fails the round trip. */
internal val everyPart: BackupData =
    BackupData(
        addons =
            listOf(
                InstalledAddon(addonUrl("aio"), isAiostreams = true),
                InstalledAddon(addonUrl("cinemeta"), isAiostreams = false, isEnabled = false),
            ),
        preferences =
            AppPreferences(
                PlaybackPreferences(
                    quality = PreferredQuality.Uhd,
                    audioLanguage = "ja",
                    subtitleLanguage = "en",
                    subtitles = SubtitleMode.Off,
                    matchFrameRate = false,
                    askBeforeResuming = false,
                    findIntroTimings = false,
                    stepDown = StepDownMode.Never,
                    storageBuffer = StorageBufferSize.One,
                    parallelDownloading = ParallelDownloading.Off,
                ),
                Appearance(PaperChoice.Charcoal, AccentChoice.Violet),
                SubtitleStyle(
                    size = SubtitleSize.Huge,
                    color = SubtitleColor.Cyan,
                    edge = SubtitleEdge.Box,
                    boxDarkness = BoxDarkness.Dark,
                    height = SubtitleHeight.Raised,
                    keepClearOfControls = false,
                ),
            ),
        playerChoices =
            PlayerChoices(
                audioDelayMs = -80,
                titles =
                    mapOf(
                        "tt9" to TitleChoices(PictureFit.Crop239, 250),
                        "tt7" to TitleChoices(audioLanguage = "hin", subtitles = PickedSubtitles.InLanguage("eng")),
                        "tt8" to TitleChoices(audioLanguage = "jpn", subtitles = PickedSubtitles.Off),
                    ),
                nightMode = true,
                dialogueBoost = true,
                releases =
                    mapOf(
                        "tt9:1:2" to PlayedRelease("a1b2", "aio|remux", "Severance.S01E02.mkv", "Severance S01E02", 9),
                        "tt2" to PlayedRelease("c3d4", null, null, "Dune.2021.2160p.BluRay", 78_900_000_000),
                    ),
            ),
        recentSearches = listOf("severance", "dune"),
        watchlist =
            listOf(
                WatchlistItem(ContentType.Series, "tt9", "Severance", null, Instant.parse("2026-11-20T08:00:00Z")),
                WatchlistItem(ContentType.Movie, "tt2", "Dune", "https://img.example.net/tt2.jpg", Instant.EPOCH),
            ),
        progress =
            listOf(
                watchProgress("tt9:2:3", title = watchedTitle("tt9", ContentType.Series)),
                watchProgress("tt2"),
            ),
        addonHealth =
            mapOf(
                AddonKey.of(addonUrl("aio")) to
                    listOf(AddonCall(Instant.parse("2026-11-21T09:00:00Z"), answered = true, 420.milliseconds))
            ),
        tmdb = BackedUpTmdb(TmdbToken.parse("made.upTmdb.token")),
    )

class BackupPayloadTest {
    private val created = Instant.parse("2026-11-24T16:40:00Z")

    private fun decode(json: String) = decodePayload(json.encodeToByteArray())

    private fun Outcome<BackupData>.fault(): BackupFault? =
        ((this as? Outcome.Failure)?.error as? DomainError.Backup)?.fault

    @Test
    fun `every part comes back as it went in, the add-ons in their order`() {
        assertEquals(Outcome.Success(everyPart), decodePayload(encodePayload(everyPart, created)))
    }

    @Test
    fun `the releases Resume plays again come back in their order, the latest last, and never as links`() {
        val json = encodePayload(everyPart, created)
        val back = (decodePayload(json) as Outcome.Success).value.playerChoices.releases

        assertEquals(listOf("tt9:1:2", "tt2"), back.keys.toList())
        assertFalse("https://" in json.decodeToString().substringAfter("\"releases\"").substringBefore("]"))
    }

    @Test
    fun `the payload says what it is, its version and when it was made, and holds the links`() {
        val json = encodePayload(everyPart, created).decodeToString()

        assertTrue(
            json.startsWith("""{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z","data":{""")
        )
        assertTrue(json.contains("https://aio.example.net/fake-config/manifest.json"))
    }

    @Test
    fun `a payload of a later version was made by a newer Velvet`() {
        assertEquals(
            BackupFault.Newer,
            decode("""{"format":"velvet-backup","version":2,"created":"x","data":{}}""").fault(),
        )
    }

    @Test
    fun `JSON that is not a backup's, or not JSON, is damaged`() {
        assertEquals(BackupFault.Damaged, decode("""{"format":"other","version":1}""").fault())
        assertEquals(BackupFault.Damaged, decode("""{"format":"velvet-backup","version":0,"data":{}}""").fault())
        assertEquals(BackupFault.Damaged, decode("""[1,2]""").fault())
        assertEquals(BackupFault.Damaged, decode("""{"format":"velvet-""").fault())
    }

    @Test
    fun `a part that does not read makes the whole backup damaged`() {
        val head = """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z","data":"""
        assertEquals(BackupFault.Damaged, decode("""$head{"addons":[{"url":"not a link"}]}}""").fault())
        assertEquals(BackupFault.Damaged, decode("""$head{"recentSearches":"dune"}}""").fault())
        assertEquals(BackupFault.Damaged, decode(head.replace("2026-11-24T16:40:00Z", "yesterday") + "{}}").fault())
    }

    @Test
    fun `a backup made before the subtitle style restores everything else and the default style`() {
        val json =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"quality":"Uhd","focusStyle":"Loupe"}}}"""

        val preferences = (decode(json) as Outcome.Success).value.preferences

        assertEquals(SubtitleStyle(), preferences.subtitleStyle)
        assertEquals(PreferredQuality.Uhd, preferences.playback.quality)
    }

    @Test
    fun `a backup made before Hanji, with the retired focus style, restores everything else as Ink and Scarlet`() {
        val before =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"quality":"Uhd","askBeforeResuming":false,"focusStyle":"Loupe"}}}"""

        val preferences = (decode(before) as Outcome.Success).value.preferences

        assertEquals(Appearance(PaperChoice.Ink, AccentChoice.Scarlet), preferences.appearance)
        assertEquals(PreferredQuality.Uhd, preferences.playback.quality)
        assertFalse(preferences.playback.askBeforeResuming)
    }

    @Test
    fun `the paper and accent are in the payload, and the retired focus style is not`() {
        val json = encodePayload(everyPart, created).decodeToString()

        assertTrue(json.contains(""""paper":"Charcoal","accent":"Violet""""))
        assertFalse(json.contains("focusStyle"))
    }

    @Test
    fun `a paper or accent a later Velvet added takes its default, and the other is kept`() {
        val unknownPaper =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"paper":"Sepia","accent":"Teal"}}}"""
        val unknownAccent =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"paper":"Charcoal","accent":"Chartreuse"}}}"""

        assertEquals(
            Appearance(accent = AccentChoice.Teal),
            (decode(unknownPaper) as Outcome.Success).value.preferences.appearance,
        )
        assertEquals(
            Appearance(paper = PaperChoice.Charcoal),
            (decode(unknownAccent) as Outcome.Success).value.preferences.appearance,
        )
    }

    @Test
    fun `a backup made on the light paper, removed on 2026-12-08, restores Ink and keeps the accent`() {
        val onPaper =
            """{"format":"velvet-backup","version":1,"created":"2026-12-01T16:40:00Z",
               "data":{"preferences":{"paper":"Paper","accent":"Azure"}}}"""

        assertEquals(
            Appearance(PaperChoice.Ink, AccentChoice.Azure),
            (decode(onPaper) as Outcome.Success).value.preferences.appearance,
        )
    }

    @Test
    fun `a backup made before intro timings restores them on, and one with them off keeps them off`() {
        val before =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"quality":"Uhd"}}}"""
        val off =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"findIntroTimings":false}}}"""

        assertTrue((decode(before) as Outcome.Success).value.preferences.playback.findIntroTimings)
        assertFalse((decode(off) as Outcome.Success).value.preferences.playback.findIntroTimings)
        assertTrue(encodePayload(everyPart, created).decodeToString().contains(""""findIntroTimings":false"""))
    }

    @Test
    fun `a backup made before the step-down choice restores switching automatically`() {
        val before =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"quality":"Uhd"}}}"""

        val playback = (decode(before) as Outcome.Success).value.preferences.playback

        assertEquals(StepDownMode.Automatic, playback.stepDown)
        assertTrue(encodePayload(everyPart, created).decodeToString().contains(""""stepDown":"Never""""))
    }

    @Test
    fun `a backup made before the storage buffer restores 2 GB`() {
        val before =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"quality":"Uhd"}}}"""

        assertEquals(
            StorageBufferSize.Two,
            (decode(before) as Outcome.Success).value.preferences.playback.storageBuffer,
        )
    }

    @Test
    fun `a backup made before parallel downloading restores it as automatic`() {
        val before =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"quality":"Uhd","storageBuffer":"Four"}}}"""

        assertEquals(
            ParallelDownloading.Automatic,
            (decode(before) as Outcome.Success).value.preferences.playback.parallelDownloading,
        )
    }

    @Test
    fun `a backup made before night mode and the languages restores them as nothing set`() {
        val before =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"playerChoices":{"audioDelayMs":40,"titles":{"tt9":{"fit":"Fill","subtitleDelayMs":120}}}}}"""

        assertEquals(
            PlayerChoices(audioDelayMs = 40, titles = mapOf("tt9" to TitleChoices(PictureFit.Fill, 120))),
            (decode(before) as Outcome.Success).value.playerChoices,
        )
    }

    @Test
    fun `the TMDB token is in the payload, and prints nothing`() {
        assertTrue(
            encodePayload(everyPart, created).decodeToString().contains(""""tmdb":{"token":"made.upTmdb.token"}""")
        )
        assertFalse("upTmdb" in everyPart.toString())
        assertFalse("upTmdb" in everyPart.toJson().toString())
    }

    @Test
    fun `a backup made before the TMDB token says nothing of it, and one made without a token says so`() {
        val before = """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z","data":{}}"""
        val without = encodePayload(everyPart.copy(tmdb = BackedUpTmdb(null)), created)

        assertNull((decode(before) as Outcome.Success).value.tmdb)
        assertEquals(BackedUpTmdb(null), (decodePayload(without) as Outcome.Success).value.tmdb)
    }

    @Test
    fun `a TMDB token that is not one is a damaged backup`() {
        val damaged =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"tmdb":{"token":"half a tok"}}}"""

        assertEquals(BackupFault.Damaged, decode(damaged).fault())
    }

    @Test
    fun `a subtitle choice a later Velvet added takes its default, and the rest of the style is kept`() {
        val json =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z",
               "data":{"preferences":{"subtitleStyle":{"size":"Giant","edge":"Outline","keepClearOfControls":false}}}}"""

        val style = (decode(json) as Outcome.Success).value.preferences.subtitleStyle

        assertEquals(SubtitleStyle(edge = SubtitleEdge.Outline, keepClearOfControls = false), style)
    }

    @Test
    fun `within a version, what a later Velvet added is skipped and what it left out takes its default`() {
        val json =
            """{"format":"velvet-backup","version":1,"created":"2026-11-24T16:40:00Z","later":true,
               "data":{"preferences":{"quality":"Uhd","subtitleStyle":{"size":"Large"},"focusStyle":"Hologram"},
               "addons":[{"url":"https://aio.example.net/fake-config/manifest.json","colour":"red"}]}}"""

        val data = (decode(json) as Outcome.Success).value

        assertEquals(PreferredQuality.Uhd, data.preferences.playback.quality)
        assertEquals(Appearance(), data.preferences.appearance)
        assertEquals(listOf(InstalledAddon(addonUrl("aio"), isAiostreams = false)), data.addons)
        assertEquals(PlayerChoices(), data.playerChoices)
        assertFalse(data.addons.single().toString().contains("aio"))
    }
}
