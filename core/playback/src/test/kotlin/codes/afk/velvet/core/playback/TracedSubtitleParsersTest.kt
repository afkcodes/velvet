package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import codes.afk.velvet.core.common.Tracer
import codes.afk.velvet.core.common.Tracing
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Subtitles parsed while extracting (where Media3 compresses a picture cue to PNG) show in a trace with their format,
 * and are parsed exactly as without the trace.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class TracedSubtitleParsersTest {
    private val before = Tracing.current
    private val sections = mutableListOf<String>()
    private val subrip = Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_SUBRIP).build()
    private val cue = "1\n00:00:01,000 --> 00:00:02,500\nHello\n".toByteArray()

    @Before
    fun record() =
        Tracing.install(
            object : Tracer {
                override val isEnabled = true

                override fun beginSection(label: String) {
                    sections += label
                }

                override fun endSection() = Unit

                override fun beginAsyncSection(label: String, cookie: Int) = Unit

                override fun endAsyncSection(label: String, cookie: Int) = Unit
            }
        )

    @After fun restore() = Tracing.install(before)

    private fun SubtitleParser.Factory.cues(): List<Pair<Long, List<CharSequence?>>> {
        val found = mutableListOf<CuesWithTiming>()
        create(subrip).parse(cue, SubtitleParser.OutputOptions.allCues()) { found += it }
        return found.map { it.startTimeUs to it.cues.map { cue -> cue.text } }
    }

    @Test
    fun `a parse is traced with its format and parses exactly as Media3's parser`() {
        val traced = TracedSubtitleParsers(DefaultSubtitleParserFactory())

        val cues = traced.cues()

        assertEquals(listOf("media.subtitle.parse ${MimeTypes.APPLICATION_SUBRIP}"), sections)
        sections.clear()
        assertEquals(DefaultSubtitleParserFactory().cues(), cues)
        assertEquals(1_000_000L, cues.single().first)
        assertTrue(traced.supportsFormat(subrip))
        assertEquals(
            DefaultSubtitleParserFactory().getCueReplacementBehavior(subrip),
            traced.getCueReplacementBehavior(subrip),
        )
    }

    @Test
    fun `every container's extractors parse subtitles traced, Media3's parsers included`() {
        val given = mutableListOf<SubtitleParser.Factory>()
        val extractors =
            object : ExtractorsFactory by DefaultExtractorsFactory() {
                override fun setSubtitleParserFactory(
                    subtitleParserFactory: SubtitleParser.Factory
                ): ExtractorsFactory = apply {
                    given += subtitleParserFactory
                }
            }

        ChapterReadingExtractorsFactory(extractors).setSubtitleParserFactory(DefaultSubtitleParserFactory())

        assertEquals(2, given.size)
        assertTrue(given.all { it is TracedSubtitleParsers })
    }
}
