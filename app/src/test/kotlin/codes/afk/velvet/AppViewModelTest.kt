package codes.afk.velvet

import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.Placeholders
import codes.afk.velvet.core.data.ReleasePicker
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.viewingLoader
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** What the root reads before it draws anything: here, the appearance the theme is drawn in. */
@OptIn(ExperimentalCoroutinesApi::class) // the scheduler's runCurrent
class AppViewModelTest {
    // A standard dispatcher: nothing runs until the test lets it, so the state before the store is read can be seen.
    @get:Rule val main = MainDispatcherRule()

    private val preferences =
        FakePreferencesRepository(AppPreferences(appearance = Appearance(PaperChoice.Charcoal, AccentChoice.Iris)))
    private val meta = FakeMetaRepository()
    private val holder = ChosenStreamHolder()
    private val launcher =
        PlayLauncher(
            VideoInfoLoader(meta),
            holder,
            ReleasePicker(
                FakeStreamRepository(),
                FakePreferencesRepository(),
                holder,
                FakePlaybackCapabilities(),
                viewingLoader(meta = meta),
                Dispatchers.Unconfined,
                startLookups(),
                TimeSource.Monotonic,
                FakePlayerChoicesRepository(),
                FakeLogger(),
                Placeholders(),
            ),
            FakeWatchlistRepository(),
        )

    @Test
    fun `the appearance is null until the stored one is read, then follows the viewer's changes`() {
        val app = AppViewModel(FakeAddonRepository(), preferences, launcher)
        assertNull(app.appearance.value)

        main.dispatcher.scheduler.runCurrent()
        assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Iris), app.appearance.value)

        preferences.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Lime)) }
        main.dispatcher.scheduler.runCurrent()
        assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Lime), app.appearance.value)
    }
}
