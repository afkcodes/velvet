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
 * The extractors [extractors] makes, with the tracks they find decorated where they meet the sample queue: every audio
 * and video track is measured by a [MeteredTrackOutput] registered with [meters], and each video track goes first
 * through a [Profile7TrackOutput], which converts Dolby Vision profile 7 to 8.1 where [conversion] says so (so what is
 * measured is what the decoder gets), and last through a [FrameRateTrackOutput], which gives a Matroska video whose
 * file declares no frame rate the one its samples show. Subtitle tracks get the player's own output, untouched; the
 * extractors themselves are unchanged.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
internal class PlayerExtractorsFactory(
    private val extractors: ExtractorsFactory,
    private val conversion: Profile7Conversion,
    private val meters: TrackMeters = TrackMeters(),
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
        Array(created.size) { PlayerExtractor(created[it], conversion, meters) }
}

/**
 * [extractor] as it is, but for the output it writes to; a seek starts its tracks' meters on a new run of media, and
 * the end of the file lets go what its video tracks hold back.
 */
@OptIn(UnstableApi::class)
private class PlayerExtractor(
    private val extractor: Extractor,
    private val conversion: Profile7Conversion,
    private val meters: TrackMeters,
) : Extractor {
    private var output: PlayerExtractorOutput? = null

    override fun sniff(input: ExtractorInput): Boolean = extractor.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = extractor.sniffFailureDetails

    override fun init(output: ExtractorOutput) {
        val decorated = PlayerExtractorOutput(output, conversion, meters)
        this.output = decorated
        extractor.init(decorated)
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        val result = extractor.read(input, seekPosition)
        if (result == Extractor.RESULT_END_OF_INPUT) output?.endOfInput()
        return result
    }

    override fun seek(position: Long, timeUs: Long) {
        output?.seek()
        extractor.seek(position, timeUs)
    }

    override fun release() = extractor.release()

    // Media3 tells extractors apart by this (an MP3 extractor is set up differently), so it sees the real one.
    override fun getUnderlyingImplementation(): Extractor = extractor.underlyingImplementation
}

/** The player's output, with each audio and video track's output decorated once. */
@OptIn(UnstableApi::class)
private class PlayerExtractorOutput(
    private val output: ExtractorOutput,
    private val conversion: Profile7Conversion,
    private val meters: TrackMeters,
) : ExtractorOutput {
    private val tracks = HashMap<Int, TrackOutput>()
    private val trackMeters = ArrayList<TrackMeter>()
    private val frameRates = ArrayList<FrameRateTrackOutput>()

    override fun track(id: Int, type: Int): TrackOutput =
        if (!MeteredTrackOutput.measures(type)) output.track(id, type) else tracks.getOrPut(id) { decorated(id, type) }

    private fun decorated(id: Int, type: Int): TrackOutput {
        val meter = meters.register(type).also { trackMeters += it }
        if (type != C.TRACK_TYPE_VIDEO) return MeteredTrackOutput(output.track(id, type), meter)
        val rated = FrameRateTrackOutput(output.track(id, type)).also { frameRates += it }
        return Profile7TrackOutput(MeteredTrackOutput(rated, meter), conversion)
    }

    override fun endTracks() = output.endTracks()

    override fun seekMap(seekMap: SeekMap) = output.seekMap(seekMap)

    fun seek() {
        trackMeters.forEach(TrackMeter::seek)
        frameRates.forEach(FrameRateTrackOutput::seek)
    }

    fun endOfInput() = frameRates.forEach(FrameRateTrackOutput::endOfInput)
}
