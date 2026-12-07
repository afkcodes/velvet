package codes.afk.velvet.feature.settings

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.feature.settings.addons.AddonsViewModel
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
class AddonsViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val aio = addon("AIOStreams", isAiostreams = true)
    private val cinemeta =
        addon("Cinemeta", manifest("Cinemeta", resources = listOf(ResourceKind.Catalog, ResourceKind.Meta)))
    private val addons = FakeAddonRepository(listOf(aio, cinemeta))

    @Test
    fun `the add-ons are listed in the user's order, each with what it offers and how it last answered`() = runTest {
        addons.setHealth(aio.key, AddonHealth(false, null, null, 0, null))
        addons.setHealth(cinemeta.key, AddonHealth(true, Instant.EPOCH, 100.milliseconds, 100, 100.milliseconds))

        AddonsViewModel(addons).state.test {
            val rows = checkNotNull(expectMostRecentItem().addons)

            assertEquals(listOf("AIOStreams", "Cinemeta"), rows.map { it.name })
            assertEquals(listOf(ResourceKind.Catalog, ResourceKind.Meta), rows[1].offers)
            assertEquals(listOf(AddonStatus.NotAnswering, AddonStatus.Ready), rows.map { it.status })
            assertTrue(rows[0].isAiostreams)
        }
    }

    @Test
    fun `an add-on that needs configuring, or is switched off, says so`() = runTest {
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
        addons.setEnabled(cinemeta.url, enabled = false)

        AddonsViewModel(addons).state.test {
            val statuses = checkNotNull(expectMostRecentItem().addons).map { it.status }

            assertEquals(listOf(AddonStatus.Ready, AddonStatus.Off, AddonStatus.NeedsSetup), statuses)
        }
    }

    @Test
    fun `the list is unknown until it is read, then empty when there are none`() = runTest {
        val viewModel = AddonsViewModel(FakeAddonRepository(emptyList()))

        assertNull(viewModel.state.value.addons)
        viewModel.state.test { assertEquals(emptyList<AddonRow>(), expectMostRecentItem().addons) }
    }

    @Test
    fun `opening the page does not ask the add-ons again, as Settings under it just did`() = runTest {
        AddonsViewModel(addons).state.test {
            expectMostRecentItem()

            assertEquals(emptyList<Boolean>(), addons.refreshCalls)
        }
    }

    @Test
    fun `no row carries a link`() = runTest {
        AddonsViewModel(addons).state.test {
            val shown = expectMostRecentItem().toString()

            assertFalse(shown.contains("example.net"))
            assertFalse(shown.contains("manifest.json"))
        }
    }

    @Test
    fun `an add-on moves up or down one place, and the ends cannot move further`() = runTest {
        val viewModel = AddonsViewModel(addons)
        viewModel.state.test {
            val first = checkNotNull(expectMostRecentItem().addons)
            assertEquals(listOf(false, true), first.map { it.canMoveUp })
            assertEquals(listOf(true, false), first.map { it.canMoveDown })

            viewModel.onMoveAddon(cinemeta.key.value, up = true)
            assertEquals(listOf("Cinemeta", "AIOStreams"), expectMostRecentItem().addons?.map { it.name })

            viewModel.onMoveAddon(cinemeta.key.value, up = false)
            assertEquals(listOf("AIOStreams", "Cinemeta"), expectMostRecentItem().addons?.map { it.name })
        }
    }

    @Test
    fun `an add-on is removed by its key, and an unknown key removes nothing`() = runTest {
        val viewModel = AddonsViewModel(addons)
        viewModel.state.test {
            expectMostRecentItem()

            viewModel.onRemoveAddon("nope")
            viewModel.onRemoveAddon(cinemeta.key.value)

            val state = expectMostRecentItem()
            assertEquals(listOf("AIOStreams"), state.addons?.map { it.name })
            assertFalse(state.couldNotChange)
        }
    }

    @Test
    fun `a change the device could not keep is said, then cleared once told`() = runTest {
        val failing =
            object : AddonRepository by addons {
                override suspend fun remove(url: AddonUrl): Outcome<Unit> = Outcome.Failure(DomainError.Storage)
            }
        val viewModel = AddonsViewModel(failing)
        viewModel.state.test {
            expectMostRecentItem()

            viewModel.onRemoveAddon(aio.key.value)
            val failed = expectMostRecentItem()
            assertTrue(failed.couldNotChange)
            assertEquals(2, failed.addons?.size)

            viewModel.onProblemShown()
            assertFalse(expectMostRecentItem().couldNotChange)
        }
    }
}
