package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Screening an expression changes nothing it finds: every screen passes every text its expression matches, and the
 * whole words read for languages are those one pattern of every language's words found.
 */
class ScreenedTest {
    /** Words the add-ons write, in every case, and characters that stand for letters when case is folded. */
    private val crafted =
        listOf(
            "[RD+] Torrentio\n4k DV | HDR",
            "[TB download] Torrentio",
            "[RD⚡] Comet 2160p",
            "[TB⬇️] Comet 1080p",
            "⚡️ [RD]\nStremThru\n2160p",
            "MediaFusion 🧲 TRB ⚡️ 1080P",
            "Torrentio (Instant TB) (2160p)",
            "⚡Ready (TB)",
            "❌ Not Ready (TB)",
            "✨ 4K 🎫",
            "🧿1080p 🎟️",
            "TorBox ⚡ Real-Debrid RealDebrid real debrid AllDebrid All-Debrid all debrid PREMIUMIZE",
            "Debrid-Link DebridLink Debrid Link EasyDebrid Offcloud OFFCLOUD PikPak Easynews put.io Seedr Debrider",
            "Oﬀcloud Real-Debriď Torβox",
            "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.HEVC.TrueHD.Atmos.7.1-FGT",
            "dune part two 2024 2160P uhd bluray remux dovi hdr10plus hevc truehd atmos 7 1-fgt",
            "Film.4320p.8K.UHD.DoVi.P7.FEL.HDR10+.x265.DDP5 1.Atmos",
            "Film 1080p WEB-DL DD+ 7 1 H 264 AAC 6CH 8ch EAC3 5.1 FLAC 2.0 5.1 GB 7.1 Mbps",
            "Film.720p.WEBRip.AV1.Opus.Dual.Audio.MULTi.ITA.ENG.FRE.GER.Hindi.Japanese",
            "Film (2024) Director's Cut, Directors.Cut, EXTENDED, IMAX, Unrated, UNRATED",
            "Film 🇬🇧 / 🇮🇹 / 🇫🇷 / 🇮🇳 💾 58.4 GB 👤 12 ⚙️ 1337x",
            "Korean K ATMOſ atmoſ İtalian ıtalian STRAßE ﬀ ﬁ ﬂ ﬆ Dolby Vision Dolby.Vision DOLBYVISION",
            "H.265 H265 x264 X265 hevc AVC av1 AV1 dvhe.07 dvh1.08 Profile.8 P8.1 DV5 DoVi7 MEL BDMV UHD-BD BD.Remux",
            "",
            "a",
            "HDR HDRip SDR HLG 10bit 4K 4k uhd UHD 8k",
            "ENGLISH english EnGlIsH Eng eng hin HIN tamil TAM kan kannada malayalam MAL telugu",
        )

    private val corpus: List<String> by lazy {
        val made = SyntheticStreams(seed = 31)
        val streams = made.torrentio(150) + made.comet(150) + made.stremThru(150) + made.aiostreams(150).first
        crafted +
            crafted.map { it.uppercase(Locale.ROOT) } +
            crafted.map { it.lowercase(Locale.ROOT) } +
            LanguageWords.keys.flatMap { listOf(it, it.uppercase(Locale.ROOT), "x.$it.y", "${it}s") } +
            streams.flatMap { listOfNotNull(it.name, it.description, it.hints.filename, it.text) }
    }

    private fun MatchResult.found() = Triple(range.first, value, groupValues.getOrElse(1) { "" })

    private fun Match.found() = Triple(start, value, group)

    @Test
    fun `every screened expression finds exactly what it finds unscreened`() {
        // Reading a stream, its languages and its cut makes every screened expression there is.
        readingOf(LargeAnswers.first().let { (it.outcome as Outcome.Success).value.first() }, null).also {
            it.spoken.lacks(listOf("en"))
            it.edition
        }
        val screened = Screened.all
        assertTrue("only ${screened.size} screened expressions", screened.size >= 30)

        for (expression in screened) {
            for (text in corpus) {
                assertEquals(
                    "${expression.regex.pattern} in \"$text\"",
                    expression.regex.findAll(text).map { it.found() }.toList(),
                    expression.findAll(text).map { it.found() },
                )
            }
        }
    }

    @Test
    fun `a literal is found ignoring case wherever contains finds it`() {
        val literals = ('a'..'z').map { "${it}x" } + ('0'..'9').map { "$it" } + listOf("[", "(", "put.io", "5 1")
        for (literal in literals) {
            val firsts = Literal(literal, ignoringCase = true).firsts
            for (code in Char.MIN_VALUE.code..Char.MAX_VALUE.code) {
                val char = code.toChar()
                if (char.equals(literal.first(), ignoreCase = true)) {
                    assertTrue("U+%04X stands for '${literal.first()}'".format(code), char in firsts)
                }
            }
        }
        val words = listOf("atmos", "dolby", "debrid", "cloud", "multi", "director", "uhd", "dv", "imax", "unrated")
        for (word in words) {
            for (text in corpus) {
                assertEquals(text.contains(word, ignoreCase = true), Literal(word, ignoringCase = true).isIn(text))
            }
        }
    }

    @Test
    fun `whole words name the languages one pattern of all their words found`() {
        assertTrue(LanguageWords.keys.all { key -> key.all(Char::isLetter) })
        val pattern = word(LanguageWords.keys.joinToString("|"))

        for (text in corpus) {
            assertEquals(
                text,
                pattern.findAll(text).mapNotNull { LanguageWords[it.value.lowercase(Locale.ROOT)] }.toList(),
                languagesNamedIn(text),
            )
        }
    }
}
