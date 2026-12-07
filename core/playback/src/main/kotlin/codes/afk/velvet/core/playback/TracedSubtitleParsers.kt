package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleParser
import codes.afk.velvet.core.common.traced

/**
 * [parsers], each parse traced as `media.subtitle.parse` with its format (`application/pgs`). While the extractors read
 * a file, Media3 parses a subtitle track's samples into cues and encodes them for the sample queue, and a picture cue
 * (PGS, VobSub, DVB) is compressed to PNG there (`Cue.toSerializableBundle`, `Bitmap.compress`), inside the parse: the
 * title page's warm-up and the player both pay it, and a trace shows it here. Nothing else changes: every call goes to
 * [parsers] and their parsers.
 */
@OptIn(UnstableApi::class)
internal class TracedSubtitleParsers(private val parsers: SubtitleParser.Factory) : SubtitleParser.Factory {
    override fun supportsFormat(format: Format): Boolean = parsers.supportsFormat(format)

    override fun getCueReplacementBehavior(format: Format): Int = parsers.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser =
        TracedParser(parsers.create(format), "media.subtitle.parse ${format.sampleMimeType}")
}

/** [parser], each parse traced as [label]. */
@OptIn(UnstableApi::class)
private class TracedParser(private val parser: SubtitleParser, private val label: String) : SubtitleParser {
    override fun parse(
        data: ByteArray,
        offset: Int,
        length: Int,
        outputOptions: SubtitleParser.OutputOptions,
        output: Consumer<CuesWithTiming>,
    ) = traced(label) { parser.parse(data, offset, length, outputOptions, output) }

    override fun parse(data: ByteArray, outputOptions: SubtitleParser.OutputOptions, output: Consumer<CuesWithTiming>) =
        traced(label) { parser.parse(data, outputOptions, output) }

    override fun parseToLegacySubtitle(data: ByteArray, offset: Int, length: Int): Subtitle =
        traced(label) { parser.parseToLegacySubtitle(data, offset, length) }

    override fun reset() = parser.reset()

    override fun getCueReplacementBehavior(): Int = parser.cueReplacementBehavior
}
