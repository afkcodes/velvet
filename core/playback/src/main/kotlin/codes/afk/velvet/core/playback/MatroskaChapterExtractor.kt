package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.EbmlProcessor
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import java.util.Locale

/**
 * Media3's Matroska extractor, with the chapter list read by Velvet ([MatroskaChapterReader]): Media3's own reading
 * mixes every edition, ignores the enabled flag and the display languages, and fails on sub-chapters. Every element of
 * the Chapters element goes to the reader and none to Media3; at its end the chapters chosen are handed to Media3's
 * chapter list through the hooks it keeps for subclasses, so they reach every track's format as Media3's `Chapter`
 * entries, the way MP4's chapters do, and the player reads them from there.
 *
 * Each video track's format is also given the frame rate its DefaultDuration declares. Media3 reads that only to time
 * laced frames, so its formats have no rate and the display could not be matched to a Matroska film (#151). mkvmerge
 * and ffmpeg write it for every video track whose rate they know; for one without it, the player's output tells the
 * rate from the samples' times ([FrameRateTrackOutput]). Everything else, the tracks, the samples and what is decorated
 * around them, is Media3's as it was.
 *
 * Chapters usually stand before the clusters, where the tracks' formats are sent from. A file that keeps them only
 * after its clusters, or that sends its formats before them, shows none, as with Media3's own reading.
 */
@OptIn(UnstableApi::class)
internal class MatroskaChapterExtractor(
    subtitleParserFactory: SubtitleParser.Factory,
    flags: Int,
    viewerLanguage: String?,
) : MatroskaExtractor(subtitleParserFactory, flags) {
    private val chapters = MatroskaChapterReader(viewerLanguage)

    override fun getElementType(id: Int): Int =
        when (id) {
            in MatroskaChapterReader.INTEGERS -> EbmlProcessor.ELEMENT_TYPE_UNSIGNED_INT
            in MatroskaChapterReader.STRINGS -> EbmlProcessor.ELEMENT_TYPE_STRING
            else -> super.getElementType(id)
        }

    override fun startMasterElement(id: Int, contentPosition: Long, contentSize: Long) {
        if (MatroskaChapterReader.reads(id)) chapters.start(id)
        else super.startMasterElement(id, contentPosition, contentSize)
    }

    override fun endMasterElement(id: Int) {
        when {
            MatroskaChapterReader.reads(id) -> chapters.end(id)?.let(::publish)
            id == TRACK_ENTRY -> {
                val track = getCurrentTrack(id)
                super.endMasterElement(id)
                track.declareFrameRate()
            }
            else -> super.endMasterElement(id)
        }
    }

    override fun integerElement(id: Int, value: Long) {
        if (MatroskaChapterReader.reads(id)) chapters.integer(id, value) else super.integerElement(id, value)
    }

    override fun stringElement(id: Int, value: String) {
        if (MatroskaChapterReader.reads(id)) chapters.string(id, value) else super.stringElement(id, value)
    }

    /**
     * Hands [chosen] to Media3's chapter list as its own reading would, one atom at a time, then ends the edition,
     * which puts them on the formats of the tracks already read (the rest take them as they are read).
     */
    private fun publish(chosen: List<MatroskaChapter>) {
        if (chosen.isEmpty()) return
        chosen.forEachIndexed { index, chapter ->
            super.startMasterElement(
                MatroskaChapterReader.CHAPTER_ATOM,
                C.INDEX_UNSET.toLong(),
                C.LENGTH_UNSET.toLong(),
            )
            with(getCurrentChapter(MatroskaChapterReader.CHAPTER_ATOM)) {
                // Media3 keeps a chapter by its uid, and only one that is not 0.
                uid = index + 1L
                timeStartNs = chapter.startNs
                chapter.title?.let { chapString = it }
            }
            super.endMasterElement(MatroskaChapterReader.CHAPTER_ATOM)
        }
        super.endMasterElement(MatroskaChapterReader.EDITION_ENTRY)
    }

    /**
     * Gives a video track's format the frame rate its DefaultDuration declares (the nanoseconds of each frame), as
     * Media3 builds the format without one. Every format Media3 sends for the track is this one, with what it adds.
     */
    private fun Track.declareFrameRate() {
        // Media3 declares it never null, but leaves it so for a codec it doesn't play.
        val format: Format? = format
        if (format == null) return
        val declared = type == C.TRACK_TYPE_VIDEO && defaultSampleDurationNs > 0
        if (!declared || format.frameRate != Format.NO_VALUE.toFloat()) return
        this.format = format.buildUpon().setFrameRate(NS_PER_SECOND / defaultSampleDurationNs).build()
    }
}

