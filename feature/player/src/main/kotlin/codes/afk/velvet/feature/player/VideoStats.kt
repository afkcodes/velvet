package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.DisplayModeInfo
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.HdrMastering
import codes.afk.velvet.core.playback.VideoDiagnostics
import java.util.Locale

private val FitNames =
    mapOf(
        PictureFit.Fit to "Fit",
        PictureFit.Fill to "Fill",
        PictureFit.Crop239 to "Crop 2.39",
        PictureFit.Stretch169 to "Stretch 16:9",
        PictureFit.Original to "Original",
    )

/**
 * The video's rows, in the order a viewer checks them: what the stream is, how it looks, what plays it and how it goes.
 * [display] is the mode the screen is in and [displayHdr] the HDR formats it takes.
 */
internal fun videoRows(video: VideoDiagnostics, display: DisplayModeInfo?, displayHdr: Set<HdrFormat>): List<StatRow> =
    listOfNotNull(
        StatRow("Codec", codecWords(video)),
        StatRow("Size", sizeWords(video)),
        frameRateRow(video, display),
        video.details.bitDepth?.let { StatRow("Bit depth", "$it-bit") },
        video.details.colour?.let { colour ->
            StatRow(
                "Colour",
                listOfNotNull(colour.primaries, colour.transfer, colour.range).joinToString(STAT_SEPARATOR),
            )
        },
        video.details.mastering?.let(::masteringRow),
        video.details.mastering?.let(::lightRow),
        StatRow("Picture", pictureLabel(video, displayHdr)),
        dolbyVisionRow(video),
        video.dolbyVisionConversion?.let {
            StatRow(
                "Converter",
                "${it.converter} · ${count(it.framesConverted)} frames · ${count(it.rpusFailed)} RPUs failed",
            )
        },
    ) + bitrateRows(video.bitrate, BitrateUnit.Megabits) + listOfNotNull(decoderRow(video), framesRow(video))

/** "HEVC Main 10 · Level 5.1 · hvc1.2.4.L153.B0". */
private fun codecWords(video: VideoDiagnostics): String {
    val details = video.details
    return listOfNotNull(
            listOfNotNull(video.codec, details.profile).joinToString(" "),
            details.level?.let { "Level $it" },
            details.tier?.let { "$it tier" },
            details.codecString,
        )
        .joinToString(STAT_SEPARATOR)
}

/** "3840 × 2160 · PAR 1.333 · shown 2400 × 1350 (Fill)". */
private fun sizeWords(video: VideoDiagnostics): String =
    listOfNotNull(
            "${video.widthPx} × ${video.heightPx}",
            video.details.pixelAspectRatio?.let { "PAR ${String.format(Locale.ROOT, "%.3f", it)}" },
            video.shown?.let { "shown ${it.widthPx} × ${it.heightPx} (${FitNames.getValue(it.fit)})" },
        )
        .joinToString(STAT_SEPARATOR)

private fun frameRateRow(video: VideoDiagnostics, display: DisplayModeInfo?): StatRow? {
    val rate = video.frameRate?.let { rateLabel(it) }
    val screen = display?.let { "display ${rateLabel(it.refreshRateHz)} Hz" }
    return listOfNotNull(rate, screen).takeIf { it.isNotEmpty() }?.let { StatRow("Frame rate", it.joinToString(" · ")) }
}

/** "1000 nits max · < 1 min": Media3 keeps the mastering light in whole nits, so a black of 0 is under half a nit. */
private fun masteringRow(mastering: HdrMastering): StatRow? {
    val max = mastering.maxNits ?: return null
    val min = mastering.minNits?.let { if (it == 0) "< 1" else "$it" }
    return StatRow("Mastering", listOfNotNull("$max nits max", min?.let { "$it min" }).joinToString(STAT_SEPARATOR))
}

/** "MaxCLL 1400 · MaxFALL 400". */
private fun lightRow(mastering: HdrMastering): StatRow? =
    listOfNotNull(
            mastering.maxContentLight?.let { "MaxCLL $it" },
            mastering.maxFrameAverageLight?.let { "MaxFALL $it" },
        )
        .takeIf { it.isNotEmpty() }
        ?.let { StatRow("Light", it.joinToString(STAT_SEPARATOR)) }

/** "profile 8.1 · level 6". */
private fun dolbyVisionRow(video: VideoDiagnostics): StatRow? =
    listOfNotNull(
            video.dolbyVisionProfile?.let { "profile $it" },
            video.details.dolbyVisionLevel?.let { "level $it" },
        )
        .takeIf { it.isNotEmpty() && video.hdr == HdrFormat.DOLBY_VISION }
        ?.let { StatRow("Dolby Vision", it.joinToString(STAT_SEPARATOR)) }

/** "c2.qti.hevc.decoder · hardware · 38 ms to start". */
private fun decoderRow(video: VideoDiagnostics): StatRow? {
    val name = video.decoderName ?: return null
    val decoder = video.decoder
    val kind = decoder?.hardware?.let { if (it) "hardware" else "software" }
    val start = decoder?.initMs?.let { "$it ms to start" }
    return StatRow("Decoder", listOfNotNull(name, kind, start).joinToString(STAT_SEPARATOR))
}

/** "41,232 shown · 7 dropped (4 in a row) · 2 skipped". */
private fun framesRow(video: VideoDiagnostics): StatRow? {
    val frames = video.frames ?: return null
    val inARow = frames.mostDroppedInARow.takeIf { frames.dropped > 0 }?.let { " ($it in a row)" }.orEmpty()
    return StatRow(
        "Frames",
        "${count(frames.rendered)} shown · ${count(frames.dropped)} dropped$inARow · ${count(frames.skipped)} skipped",
    )
}
