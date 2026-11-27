package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.testing.FakePlayerChoicesStore
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Night mode and dialogue boost belong to the device; the languages picked by hand belong to a title. */
class PlayerChoicesRepositoryTest {
    private val store = FakePlayerChoicesStore()
    private val repository = DefaultPlayerChoicesRepository(store)

    @Test
    fun `night mode and dialogue boost are kept for the device, apart from each other`() = runTest {
        repository.setNightMode(true)
        repository.setDialogueBoost(true)
        repository.setNightMode(false)

        val kept = repository.choices.first()
        assertFalse(kept.nightMode)
        assertTrue(kept.dialogueBoost)
        assertTrue(kept.titles.isEmpty())
    }

    @Test
    fun `the languages picked for a title are kept beside its fit, and a later pick replaces them`() = runTest {
        repository.setFit("tt1", PictureFit.Fill)
        repository.setAudioLanguage("tt1", "hin")
        repository.setSubtitles("tt1", PickedSubtitles.InLanguage("eng"))
        repository.setSubtitles("tt1", PickedSubtitles.Off)

        assertEquals(
            TitleChoices(PictureFit.Fill, audioLanguage = "hin", subtitles = PickedSubtitles.Off),
            repository.choices.first().titles.getValue("tt1"),
        )
    }

    @Test
    fun `a pick of a track that names no language forgets the language`() = runTest {
        repository.setAudioLanguage("tt1", "hin")
        repository.setAudioLanguage("tt1", null)

        assertEquals(null, repository.choices.first().titles.getValue("tt1").audioLanguage)
    }

    @Test
    fun `a full disk is a storage failure, never a crash`() = runTest {
        store.failWith = IOException("full")

        val outcome = repository.setNightMode(true)

        assertTrue((outcome as Outcome.Failure).error is DomainError.Storage)
    }
}
