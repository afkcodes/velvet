package codes.afk.velvet.feature.settings

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.playback.StorageBufferState
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStorageBuffer
import codes.afk.velvet.core.testing.FakeTmdbKeyRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.manifest
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val aio = addon("AIOStreams", isAiostreams = true)
    private val cinemeta =
        addon("Cinemeta", manifest("Cinemeta", resources = listOf(ResourceKind.Catalog, ResourceKind.Meta)))
    private val addons = FakeAddonRepository(listOf(aio, cinemeta))
    private val preferences = FakePreferencesRepository()
    private val storage = FakeStorageBuffer(heldBytes = 1_200_000_000)
    private val castKeys = FakeTmdbKeyRepository()
    private val viewModel by lazy { SettingsViewModel(addons, preferences, storage, castKeys, "0.1.0") }

    @Test
    fun `the add-ons are listed in the user's order with what each offers`() = runTest {
        viewModel.state.test {
            val rows = expectMostRecentItem().addons

            assertEquals(listOf("AIOStreams", "Cinemeta"), rows.map { it.name })
            assertEquals(listOf(ResourceKind.Catalog, ResourceKind.Meta), rows[1].offers)
            assertTrue(rows[0].isAiostreams)
            assertFalse(rows[1].isAiostreams)
        }
    }

    @Test
    fun `no row carries a link, and a key is not one`() = runTest {
        viewModel.state.test {
            val shown = expectMostRecentItem().toString()

            assertFalse(shown.contains("example.net"))
            assertFalse(shown.contains("manifest.json"))
        }
    }

    @Test
    fun `the state says whether there is a TMDB token, and never the token`() = runTest {
        viewModel.state.test {
            assertFalse(expectMostRecentItem().castKey.hasKey)

            viewModel.castKey.onSaveCastKey("made.upTmdb.token")

            val saved = expectMostRecentItem()
            assertTrue(saved.castKey.hasKey)
            assertFalse("upTmdb" in saved.toString())
        }
    }

    @Test
    fun `opening the screen asks every add-on again`() = runTest {
        viewModel.state.test {
            expectMostRecentItem()

            assertEquals(listOf(true), addons.refreshCalls)
        }
    }

    @Test
    fun `an add-on that needs configuring says so`() = runTest {
        val needy =
            addon("Needy").let {
                it.copy(
                    manifest =
                        it.manifest.copy(
                            behaviorHints = AddonBehaviorHints(configurable = true, configurationRequired = true)
                        )
                )
            }
        addons.install(needy)

        viewModel.state.test {
            assertEquals(AddonStatus.NeedsSetup, expectMostRecentItem().addons.last().status)
        }
    }

    @Test
    fun `when no add-on answers the refresh none is vouched for`() = runTest {
        addons.refreshOutcome = Outcome.Failure(DomainError.Network)

        viewModel.state.test {
            val state = expectMostRecentItem()

            assertEquals(listOf(AddonStatus.NotAnswering, AddonStatus.NotAnswering), state.addons.map { it.status })
            assertFalse(state.isRefreshing)
        }
    }

    @Test
    fun `an add-on that did not answer when last asked is not answering, the others are not`() = runTest {
        addons.setHealth(aio.key, AddonHealth(false, null, null, 0, null))
        addons.setHealth(cinemeta.key, AddonHealth(true, Instant.EPOCH, 100.milliseconds, 100, 100.milliseconds))

        viewModel.state.test {
            val statuses = expectMostRecentItem().addons.map { it.status }

            assertEquals(listOf(AddonStatus.NotAnswering, AddonStatus.Ready), statuses)
        }
    }

    @Test
    fun `a switched-off add-on is still listed, as off`() = runTest {
        addons.setEnabled(cinemeta.url, enabled = false)

        viewModel.state.test {
            val rows = expectMostRecentItem().addons

            assertEquals(listOf("AIOStreams", "Cinemeta"), rows.map { it.name })
            assertEquals(AddonStatus.Off, rows.last().status)
        }
    }

    @Test
    fun `an add-on is removed by its key`() = runTest {
        viewModel.state.test {
            viewModel.onRemoveAddon(cinemeta.key.value)

            assertEquals(listOf("AIOStreams"), expectMostRecentItem().addons.map { it.name })
        }
    }

    @Test
    fun `an unknown key removes nothing`() = runTest {
        viewModel.state.test {
            viewModel.onRemoveAddon("nope")

            assertEquals(2, expectMostRecentItem().addons.size)
        }
    }

    @Test
    fun `an add-on moves up or down one place, and the ends cannot move further`() = runTest {
        viewModel.state.test {
            val first = expectMostRecentItem().addons
            assertEquals(listOf(false, true), first.map { it.canMoveUp })
            assertEquals(listOf(true, false), first.map { it.canMoveDown })

            viewModel.onMoveAddon(cinemeta.key.value, up = true)
            assertEquals(listOf("Cinemeta", "AIOStreams"), expectMostRecentItem().addons.map { it.name })

            viewModel.onMoveAddon(cinemeta.key.value, up = false)
            assertEquals(listOf("AIOStreams", "Cinemeta"), expectMostRecentItem().addons.map { it.name })
        }
    }

    @Test
    fun `each playback choice is kept and the others stay`() = runTest {
        viewModel.state.test {
            viewModel.onPlayback { it.copy(quality = PreferredQuality.Uhd) }
            viewModel.onPlayback { it.copy(audioLanguage = "fr") }
            viewModel.onPlayback { it.copy(subtitleLanguage = "en") }
            viewModel.onPlayback { it.copy(subtitles = SubtitleMode.Off) }
            viewModel.onPlayback { it.copy(matchFrameRate = false) }
            viewModel.onPlayback { it.copy(askBeforeResuming = false) }
            viewModel.onPlayback { it.copy(findIntroTimings = false) }
            viewModel.onPlayback { it.copy(stepDown = StepDownMode.Ask) }
            viewModel.onPlayback { it.copy(storageBuffer = StorageBufferSize.Four) }
            viewModel.onPlayback { it.copy(parallelDownloading = ParallelDownloading.Off) }
            val playback = expectMostRecentItem().playback

            assertEquals(PreferredQuality.Uhd, playback.quality)
            assertEquals("fr", playback.audioLanguage)
            assertEquals("en", playback.subtitleLanguage)
            assertEquals(SubtitleMode.Off, playback.subtitles)
            assertEquals(false, playback.matchFrameRate)
            assertEquals(false, playback.askBeforeResuming)
            assertEquals(false, playback.findIntroTimings)
            assertEquals(StepDownMode.Ask, playback.stepDown)
            assertEquals(StorageBufferSize.Four, playback.storageBuffer)
            assertEquals(ParallelDownloading.Off, playback.parallelDownloading)
        }
    }

    @Test
    fun `opening the screen reads how much the storage buffer holds`() = runTest {
        viewModel.state.test {
            assertEquals(StorageBufferState(usedBytes = 1_200_000_000), expectMostRecentItem().storage)
        }
    }

    @Test
    fun `Clear empties the storage buffer`() = runTest {
        viewModel.state.test {
            viewModel.onClearStorage()

            assertEquals(0L, expectMostRecentItem().storage.usedBytes)
            assertEquals(1, storage.clears)
        }
    }

    @Test
    fun `while a film plays the storage buffer says so, and is kept`() = runTest {
        storage.inUse(true)

        viewModel.state.test {
            viewModel.onClearStorage()
            val state = expectMostRecentItem().storage

            assertTrue(state.inUse)
            assertEquals(1_200_000_000L, state.usedBytes)
        }
    }

    @Test
    fun `choosing the device's language is the absence of one`() = runTest {
        preferences.update { it.copy(playback = it.playback.copy(audioLanguage = "fr")) }

        viewModel.state.test {
            viewModel.onPlayback { it.copy(audioLanguage = null) }

            assertNull(expectMostRecentItem().playback.audioLanguage)
        }
    }

    @Test
    fun `the stored appearance and the version are in the state`() = runTest {
        preferences.update { it.copy(appearance = Appearance(PaperChoice.Charcoal, AccentChoice.Azure)) }

        viewModel.state.test {
            val state = expectMostRecentItem()

            assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Azure), state.appearance)
            assertEquals("0.1.0", state.version)
        }
    }

    @Test
    fun `a paper is saved and the state follows it, the accent kept`() = runTest {
        preferences.update { it.copy(appearance = Appearance(accent = AccentChoice.Teal)) }

        viewModel.state.test {
            assertEquals(Appearance(PaperChoice.Ink, AccentChoice.Teal), expectMostRecentItem().appearance)

            viewModel.onPaper(PaperChoice.Charcoal)
            assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Teal), awaitItem().appearance)

            viewModel.onPaper(PaperChoice.Ink)
            assertEquals(Appearance(PaperChoice.Ink, AccentChoice.Teal), awaitItem().appearance)
            expectNoEvents()
        }
    }

    @Test
    fun `an accent is saved and the state follows it, the paper kept`() = runTest {
        preferences.update { it.copy(appearance = Appearance(paper = PaperChoice.Charcoal)) }

        viewModel.state.test {
            assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Scarlet), expectMostRecentItem().appearance)

            viewModel.onAccent(AccentChoice.Moss)
            assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Moss), awaitItem().appearance)

            viewModel.onAccent(AccentChoice.Mono)
            assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Mono), awaitItem().appearance)
            expectNoEvents()
        }
    }

    @Test
    fun `a paper that cannot be saved is reported, and the paper stays`() = runTest {
        preferences.failWith = DomainError.Storage

        viewModel.state.test {
            assertNull(expectMostRecentItem().problem)

            viewModel.onPaper(PaperChoice.Charcoal)
            val failed = awaitItem()

            assertEquals(SettingsProblem.CouldNotSave, failed.problem)
            assertEquals(Appearance(), failed.appearance)
            expectNoEvents()
        }
    }

    @Test
    fun `an accent that cannot be saved is reported, and the accent stays`() = runTest {
        preferences.failWith = DomainError.Storage

        viewModel.state.test {
            assertNull(expectMostRecentItem().problem)

            viewModel.onAccent(AccentChoice.Violet)
            val failed = awaitItem()

            assertEquals(SettingsProblem.CouldNotSave, failed.problem)
            assertEquals(Appearance(), failed.appearance)
            expectNoEvents()
        }
    }

    @Test
    fun `a choice that cannot be saved is reported once, until it is shown`() = runTest {
        preferences.failWith = DomainError.Storage

        viewModel.state.test {
            viewModel.onPlayback { it.copy(askBeforeResuming = false) }
            assertEquals(SettingsProblem.CouldNotSave, expectMostRecentItem().problem)

            viewModel.onProblemShown()
            assertNull(expectMostRecentItem().problem)
        }
    }

    @Test
    fun `the licences list every family, the fonts and the glyphs`() {
        // The fonts Velvet ships (Figtree for words, DM Mono for data), and not DM Sans, which it no longer does.
        assertTrue(Licences.any { it.library.contains("Figtree") && it.licence.contains("Open Font") })
        assertTrue(Licences.any { it.library.contains("DM Mono") && it.licence.contains("Open Font") })
        assertTrue("DM Sans is no longer shipped", Licences.none { it.library.contains("DM Sans") })
        assertTrue(Licences.any { it.library.startsWith("FFmpeg") && it.licence == "LGPL-2.1-or-later" })
        assertTrue(Licences.any { it.library.startsWith("libdovi") && it.licence == "MIT" })
        assertTrue(
            Licences.any { it.library == "Hanji icons, reshaped from Solar by 480 Design" && it.licence == "CC BY 4.0" }
        )
        assertTrue("Remix Icon is no longer shipped", Licences.none { it.library.startsWith("Remix") })
        assertEquals(Licences.size, Licences.map { it.library }.toSet().size)
    }
}
