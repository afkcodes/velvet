package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.BoxDarkness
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
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlainStoresTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0

    @After fun tearDown() = scope.cancel()

    private fun file(name: String): File = File(folder.root, name)

    private fun preferences(name: String = "p.json") = preferencesStore({ file(name) }, scope) { resets++ }

    private fun searches(name: String = "s.json") = recentSearchesStore({ file(name) }, scope) { resets++ }

    @Test
    fun `a new store holds the defaults`() = runTest {
        assertEquals(AppPreferences(), preferences().preferences.first())
        assertEquals(emptyList<String>(), searches().queries.first())
    }

    @Test
    fun `every preference survives a restart`() = runTest {
        val chosen =
            AppPreferences(
                PlaybackPreferences(
                    quality = PreferredQuality.Uhd,
                    audioLanguage = "fr",
                    subtitleLanguage = "en",
                    subtitles = SubtitleMode.Off,
                    matchFrameRate = false,
                    askBeforeResuming = false,
                    findIntroTimings = false,
                    stepDown = StepDownMode.Ask,
                    storageBuffer = StorageBufferSize.Four,
                    parallelDownloading = ParallelDownloading.Off,
                ),
                Appearance(PaperChoice.Charcoal, AccentChoice.Teal),
                SubtitleStyle(
                    size = SubtitleSize.Huge,
                    color = SubtitleColor.Yellow,
                    edge = SubtitleEdge.Box,
                    boxDarkness = BoxDarkness.Dark,
                    height = SubtitleHeight.Raised,
                    keepClearOfControls = false,
                ),
            )
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        preferencesStore({ file("p.json") }, firstRun) {}.update { chosen }
        firstRun.coroutineContext.job.cancelAndJoin()

        assertEquals(chosen, preferences().preferences.first())
    }

    @Test
    fun `an update sees what is stored`() = runTest {
        val store = preferences()
        store.update { it.copy(appearance = it.appearance.copy(paper = PaperChoice.Charcoal)) }
        store.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Iris)) }
        store.update { it.copy(playback = it.playback.copy(askBeforeResuming = false)) }

        val now = store.preferences.first()
        assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Iris), now.appearance)
        assertEquals(false, now.playback.askBeforeResuming)
    }

    @Test
    fun `every paper and every accent reads back as it was written`() = runTest {
        val store = preferences()
        PaperChoice.entries.forEach { paper ->
            store.update { it.copy(appearance = it.appearance.copy(paper = paper)) }
            assertEquals(paper, store.preferences.first().appearance.paper)
        }
        AccentChoice.entries.forEach { accent ->
            store.update { it.copy(appearance = it.appearance.copy(accent = accent)) }
            assertEquals(accent, store.preferences.first().appearance.accent)
        }
    }

    @Test
    fun `an unknown choice in the file falls back to its default`() = runTest {
        file("p.json")
            .writeText("""{"quality":"Ultra","subtitles":"Sometimes","paper":"Sepia","accent":"Neon","resume":false}""")

        val loaded = preferences().preferences.first()

        assertEquals(PreferredQuality.Best, loaded.playback.quality)
        assertEquals(SubtitleMode.WhenNeeded, loaded.playback.subtitles)
        assertEquals(Appearance(), loaded.appearance)
        assertEquals(false, loaded.playback.askBeforeResuming)
    }

    @Test
    fun `a paper or accent this version does not know falls back to its default, the other is kept`() = runTest {
        file("p.json").writeText("""{"paper":"Sepia","accent":"Moss"}""")
        assertEquals(Appearance(accent = AccentChoice.Moss), preferences().preferences.first().appearance)

        file("q.json").writeText("""{"paper":"Charcoal","accent":"Neon"}""")
        assertEquals(Appearance(paper = PaperChoice.Charcoal), preferences("q.json").preferences.first().appearance)
    }

    @Test
    fun `the light paper, removed on 2026-12-08, reads as Ink and keeps the accent`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd","paper":"Paper","accent":"Azure"}""")

        val loaded = preferences().preferences.first()

        assertEquals(Appearance(PaperChoice.Ink, AccentChoice.Azure), loaded.appearance)
        assertEquals(PreferredQuality.Uhd, loaded.playback.quality)
    }

    @Test
    fun `a file from before Hanji, with the retired focus style, reads as Ink and Scarlet and keeps the rest`() =
        runTest {
            file("p.json").writeText("""{"quality":"Uhd","focusStyle":"Loupe","resume":false}""")

            val loaded = preferences().preferences.first()

            assertEquals(Appearance(PaperChoice.Ink, AccentChoice.Scarlet), loaded.appearance)
            assertEquals(PreferredQuality.Uhd, loaded.playback.quality)
            assertEquals(false, loaded.playback.askBeforeResuming)
            assertEquals(0, resets)
        }

    @Test
    fun `the retired focus style is not written back`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd","focusStyle":"Loupe"}""")
        val store = preferences()

        store.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Azure)) }

        assertFalse(file("p.json").readText().contains("focusStyle"))
        assertEquals(AccentChoice.Azure, store.preferences.first().appearance.accent)
    }

    @Test
    fun `a file from before intro timings reads them as on`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd","resume":false}""")

        assertEquals(true, preferences().preferences.first().playback.findIntroTimings)
    }

    @Test
    fun `a file from before the step-down choice reads it as switching automatically`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd","resume":false}""")

        assertEquals(StepDownMode.Automatic, preferences().preferences.first().playback.stepDown)
    }

    @Test
    fun `a step-down choice this version does not know falls back to switching automatically`() = runTest {
        file("p.json").writeText("""{"stepDown":"Sometimes"}""")

        assertEquals(StepDownMode.Automatic, preferences().preferences.first().playback.stepDown)
    }

    @Test
    fun `a file from before the storage buffer reads it as 2 GB`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd"}""")

        assertEquals(StorageBufferSize.Two, preferences().preferences.first().playback.storageBuffer)
    }

    @Test
    fun `a file from before parallel downloading reads it as automatic`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd","storageBuffer":"Four"}""")

        assertEquals(ParallelDownloading.Automatic, preferences().preferences.first().playback.parallelDownloading)
    }

    @Test
    fun `a file from before the subtitle style reads as the default style`() = runTest {
        file("p.json").writeText("""{"quality":"Uhd","focusStyle":"Loupe"}""")

        assertEquals(SubtitleStyle(), preferences().preferences.first().subtitleStyle)
    }

    @Test
    fun `a subtitle choice this version does not know falls back to its default, the rest are kept`() = runTest {
        file("p.json")
            .writeText(
                """{"subtitleStyle":{"size":"Giant","color":"Cyan","edge":"Glow","keepClearOfControls":false}}"""
            )

        val style = preferences().preferences.first().subtitleStyle

        assertEquals(SubtitleStyle(color = SubtitleColor.Cyan, keepClearOfControls = false), style)
    }

    @Test
    fun `a file that is not JSON is replaced by the defaults and the reset is reported`() = runTest {
        file("p.json").writeText("not json at all")

        assertEquals(AppPreferences(), preferences().preferences.first())
        assertEquals(1, resets)
    }

    @Test
    fun `recent searches keep what the transform makes of them`() = runTest {
        val store = searches()
        store.update { listOf("dune") + it }
        store.update { listOf("arrival") + it }

        assertEquals(listOf("arrival", "dune"), store.queries.first())
    }

    @Test
    fun `player choices survive a restart, the audio delay for the device and the rest per title`() = runTest {
        val chosen =
            PlayerChoices(
                audioDelayMs = -40,
                titles = mapOf("tt1" to TitleChoices(PictureFit.Crop239, 120), "tt2" to TitleChoices()),
            )
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        playerChoicesStore({ file("c.json") }, firstRun) {}.update { chosen }
        firstRun.coroutineContext.job.cancelAndJoin()

        assertEquals(chosen, playerChoicesStore({ file("c.json") }, scope) { resets++ }.choices.first())
    }

    @Test
    fun `the releases Resume plays again survive a restart, in their order`() = runTest {
        val chosen =
            PlayerChoices(
                releases =
                    mapOf(
                        "tt2" to PlayedRelease("c3d4", null, null, "Dune.2021.2160p.BluRay", 78_900_000_000),
                        "tt9:1:2" to PlayedRelease("a1b2", "aio|remux", "Severance.S01E02.mkv", "Severance S01E02", 9),
                    )
            )
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        playerChoicesStore({ file("c.json") }, firstRun) {}.update { chosen }
        firstRun.coroutineContext.job.cancelAndJoin()

        val loaded = playerChoicesStore({ file("c.json") }, scope) { resets++ }.choices.first()
        assertEquals(chosen, loaded)
        assertEquals(listOf("tt2", "tt9:1:2"), loaded.releases.keys.toList())
    }

    @Test
    fun `night mode, dialogue boost and the languages picked for a title survive a restart`() = runTest {
        val chosen =
            PlayerChoices(
                titles =
                    mapOf(
                        "tt1" to TitleChoices(audioLanguage = "hin", subtitles = PickedSubtitles.InLanguage("eng")),
                        "tt2" to TitleChoices(audioLanguage = "jpn", subtitles = PickedSubtitles.Off),
                    ),
                nightMode = true,
                dialogueBoost = true,
            )
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        playerChoicesStore({ file("c.json") }, firstRun) {}.update { chosen }
        firstRun.coroutineContext.job.cancelAndJoin()

        assertEquals(chosen, playerChoicesStore({ file("c.json") }, scope) { resets++ }.choices.first())
    }

    @Test
    fun `choices written before night mode and the languages read as nothing set`() = runTest {
        file("c.json").writeText("""{"audioDelayMs":40,"titles":{"tt1":{"fit":"Fill","subtitleDelayMs":10}}}""")

        val loaded = playerChoicesStore({ file("c.json") }, scope) { resets++ }.choices.first()

        assertEquals(
            PlayerChoices(audioDelayMs = 40, titles = mapOf("tt1" to TitleChoices(PictureFit.Fill, 10))),
            loaded,
        )
        assertEquals(0, resets)
    }

    @Test
    fun `a stored fit this version does not know falls back to fit`() = runTest {
        file("c.json").writeText("""{"titles":{"tt1":{"fit":"Zoom9000","subtitleDelayMs":10}}}""")

        val loaded = playerChoicesStore({ file("c.json") }, scope) { resets++ }.choices.first()

        assertEquals(TitleChoices(PictureFit.Fit, 10), loaded.titles.getValue("tt1"))
    }
}
