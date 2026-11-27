package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.metadata.Chapter as ContainerChapter
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import codes.afk.velvet.core.playback.AnnexB.TRAIL
import codes.afk.velvet.core.playback.AnnexB.convertedRpu
import codes.afk.velvet.core.playback.AnnexB.enhancement
import codes.afk.velvet.core.playback.AnnexB.rpu
import codes.afk.velvet.core.playback.AnnexB.slice
import codes.afk.velvet.core.playback.AnnexB.unit
import codes.afk.velvet.core.playback.MatroskaChapterLists.atom
import codes.afk.velvet.core.playback.MatroskaChapterLists.chapters
import codes.afk.velvet.core.playback.MatroskaChapterLists.display
import codes.afk.velvet.core.playback.MatroskaChapterLists.edition
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Matroska's chapter lists as Velvet reads them, from small files written here: the chapters the viewer sees reach the
 * track's format as Media3's own chapter entries, which is where the player reads them.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class MatroskaChaptersTest {
    /** The chapters on the format of the only track of [chapterList]'s file, read for a viewer of [language]. */
    private fun chaptersOf(chapterList: ByteArray?, language: String? = "eng"): List<Pair<Long, String?>> {
        val file = MatroskaFiles.file(MatroskaFiles.ac3, MatroskaFiles.ac3Frame, chapterList)
        val extractor = MatroskaChapterExtractor(DefaultSubtitleParserFactory(), 0, language)
        val format = checkNotNull(MatroskaFiles.extract(extractor, file).trackOutputs.get(1).lastFormat)
        return format.chapters().map { it.startTimeMs to it.title?.value }
    }

    private fun Format.chapters(): List<ContainerChapter> {
        val metadata = metadata ?: return emptyList()
        return (0 until metadata.length()).map(metadata::get).filterIsInstance<ContainerChapter>()
    }

    @Test
    fun `chapters with and without names reach the track's format, after the tracks and before the clusters`() {
        val list =
            chapters(
                edition(
                    atom(0, display("Opening")),
                    atom(300),
                    atom(600, display("The Heist")),
                    atom(900, display(" ")),
                )
            )

        assertEquals(
            listOf(0L to "Opening", 300_000L to null, 600_000L to "The Heist", 900_000L to null),
            chaptersOf(list),
        )
    }

    @Test
    fun `the default edition is shown, wherever it stands`() {
        val list =
            chapters(
                edition(atom(0, display("Theatrical")), atom(100, display("Theatrical 2"))),
                edition(atom(0, display("Extended")), atom(200, display("Extended 2")), default = true),
            )

        assertEquals(listOf(0L to "Extended", 200_000L to "Extended 2"), chaptersOf(list))
    }

    @Test
    fun `without a default edition the first is shown`() {
        val list = chapters(edition(atom(0, display("First"))), edition(atom(0, display("Second"))))

        assertEquals(listOf(0L to "First"), chaptersOf(list))
    }

    @Test
    fun `hidden and disabled chapters are left out, and so are sub-chapters, which Media3 alone fails on`() {
        val list =
            chapters(
                edition(
                    atom(0, display("Shown"), children = listOf(atom(10, display("Inside")))),
                    atom(100, display("Hidden"), hidden = true),
                    atom(200, display("Disabled"), enabled = false),
                    atom(300, display("Also shown")),
                )
            )

        assertEquals(listOf(0L to "Shown", 300_000L to "Also shown"), chaptersOf(list))
    }

    @Test
    fun `the name is the one in the viewer's language, else the first`() {
        val list =
            chapters(
                edition(
                    atom(0, display("Opening", "eng"), display("Vorspann", "ger")),
                    atom(100, display("Générique", "fre")),
                    atom(200, display("The End", "eng"), display("Das Ende", "eng", bcp47 = "de-DE")),
                    atom(300, display("Untagged"), display("Ohne", "deu")),
                )
            )

        assertEquals(
            listOf(0L to "Vorspann", 100_000L to "Générique", 200_000L to "Das Ende", 300_000L to "Ohne"),
            chaptersOf(list, language = "deu"),
        )
        // A display that names no language is English, as the specification says.
        assertEquals("Untagged", chaptersOf(list, language = "eng")[3].second)
    }

    @Test
    fun `a file without chapters has none`() {
        assertEquals(emptyList<Pair<Long, String?>>(), chaptersOf(chapterList = null))
        assertEquals(emptyList<Pair<Long, String?>>(), chaptersOf(chapters(edition())))
    }

    @Test
    fun `a Dolby Vision profile 7 track is still converted with chapters in the file, and carries them`() {
        val frame = MatroskaFiles.lengthPrefixed(slice(TRAIL, 300), enhancement(), rpu)
        val file = MatroskaFiles.file(MatroskaFiles.dolbyVision7, frame, chapters(edition(atom(0, display("Opening")))))
        val matroska = ChapterReadingExtractorsFactory().createExtractors().first { it is MatroskaChapterExtractor }
        val player =
            PlayerExtractorsFactory({ arrayOf<Extractor>(matroska) }, DolbyVisionFormats.conversion())
                .createExtractors()
                .single()

        val video = MatroskaFiles.extract(player, file).trackOutputs.get(1)

        val format = checkNotNull(video.lastFormat)
        assertEquals("dvhe.08.06", format.codecs)
        assertNotNull(format.conversionToProfile81())
        assertEquals(listOf(0L to "Opening"), format.chapters().map { it.startTimeMs to it.title?.value })
        assertArrayEquals(unit(slice(TRAIL, 300), convertedRpu), video.getSampleData(0))
    }

    @Test
    @Suppress("DEPRECATION") // Media3 still sets this on the factory, so it must still reach the Matroska extractor.
    fun `Matroska is read with chapters and set up as Media3 sets up its own`() {
        val file = MatroskaFiles.file(MatroskaFiles.subrip, "Hello".toByteArray())
        fun subtitlesWith(transcoding: Boolean?): String? {
            val factory = ChapterReadingExtractorsFactory()
            transcoding?.let(factory::experimentalSetTextTrackTranscodingEnabled)
            val matroska = factory.createExtractors().single { it is MatroskaExtractor }
            assertTrue(matroska is MatroskaChapterExtractor)
            return MatroskaFiles.extract(matroska, file).trackOutputs.get(1).lastFormat?.sampleMimeType
        }

        assertEquals(MimeTypes.APPLICATION_MEDIA3_CUES, subtitlesWith(transcoding = null))
        assertEquals(MimeTypes.APPLICATION_SUBRIP, subtitlesWith(transcoding = false))
    }
}
