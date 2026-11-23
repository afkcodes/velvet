package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.VideoDiagnostics
import codes.afk.velvet.core.playback.hdrShownOn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MS_PER_SECOND = 1_000L
private const val MEGABIT = 1_000_000.0
private const val TENTH_OF_A_MEGABIT = 10.0
private const val FRAME_RATE_TOLERANCE = 0.001f

/** The lines of the stats overlay: only what is known, in the order a viewer checks them. */
internal fun statsOf(diagnostics: PlaybackDiagnostics): List<StatRow> = buildList {
    addAll(videoRows(diagnostics))
    addAll(audioRows(diagnostics.audio))
    diagnostics.video?.decoderName?.let { add(StatRow("Video decoder", it)) }
    diagnostics.audio?.decoderName?.let { add(StatRow("Audio decoder", it)) }
    bitrateLine(diagnostics)?.let { add(StatRow("Bitrate", it)) }
    add(StatRow("Buffer", "${diagnostics.bufferedDurationMs / MS_PER_SECOND} s ahead"))
    add(StatRow("Dropped", "${diagnostics.droppedFrames} frames"))
}

private fun videoRows(diagnostics: PlaybackDiagnostics): List<StatRow> {
    val video = diagnostics.video ?: return emptyList()
    val display = diagnostics.displayMode
    val rate = video.frameRate?.let { rateLabel(it) }
    val screen = display?.let { "display ${rateLabel(it.refreshRateHz)} Hz" }
    return listOfNotNull(
        StatRow("Video", "${video.codec} · ${video.widthPx} × ${video.heightPx}"),
        StatRow("Picture", pictureLabel(video, diagnostics.displayHdrFormats)),
        listOfNotNull(rate, screen).takeIf { it.isNotEmpty() }?.let { StatRow("Frame rate", it.joinToString(" · ")) },
        display?.let { StatRow("Display", "${it.widthPx} × ${it.heightPx} at ${rateLabel(it.refreshRateHz)} Hz") },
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

/**
 * The picture's dynamic range and what this screen shows of it: "HDR10" when the screen takes it as it is, "Dolby
 * Vision 8.1 → HDR10" when the player falls back to what the screen accepts, "... → SDR" when it has to tone-map.
 */
private fun pictureLabel(video: VideoDiagnostics, display: Set<HdrFormat>): String {
    val stream = hdrLabel(video.hdr, video.dolbyVisionProfile)
    if (video.hdr == null) return stream
    val shown = hdrShownOn(video.hdr, video.dolbyVisionProfile, display)
    return if (shown == video.hdr) stream else "$stream → ${hdrLabel(shown, null)}"
}

private fun hdrLabel(hdr: HdrFormat?, dolbyVisionProfile: String?): String =
    when (hdr) {
        null -> "SDR"
        HdrFormat.DOLBY_VISION -> "Dolby Vision" + (dolbyVisionProfile?.let { " $it" } ?: "")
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