/** A Matroska track entry, in which a track's DefaultDuration is given. */
private const val TRACK_ENTRY = 0xAE
private const val NS_PER_SECOND = 1e9f

/**
 * Media3's extractors as [extractors] makes them, but for Matroska, which is a [MatroskaChapterExtractor] set up as
 * Media3 sets up its own (the subtitle parser, whether subtitles are parsed while extracting, HAGC metadata): what
 * Media3 configures is passed on to [extractors] and kept for it. [viewerLanguage] is the language chapter names are
 * chosen in, a three-letter code: the device's, as the viewer reads the app in it. Subtitles are parsed by Media3's
 * parsers with each parse traced ([TracedSubtitleParsers]), for Matroska and every other container alike.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
internal class ChapterReadingExtractorsFactory(
    private val extractors: ExtractorsFactory = DefaultExtractorsFactory(),
    private val viewerLanguage: () -> String? = { LanguageCodes.normalize(Locale.getDefault().language) },
) : ExtractorsFactory {
    @Volatile
    private var subtitleParserFactory: SubtitleParser.Factory = TracedSubtitleParsers(DefaultSubtitleParserFactory())
    @Volatile private var transcodeText = true
    @Volatile private var parseHagcMetadata = true

    // The parsers Media3's own factory starts with, traced.
    init {
        extractors.setSubtitleParserFactory(subtitleParserFactory)
    }

    override fun createExtractors(): Array<Extractor> = withChapters(extractors.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        withChapters(extractors.createExtractors(uri, responseHeaders))

    @Deprecated("Media3 deprecates it but still calls it to parse subtitles while extracting.")
    @Suppress("DEPRECATION") // Forwarded as long as Media3 calls it.
    override fun experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled: Boolean): ExtractorsFactory =
        apply {
            transcodeText = textTrackTranscodingEnabled
            extractors.experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled)
        }

    override fun setSubtitleParserFactory(subtitleParserFactory: SubtitleParser.Factory): ExtractorsFactory = apply {
        val traced = TracedSubtitleParsers(subtitleParserFactory)
        this.subtitleParserFactory = traced
        extractors.setSubtitleParserFactory(traced)
    }

    override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecs: Int): ExtractorsFactory = apply {
        extractors.experimentalSetCodecsToParseWithinGopSampleDependencies(codecs)
    }

    override fun setParseHagcMetadata(parseHagcMetadata: Boolean): ExtractorsFactory = apply {
        this.parseHagcMetadata = parseHagcMetadata
        extractors.setParseHagcMetadata(parseHagcMetadata)
    }

    private fun withChapters(created: Array<Extractor>): Array<Extractor> =
        Array(created.size) { if (created[it] is MatroskaExtractor) matroska() else created[it] }

    // The flags Media3's default factory gives its Matroska extractor for the same settings.
    private fun matroska(): Extractor {
        val text = if (transcodeText) 0 else MatroskaExtractor.FLAG_EMIT_RAW_SUBTITLE_DATA
        val hagc = if (parseHagcMetadata) 0 else MatroskaExtractor.FLAG_DISABLE_HAGC_METADATA
        return MatroskaChapterExtractor(subtitleParserFactory, text or hagc, viewerLanguage())
    }
}
