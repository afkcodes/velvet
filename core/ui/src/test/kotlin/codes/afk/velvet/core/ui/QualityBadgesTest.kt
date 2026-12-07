package codes.afk.velvet.core.ui

import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseSource
import codes.afk.velvet.core.model.Resolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityBadgesTest {
    @Test
    fun `badges say the best of each part in order, then CC`() {
        val best = QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, captions = true)
        val next = QualitySummary(Resolution.FullHd, DynamicRange.Hdr10Plus, AudioFormat.Surround71, captions = false)

        assertEquals(listOf("4K", "Dolby Vision", "Atmos", "CC"), qualityBadges(best))
        assertEquals(listOf("1080p", "HDR10+", "7.1"), qualityBadges(next))
        assertEquals(
            listOf("HDR10", "5.1"),
            qualityBadges(QualitySummary(null, DynamicRange.Hdr10, AudioFormat.Surround51, captions = false)),
        )
    }

    @Test
    fun `nothing known, or a resolution below 1080p, has no badge`() {
        assertEquals(emptyList<String>(), qualityBadges(null))
        assertEquals(emptyList<String>(), qualityBadges(QualitySummary(Resolution.Hd, null, null, captions = false)))
        assertEquals(emptyList<String>(), qualityBadges(QualitySummary(Resolution.Sd, null, null, captions = false)))
        assertEquals(listOf("CC"), qualityBadges(QualitySummary(null, null, null, captions = true)))
    }

    @Test
    fun `a release says its resolution whatever it is, and never CC`() {
        assertEquals(
            listOf("720p", "HDR10", "5.1"),
            releaseBadges(QualitySummary(Resolution.Hd, DynamicRange.Hdr10, AudioFormat.Surround51, captions = true)),
        )
        assertEquals(listOf("480p"), releaseBadges(QualitySummary(Resolution.Sd, null, null, captions = false)))
        assertEquals(emptyList<String>(), releaseBadges(QualitySummary(null, null, null, captions = false)))
    }

    @Test
    fun `resolutions are written as filters and badges show them`() {
        assertEquals(listOf("8K", "4K", "1080p", "720p", "480p"), Resolution.entries.map { it.label })
    }

    @Test
    fun `a title offered in 8K says 8K`() {
        assertEquals(
            listOf("8K", "HDR10"),
            qualityBadges(QualitySummary(Resolution.EightK, DynamicRange.Hdr10, null, false)),
        )
        assertEquals(listOf("8K"), releaseBadges(QualitySummary(Resolution.EightK, null, null, captions = false)))
    }

    @Test
    fun `sizes are in gigabytes from one gigabyte up and megabytes below`() {
        assertEquals(FileSize("78.4", "GB"), fileSizeOf(78_400_000_000))
        assertEquals(FileSize("1.0", "GB"), fileSizeOf(1_000_000_000))
        assertEquals(FileSize("372", "MB"), fileSizeOf(372_000_000))
        assertNull(fileSizeOf(null))
        assertNull(fileSizeOf(0))
    }

    @Test
    fun `a release's line says its resolution by its lines, then its range and its sound, and how it was made`() {
        val remux = QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, captions = false)

        assertEquals(listOf("2160p", "Dolby Vision", "Atmos"), releaseLine(remux))
        assertEquals(listOf("720p"), releaseLine(QualitySummary(Resolution.Hd, null, null, captions = true)))
        assertEquals(listOf("REMUX", "BluRay", "WEB-DL", "WEBRip"), ReleaseSource.entries.map { it.label })
    }
}
