package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SniffFailure
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.SubtitleParser

/**
 * The extractors [extractors] makes, each with the video tracks it finds handed to a [Profile7TrackOutput], which
 * converts Dolby Vision profile 7 to 8.1 where [conversion] says so. Every other track gets the player's own output,
 * untouched; the extractors themselves are unchanged.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
internal class DolbyVisionExtractorsFactory(
    private val extractors: ExtractorsFactory,
    private val conversion: Profile7Conversion,
) : ExtractorsFactory {
    override fun createExtractors(): Array<Extractor> = decorated(extractors.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        decorated(extractors.createExtractors(uri, responseHeaders))

    // Media3's media source factory configures the extractors through these; they belong to the factory it decorates.

    @Deprecated("Media3 deprecates it but still calls it to parse subtitles while extracting.")
    @Suppress("DEPRECATION") // Forwarded as long as Media3 calls it.
    override fun experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled: Boolean): ExtractorsFactory =
        apply {
            extractors.experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled)
        }

    override fun setSubtitleParserFactory(subtitleParserFactory: SubtitleParser.Factory): ExtractorsFactory = apply {
        extractors.setSubtitleParserFactory(subtitleParserFactory)
    }

    override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecs: Int): ExtractorsFactory = apply {
        extractors.experimentalSetCodecsToParseWithinGopSampleDependencies(codecs)
    }

    override fun setParseHagcMetadata(parseHagcMetadata: Boolean): ExtractorsFactory = apply {
        extractors.setParseHagcMetadata(parseHagcMetadata)
    }

    private fun decorated(created: Array<Extractor>): Array<Extractor> =
        Array(created.size) { DolbyVisionExtractor(created[it], conversion) }
}

/** [extractor] as it is, but for the output it writes to. */
@OptIn(UnstableApi::class)
private class DolbyVisionExtractor(private val extractor: Extractor, private val conversion: Profile7Conversion) :
    Extractor {
    override fun sniff(input: ExtractorInput): Boolean = extractor.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = extractor.sniffFailureDetails

    override fun init(output: ExtractorOutput) = extractor.init(DolbyVisionOutput(output, conversion))

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int = extractor.read(input, seekPosition)

    override fun seek(position: Long, timeUs: Long) = extractor.seek(position, timeUs)

    override fun release() = extractor.release()

    // Media3 tells extractors apart by this (an MP3 extractor is set up differently), so it sees the real one.
    override fun getUnderlyingImplementation(): Extractor = extractor.underlyingImplementation
}

/** The player's output, with each video track's output decorated once. */
@OptIn(UnstableApi::class)
private class DolbyVisionOutput(private val output: ExtractorOutput, private val conversion: Profile7Conversion) :
    ExtractorOutput {
    private val videoTracks = HashMap<Int, TrackOutput>()

    override fun track(id: Int, type: Int): TrackOutput =
        if (type != C.TRACK_TYPE_VIDEO) output.track(id, type)
        else videoTracks.getOrPut(id) { Profile7TrackOutput(output.track(id, type), conversion) }

    override fun endTracks() = output.endTracks()

    override fun seekMap(seekMap: SeekMap) = output.seekMap(seekMap)
}
