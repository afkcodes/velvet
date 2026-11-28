package codes.afk.velvet.feature.player

import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.ui.phone.Moment
import codes.afk.velvet.feature.player.ui.phone.OptionKey
import codes.afk.velvet.feature.player.ui.phone.countWord
import codes.afk.velvet.feature.player.ui.phone.firstChapterShown
import codes.afk.velvet.feature.player.ui.phone.isPopover
import codes.afk.velvet.feature.player.ui.phone.isSidePanel
import codes.afk.velvet.feature.player.ui.phone.option
import codes.afk.velvet.feature.player.ui.phone.phoneLookOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertNull(look.buffering)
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
    fun `the buffer has its own glass only while the controls are away`() {
        assertEquals(43, phoneLookOf(PhoneSamples.buffering).buffering)
        assertNull(phoneLookOf(PhoneSamples.bufferingWithControls).buffering)
    }

    @Test
    fun `locked shows no controls and no up-next card`() {
        val locked = PhoneSamples.locked.copy(controlsVisible = true, upNext = PhoneSamples.upNext.upNext)
        val look = phoneLookOf(locked)

        assertFalse(look.controls)
        assertFalse(look.upNext)
    }

    @Test
    fun `each panel belongs to its button and opens as a side panel or a popover`() {
        assertEquals(OptionKey.Subtitles, PlayerPanel.SubtitleDelay.option)
        assertEquals(OptionKey.Audio, PlayerPanel.AudioDelay.option)
        assertEquals(OptionKey.More, PlayerPanel.About.option)
        assertNull(PlayerPanel.None.option)
        val side = PlayerPanel.entries.filter { it.isSidePanel }
        val popovers = PlayerPanel.entries.filter { it.isPopover }
        assertEquals(listOf(PlayerPanel.Audio, PlayerPanel.Subtitles, PlayerPanel.Episodes), side)
        assertTrue(popovers.none { it in side })
        // Nothing is open at None; everything else is one or the other.
        val neither = PlayerPanel.entries.filterNot { it.isSidePanel || it.isPopover }
        assertEquals(listOf(PlayerPanel.None), neither)
    }

    @Test
    fun `the chapters open in More's popover, as the sleep timer does`() {
        assertTrue(PlayerPanel.Chapters.isPopover)
        assertEquals(OptionKey.More, PlayerPanel.Chapters.option)
    }

    @Test
    fun `the chapters' list opens with the one playing in the middle of its five rows, where it can`() {
        // Fourteen, the eighth playing: two rows above it and two below.
        assertEquals(5, firstChapterShown(current = 7, count = 14))
        // Near the start or the end the list cannot centre it: it opens at that end.
        assertEquals(0, firstChapterShown(current = 1, count = 14))
        assertEquals(9, firstChapterShown(current = 13, count = 14))
        // Six: the fourth playing shows the last five.
        assertEquals(1, firstChapterShown(current = 3, count = 6))
        // Few enough to show whole, or before the first chapter: from the top.
        assertEquals(0, firstChapterShown(current = 2, count = 3))
        assertEquals(0, firstChapterShown(current = null, count = 14))
    }

    @Test
    fun `still watching says how many episodes in a word`() {
        assertEquals("Three", countWord(3))
        assertEquals("Ten", countWord(10))
        assertEquals("12", countWord(12))
    }
}
