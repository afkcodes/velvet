package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.ReleaseSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** How a release was made, as its name says (the title page's "Play picks" line: "REMUX"). */
class ReleaseSourceTest {
    private fun assertSource(source: ReleaseSource, vararg names: String) = names.forEach {
        assertEquals(it, source, releaseSourceOf(it))
    }

    @Test
    fun `a disc's video whole is a remux, however the name writes it`() {
        assertSource(
            ReleaseSource.Remux,
            "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.HEVC.TrueHD.7.1.Atmos",
            "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi",
            "Some.Film.1999.1080p.BD-Remux.DTS-HD.MA.5.1",
        )
    }

    @Test
    fun `a BluRay re-encoded is a BluRay`() {
        assertSource(ReleaseSource.BluRay, "Dune.Part.Two.2024.2160p.BluRay.x265.10bit.HDR.DTS-HD.MA.7.1")
    }

    @Test
    fun `a web release says how it was taken`() {
        assertSource(
            ReleaseSource.WebDl,
            "Dune.Part.Two.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265",
            "Dune.Prophecy.S01E04.2160p.WEB.H265-NHTFS",
        )
        assertSource(ReleaseSource.WebRip, "Some.Show.S01E01.1080p.WEBRip.x264")
    }

    @Test
    fun `a name that says none of them says nothing, and no name neither`() {
        assertNull(releaseSourceOf("The.Long.Shore.2024.720p.x264.AAC"))
        assertNull(releaseSourceOf(null))
    }
}
