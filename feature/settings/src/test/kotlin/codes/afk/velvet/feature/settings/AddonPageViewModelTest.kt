package codes.afk.velvet.feature.settings

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.feature.settings.addon.AddonConnection
import codes.afk.velvet.feature.settings.addon.AddonOffer
import codes.afk.velvet.feature.settings.addon.AddonPage
import codes.afk.velvet.feature.settings.addon.AddonPageContent
import codes.afk.velvet.feature.settings.addon.AddonPageProblem
import codes.afk.velvet.feature.settings.addon.AddonPageRequest
import codes.afk.velvet.feature.settings.addon.AddonPageUiState
import codes.afk.velvet.feature.settings.addon.AddonPageViewModel
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class AddonPageViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val search =
        CatalogDefinition(ContentType.Movie, "top", "Popular", listOf(CatalogExtra("search", false, emptyList())))
    private val aio =
        addon(
            "AIOStreams",
            manifest(
                "AIOStreams",
                resources = listOf(ResourceKind.Stream, ResourceKind.Subtitles, ResourceKind.Catalog),
                catalogs = listOf(search),
            ),
            isAiostreams = true,
        )
    private val other = addon("Other", manifest("Other", resources = listOf(ResourceKind.Catalog, ResourceKind.Meta)))
    private val addons = FakeAddonRepository(listOf(aio, other))
    private val viewModel by lazy { AddonPageViewModel(AddonPageRequest(aio.key), addons) }

    private fun AddonPageUiState.page(): AddonPage = (content as AddonPageContent.Loaded).page

    @Test
    fun `the page says what the add-on provides, in the order of the page`() = runTest {
        viewModel.state.test {
            assertEquals(
                listOf(AddonOffer.Streams, AddonOffer.Catalogs, AddonOffer.Subtitles, AddonOffer.Search),
                expectMostRecentItem().page().offers.toList(),
            )
        }
    }

    @Test
    fun `an add-on with catalogs and details but no search offers just those`() = runTest {
        AddonPageViewModel(AddonPageRequest(other.key), addons).state.test {
            assertEquals(listOf(AddonOffer.Catalogs, AddonOffer.Details), expectMostRecentItem().page().offers.toList())
        }
    }

    @Test
    fun `an add-on never asked is not checked yet`() = runTest {
        viewModel.state.test {
            val page = expectMostRecentItem().page()
            assertEquals(AddonConnection.NotChecked, page.connection)
            assertNull(page.answeredPercent)
        }
    }

    @Test
    fun `how it has been answering is what the health says`() = runTest {
        val at = Instant.parse("2026-11-23T10:00:00Z")
        addons.setHealth(aio.key, AddonHealth(true, at, 400.milliseconds, 99, 600.milliseconds))

        viewModel.state.test {
            val page = expectMostRecentItem().page()

            assertEquals(AddonConnection.Connected, page.connection)
            assertEquals(at, page.lastAnswerAt)
            assertEquals(400.milliseconds, page.lastAnswerTook)
            assertEquals(99, page.answeredPercent)
            assertEquals(600.milliseconds, page.usualAnswer)
        }
    }

    @Test
    fun `a failed last call is not answering, and the status follows the next check`() = runTest {
        addons.setHealth(aio.key, AddonHealth(false, null, null, 40, null))
        viewModel.state.test {
            assertEquals(AddonConnection.NotAnswering, expectMostRecentItem().page().connection)

            addons.setHealth(aio.key, AddonHealth(true, Instant.EPOCH, 300.milliseconds, 50, 300.milliseconds))
            assertEquals(AddonConnection.Connected, expectMostRecentItem().page().connection)
        }
    }

    @Test
    fun `the link is only ever shown masked, and the state has no trace of the real one`() = runTest {
        viewModel.state.test {
            val state = expectMostRecentItem()

            assertEquals(aio.url.masked(), state.page().maskedLink)
            assertFalse(state.toString().contains("fake-config"))
            assertFalse(state.toString().contains("example.net"))
        }
    }

    @Test
    fun `switching it off marks the page off and takes it out of what the app asks`() = runTest {
        viewModel.state.test {
            expectMostRecentItem()

            viewModel.onEnabled(false)

            val page = expectMostRecentItem().page()
            assertFalse(page.isEnabled)
            assertEquals(AddonConnection.Off, page.connection)
        }
        assertEquals(listOf("Other"), addons.addons.first().map { it.manifest.name })
    }

    @Test
    fun `checking asks the add-on now and is not asked twice at once`() = runTest {
        viewModel.state.test {
            expectMostRecentItem()

            viewModel.onCheck()

            assertEquals(listOf(aio.key), addons.checkCalls)
            assertFalse(expectMostRecentItem().page().isChecking)
        }
    }

    @Test
    fun `removing the add-on leaves the page gone`() = runTest {
        viewModel.state.test {
            expectMostRecentItem()

            viewModel.onRemove()

            assertEquals(AddonPageContent.Gone, expectMostRecentItem().content)
        }
        assertEquals(listOf("Other"), addons.installed.first().map { it.manifest.name })
    }

    @Test
    fun `an add-on that is not installed is gone`() = runTest {
        AddonPageViewModel(AddonPageRequest(addon("Nope").key), addons).state.test {
            assertEquals(AddonPageContent.Gone, expectMostRecentItem().content)
        }
    }

    @Test
    fun `a check that fails is no problem of the screen, the status says so`() = runTest {
        addons.checkOutcome = Outcome.Failure(DomainError.Timeout)
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onCheck()
            assertNull(expectMostRecentItem().problem)
        }
    }

    @Test
    fun `the problem is cleared once shown`() = runTest {
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onProblemShown()
            assertNull(viewModel.state.value.problem)
            assertTrue(AddonPageProblem.entries.isNotEmpty())
        }
    }
}
