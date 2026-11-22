package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.VideoDiagnostics
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MS_PER_SECOND = 1_000L
private const val MEGABIT = 1_000_000.0
private const val TENTH_OF_A_MEGABIT = 10.0
private const val FRAME_RATE_TOLERANCE = 0.001f

/** The lines of the stats overlay: only what is known, in the order a viewer checks them. */
internal fun statsOf(diagnostics: PlaybackDiagnostics): List<StatRow> = buildList {
    addAll(videoRows(diagnostics.video))
    addAll(audioRows(diagnostics.audio))
    diagnostics.video?.decoderName?.let { add(StatRow("Video decoder", it)) }
    diagnostics.audio?.decoderName?.let { add(StatRow("Audio decoder", it)) }
    bitrateLine(diagnostics)?.let { add(StatRow("Bitrate", it)) }
    add(StatRow("Buffer", "${diagnostics.bufferedDurationMs / MS_PER_SECOND} s ahead"))
    add(StatRow("Dropped frames", diagnostics.droppedFrames.toString()))
    diagnostics.displayMode?.let {
        add(StatRow("Display", "${it.widthPx} × ${it.heightPx} at ${rateLabel(it.refreshRateHz)} Hz"))
    }
}

private fun videoRows(video: VideoDiagnostics?): List<StatRow> {
    video ?: return emptyList()
    val rate = video.frameRate?.let { " · ${rateLabel(it)} fps" }.orEmpty()
    return listOf(
        StatRow("Video", "${video.codec} · ${video.widthPx} × ${video.heightPx}$rate"),
        StatRow("HDR", hdrLabel(video.hdr, video.dolbyVisionProfile)),
    )
}

private fun audioRows(audio: AudioDiagnostics?): List<StatRow> {
    audio ?: return emptyList()
    val channels = audio.channels?.let { " · $it channels" }.orEmpty()
    val route =
        if (audio.isPassthrough) "sent to the receiver as ${audio.outputEncoding ?: "the stream's format"}"
        else "decoded to ${audio.outputEncoding ?: "PCM"}"
    return listOf(StatRow("Audio", "${audio.codec}$channels · $route"))
}

private fun hdrLabel(hdr: HdrFormat?, dolbyVisionProfile: String?): String =
    when (hdr) {
        null -> "SDR"
        HdrFormat.DOLBY_VISION -> "Dolby Vision" + (dolbyVisionProfile?.let { " profile $it" } ?: "")
        HdrFormat.HDR10 -> "HDR10"
        HdrFormat.HDR10_PLUS -> "HDR10+"
        HdrFormat.HLG -> "HLG"
    }

private fun bitrateLine(diagnostics: PlaybackDiagnostics): String? {
    val parts =
        listOfNotNull(
            diagnostics.currentBitrateBps?.let { "${megabits(it)} now" },
            diagnostics.averageBitrateBps?.let { "${megabits(it)} average" },
        )
    return parts.joinToString(" · ").ifEmpty { null }
}

private fun megabits(bitsPerSecond: Long): String {
    val value = bitsPerSecond / MEGABIT
    val text =
        if (value >= TENTH_OF_A_MEGABIT) value.roundToInt().toString() else String.format(Locale.ROOT, "%.1f", value)
    return "$text Mb/s"
}

/** 23.976, 24, 59.94, 60: whole rates without decimals, the others with the three that tell them apart. */
internal fun rateLabel(rate: Float): String =
    if (abs(rate - rate.roundToInt()) < FRAME_RATE_TOLERANCE) rate.roundToInt().toString()
    else String.format(Locale.ROOT, "%.3f", rate).trimEnd('0').trimEnd('.')
