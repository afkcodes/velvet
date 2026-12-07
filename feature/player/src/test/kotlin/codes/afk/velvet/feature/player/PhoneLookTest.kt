package codes.afk.velvet.feature.player

import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SourcesSamples
import codes.afk.velvet.feature.player.ui.phone.Moment
import codes.afk.velvet.feature.player.ui.phone.OptionKey
import codes.afk.velvet.feature.player.ui.phone.countWord
import codes.afk.velvet.feature.player.ui.phone.option
import codes.afk.velvet.feature.player.ui.phone.phoneLookOf
import codes.afk.velvet.feature.player.ui.phone.sheetPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the phone shows over the picture, decided from the state in one place. */
class PhoneLookTest {
    @Test
    fun `playing with the controls up shows them and nothing else`() {
        val look = phoneLookOf(PhoneSamples.playing)

        assertTrue(look.controls)
        assertNull(look.moment)
        assertFalse(look.upNext)
        assertNull(look.waiting)
        assertEquals(0f, look.dim, 0f)
    }

    @Test
    fun `a moment holds the middle, keeps the controls away and dims the film`() {
        val moments =
            mapOf(
                PhoneSamples.resume.copy(controlsVisible = true) to Moment.Resume,
                PhoneSamples.failed.copy(controlsVisible = true) to Moment.Failed,
                PhoneSamples.stillWatching to Moment.StillWatching,
                PhoneSamples.noSound.copy(controlsVisible = true) to Moment.NoSound,
            )
        moments.forEach { (state, moment) ->
            val look = phoneLookOf(state)
            assertEquals(moment, look.moment)
            assertFalse("$moment keeps the controls away", look.controls)
            assertEquals(.45f, look.dim, 0f)
        }
    }

    @Test
    fun `starting covers the film with the title's art, so nothing dims it`() {
        val look = phoneLookOf(PhoneSamples.starting)

        assertEquals(Moment.Starting, look.moment)
        assertEquals(0f, look.dim, 0f)
    }

    @Test
    fun `a failure outranks every other moment`() {
        val both = PhoneSamples.failed.copy(resume = PhoneSamples.resume.resume)

        assertEquals(Moment.Failed, phoneLookOf(both).moment)
    }

    @Test
    fun `the no-sound notice waits for every other moment, the start included`() {
        val notice = PhoneSamples.noSound.soundNotice

        assertEquals(Moment.Starting, phoneLookOf(PhoneSamples.starting.copy(soundNotice = notice)).moment)
        assertEquals(Moment.Resume, phoneLookOf(PhoneSamples.resume.copy(soundNotice = notice)).moment)
        assertEquals(Moment.NoSound, phoneLookOf(PhoneSamples.noSound).moment)
    }

    @Test
    fun `the up-next card shows with the controls away and dims the credits a little`() {
        val look = phoneLookOf(PhoneSamples.upNext)

        assertTrue(look.upNext)
        assertEquals(.4f, look.dim, 0f)
        assertFalse(phoneLookOf(PhoneSamples.upNext.copy(controlsVisible = true)).upNext)
    }

    @Test
    fun `the buffer has its own disc only while the controls are away`() {
        assertEquals(Waiting.Buffer(43), phoneLookOf(PhoneSamples.buffering).waiting)
        assertNull(phoneLookOf(PhoneSamples.bufferingWithControls).waiting)
    }

    @Test
    fun `getting ready, or a start with no start screen, has the disc too, while the controls are away`() {
        val away = PhoneSamples.playing.copy(controlsVisible = false)

        assertEquals(Waiting.Release, phoneLookOf(away.copy(playback = PlaybackUi.Preparing)).waiting)
        assertEquals(Waiting.Buffer(12), phoneLookOf(away.copy(playback = PlaybackUi.Starting(12))).waiting)
    }

    @Test
    fun `the start screen says the wait itself, so there is no disc over it`() {
        val look = phoneLookOf(PhoneSamples.starting)

        assertEquals(Moment.Starting, look.moment)
        assertNull(look.waiting)
    }

    @Test
    fun `locked shows no controls and no up-next card`() {
        val locked = PhoneSamples.locked.copy(controlsVisible = true, upNext = PhoneSamples.upNext.upNext)
        val look = phoneLookOf(locked)

        assertFalse(look.controls)
        assertFalse(look.upNext)
    }

    @Test
    fun `while a menu is up the controls step away, and the up-next card stays away too`() {
        val look = phoneLookOf(PhoneSamples.speed.copy(upNext = PhoneSamples.upNext.upNext))

        assertFalse(look.controls)
        assertFalse(look.upNext)
        // Back as it goes.
        assertTrue(phoneLookOf(PhoneSamples.speed.copy(panel = PlayerPanel.None)).controls)
    }

    @Test
    fun `the cards whose Choose another opens the sources step away while the panel is up`() {
        listOf(SourcesSamples.phoneFailed, SourcesSamples.phoneNoSound).forEach { state ->
            val look = phoneLookOf(state)
            assertNull(look.moment)
            assertEquals(0f, look.dim, 0f)
            assertFalse(look.controls)
            assertNotNull(phoneLookOf(state.copy(panel = PlayerPanel.None)).moment)
        }
    }

    @Test
    fun `a menu with nothing to show yet keeps the controls until it has`() {
        assertTrue(phoneLookOf(PhoneSamples.playing.copy(panel = PlayerPanel.Episodes, episodes = null)).controls)
    }

    @Test
    fun `each panel belongs to its button, which is lit while its sheet is up`() {

        assertEquals(OptionKey.Subtitles, PlayerPanel.SubtitleDelay.option)
        assertEquals(OptionKey.Audio, PlayerPanel.AudioDelay.option)
        assertEquals(OptionKey.Sources, PlayerPanel.Sources.option)
        assertEquals(OptionKey.More, PlayerPanel.Fit.option)
        assertEquals(OptionKey.More, PlayerPanel.About.option)
        assertEquals(OptionKey.More, PlayerPanel.Chapters.option)
        assertNull(PlayerPanel.None.option)
    }

    @Test
    fun `every panel opens on the sheet, and none is no sheet`() {
        val rich =
            PhoneSamples.withChapters.copy(
                episodes = PhoneSamples.episodesPanel.episodes,
                cast = PlayerCastUi.Looking,
                sources = SourcesSamples.phone.sources,
            )

        PlayerPanel.entries.forEach { panel ->
            val expected = panel.takeIf { it != PlayerPanel.None }
            assertEquals("$panel", expected, rich.copy(panel = panel).sheetPanel)
        }
    }

    @Test
    fun `a sheet with nothing to show stays down until it has`() {
        // A file without chapters, a release not yet known, the episodes still being looked up.
        assertNull(PhoneSamples.playing.copy(panel = PlayerPanel.Chapters).sheetPanel)
        assertNull(PhoneSamples.playing.copy(panel = PlayerPanel.About, about = null).sheetPanel)
        assertNull(PhoneSamples.playing.copy(panel = PlayerPanel.Cast, cast = null).sheetPanel)
        assertNull(PhoneSamples.playing.copy(panel = PlayerPanel.Episodes, episodes = null).sheetPanel)
        assertNull(SourcesSamples.phone.copy(sources = null).sheetPanel)
        assertEquals(PlayerPanel.Episodes, PhoneSamples.episodesPanel.sheetPanel)
    }

    @Test
    fun `still watching says how many episodes in a word`() {
        assertEquals("Three", countWord(3))
        assertEquals("Ten", countWord(10))
        assertEquals("12", countWord(12))
    }
}
