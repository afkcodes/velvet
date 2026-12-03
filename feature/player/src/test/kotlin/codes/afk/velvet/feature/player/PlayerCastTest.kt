package codes.afk.velvet.feature.player

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.testing.castMember
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** More's Cast: offered with a token, looked up only when it is opened, and then once. */
internal class PlayerCastTest : PlayerViewModelTestBase() {
    private val people = listOf(castMember(1), castMember(2))

    private fun PlayerViewModel.cast() = controls.local.value.cast

    private fun PlayerViewModel.openCast() = controls.onOpenPanel(PlayerPanel.Cast)

    @Test
    fun `without a token there is no cast, and nobody is asked about`() = runPlayerTest {
        choose()
        val model = viewModel()

        assertNull(model.cast())
        model.openCast()
        assertEquals(emptyList<String>(), casts.asked)
    }

    @Test
    fun `with a token the cast is asked for when its panel opens, and not again`() = runPlayerTest {
        casts.setKey(true)
        casts.casts["tt1"] = Outcome.Success(people)
        choose()
        val model = viewModel()
        assertEquals(PlayerCastUi.Looking, model.cast())
        assertEquals(emptyList<String>(), casts.asked)

        model.openCast()
        assertEquals(PlayerCastUi.People(persistentListOf(people[0], people[1])), model.cast())

        model.controls.onClosePanel()
        model.openCast()
        assertEquals(listOf("video tt1"), casts.asked)
    }

    @Test
    fun `nobody listed and no answer are told apart, and opening again asks again`() = runPlayerTest {
        casts.setKey(true)
        choose()
        val model = viewModel()

        model.openCast()
        assertEquals(PlayerCastUi.Nobody, model.cast())

        casts.casts["tt1"] = Outcome.Failure(DomainError.Timeout)
        model.controls.onClosePanel()
        model.openCast()
        assertEquals(PlayerCastUi.Failed, model.cast())

        casts.casts["tt1"] = Outcome.Success(people)
        model.controls.onClosePanel()
        model.openCast()
        assertEquals(2, (model.cast() as PlayerCastUi.People).members.size)
    }

    @Test
    fun `a token taken away takes the cast with it`() = runPlayerTest {
        casts.setKey(true)
        choose()
        val model = viewModel()
        assertEquals(PlayerCastUi.Looking, model.cast())

        casts.setKey(false)

        assertNull(model.cast())
    }
}
