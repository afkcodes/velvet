package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.dovi.LibDovi
import java.util.concurrent.atomic.AtomicLong

/** Turns the RPU of a Dolby Vision profile 7 frame into a profile 8.1 one. */
internal interface RpuConverter {
    /** The converter's name and version, for the stats, such as "libdovi 3.4.0". */
    val library: String

    /**
     * The UNSPEC62 NAL unit at [nal] from [offset] for [length] bytes, from its two-byte header on as it stands in the
     * frame, with its RPU made profile 8.1; null when it can't be converted.
     */
    fun toProfile81(nal: ByteArray, offset: Int, length: Int): ByteArray?
}

/** libdovi through Velvet's own bridge (`third_party/libdovi`), the converter the app plays with. */
internal class LibDoviConverter private constructor(override val library: String) : RpuConverter {
    override fun toProfile81(nal: ByteArray, offset: Int, length: Int): ByteArray? =
        LibDovi.convertRpu(nal, offset, length)

    companion object {
        /** Loads the library, once for the process; null where it can't be, such as on an ABI it isn't built for. */
        fun load(): RpuConverter? {
            if (!LibDovi.available()) return null
            val version: String? = LibDovi.version()
            return version?.let { LibDoviConverter("libdovi $it") }
        }
    }
}

/**
 * Marks the format of a track whose samples [Profile7TrackOutput] converts from Dolby Vision [fromProfile] to 8.1, so
 * the stats can say so. It rides in the format's metadata, which Media3 hands on untouched.
 */
internal data class ConvertedToProfile81(val fromProfile: Int, val library: String) : Metadata.Entry

/** The conversion a format says its samples went through, or null. */
@OptIn(UnstableApi::class)
internal fun Format.conversionToProfile81(): ConvertedToProfile81? {
    val metadata = metadata ?: return null
    return (0 until metadata.length()).firstNotNullOfOrNull { metadata[it] as? ConvertedToProfile81 }
}

/**
 * Plays Dolby Vision profile 7 as profile 8.1 where that is how this device shows it as Dolby Vision: decides, for each
 * video track the extractors find, whether [Profile7TrackOutput] converts its samples ([VideoRoute.CONVERT_TO_8_1]),
 * and holds the converter. One per player; asked on its loading thread.
 *
 * libdovi is loaded only for a track that needs it: profile 7, a Dolby Vision decoder here that takes profile 8 at the
 * stream's level, and a screen that shows Dolby Vision (on any other screen Media3 plays profile 8 through the HEVC
 * decoder, so converting would change nothing). Where it doesn't load, or after [giveUp], profile 7 plays its HDR10
 * base layer through [VideoRenderer], as before. [counts] tells the stats how it goes.
 */
@OptIn(UnstableApi::class)
internal class Profile7Conversion(
    decoders: () -> List<DolbyVisionDecoder>,
    private val screenShowsDolbyVision: () -> Boolean,
    loadConverter: () -> RpuConverter?,
    private val logger: Logger,
    val counts: ConversionCounts = ConversionCounts(),
) {
    private val dolbyVisionDecoders by lazy(decoders)
    private val converter by lazy {
        loadConverter().also { if (it == null) logger.debug(TAG, "libdovi is not available here; $BASE_LAYER_PLAYS") }
    }
    @Volatile private var gaveUp = false

    /** The converter for the samples of a track in [format], or null when they reach the decoder as they are. */
    fun converterFor(format: Format): RpuConverter? {
        // An encrypted track's samples can't be read, so it stays as it is.
        val stream = DolbyVisionStream.of(format).takeIf { format.drmInitData == null }
        val route = DolbyVisionFallback.route(stream, dolbyVisionDecoders, ::canConvert)
        if (stream?.profile == PROFILE_7) explain(route)
        return if (route == VideoRoute.CONVERT_TO_8_1) converter else null
    }

    // Says in the log why a profile 7 track plays as it does here; asks nothing that would load libdovi.
    private fun explain(route: VideoRoute) {
        val why =
            when (route) {
                VideoRoute.CONVERT_TO_8_1 -> "plays as 8.1, converted by ${converter?.library}"
                VideoRoute.AS_IS -> "plays as it is: a Dolby Vision decoder here takes it"
                VideoRoute.BASE_LAYER ->
                    "is not converted (Dolby Vision decoders here take profiles " +
                        "${dolbyVisionDecoders.flatMap { it.supports }.map { it.profile }.distinct().sorted()}; " +
                        "the screen shows Dolby Vision: ${screenShowsDolbyVision()}); $BASE_LAYER_PLAYS"
            }
        logger.debug(TAG, "profile 7 $why")
    }

    /**
     * Converts nothing more for this player, because of [reason] (such as "libdovi failed on 24 RPUs in a row"): a
     * track converted so far goes back to its base layer. Logged once.
     */
    fun giveUp(reason: String) {
        if (gaveUp) return
        gaveUp = true
        logger.warn(TAG, "$reason; $BASE_LAYER_PLAYS from the next key frame")
    }

    private fun canConvert(): Boolean = !gaveUp && screenShowsDolbyVision() && converter != null

    companion object {
        private const val TAG = "DolbyVision"
        private const val PROFILE_7 = 7
        private const val BASE_LAYER_PLAYS = "profile 7 plays its HDR10 base layer"

        /** The conversion as this device can do it: its decoders and screen, and libdovi from `third_party/libdovi`. */
        fun of(context: Context, logger: Logger, counts: ConversionCounts = ConversionCounts()): Profile7Conversion =
            Profile7Conversion(
                decoders = { DolbyVisionFallback.decodersOf(HardwareFirstSelector) },
                screenShowsDolbyVision = { HdrFormat.DOLBY_VISION in displayHdrFormats(context) },
                loadConverter = LibDoviConverter::load,
                logger = logger,
                counts = counts,
            )

        /**
         * The format a converted track is given: the same stream with its codec string saying profile 8 (`dvhe.07.06`
         * becomes `dvhe.08.06`), which is all a decoder is told of the profile (Media3 keeps no Dolby Vision
         * configuration in a track's initialization data), marked [ConvertedToProfile81] for the stats.
         */
        fun asProfile81(format: Format, library: String): Format {
            val codecs = format.codecs?.replace(profile7Codecs) { "${it.groupValues[1]}.08.${it.groupValues[2]}" }
            val mark = ConvertedToProfile81(fromProfile = PROFILE_7, library = library)
            val metadata = format.metadata?.copyWithAppendedEntries(mark) ?: Metadata(mark)
            return format.buildUpon().setCodecs(codecs).setMetadata(metadata).build()
        }

        private val profile7Codecs = Regex("""\b(dvhe|dvh1)\.07\.(\d{2})""")
    }
}

/**
 * How many frames [Profile7TrackOutput] wrote as profile 8.1 and how many of their RPUs libdovi could not convert,
 * since the last [reset]. Counted on the loading thread, read on the main one.
 */
internal class ConversionCounts {
    private val frames = AtomicLong()
    private val failed = AtomicLong()

    val framesConverted: Long
        get() = frames.get()

    val rpusFailed: Long
        get() = failed.get()

    /** One frame was written as profile 8.1, and its RPU became [rpu]. */
    fun count(rpu: RpuOutcome) {
        frames.incrementAndGet()
        if (rpu == RpuOutcome.FAILED) failed.incrementAndGet()
    }

    fun reset() {
        frames.set(0)
        failed.set(0)
    }
}
