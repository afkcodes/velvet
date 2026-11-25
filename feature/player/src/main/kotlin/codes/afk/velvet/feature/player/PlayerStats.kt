package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.VideoDiagnostics
import codes.afk.velvet.core.playback.dolbyVisionBaseLayer
import codes.afk.velvet.core.playback.hdrShownOn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MS_PER_SECOND = 1_000L
private const val MEGABIT = 1_000_000.0
private const val TENTH_OF_A_MEGABIT = 10.0
private const val FRAME_RATE_TOLERANCE = 0.001f
private const val ROUTE = " → "
private val ChannelLayouts = mapOf(1 to "mono", 2 to "stereo", 6 to "5.1", 8 to "7.1")

/**
 * The lines of the stats overlay: only what is known, in the order a viewer checks them. [unplayableAudio] names the
 * audio formats when none of them can play here (the engine's `PlayerState.unplayableAudio`).
 */
internal fun statsOf(diagnostics: PlaybackDiagnostics, unplayableAudio: List<String> = emptyList()): List<StatRow> =
    buildList {
        addAll(videoRows(diagnostics))
        addAll(audioRows(diagnostics.audio, unplayableAudio))
        diagnostics.video?.decoderName?.let { add(StatRow("Video decoder", it)) }
        diagnostics.video?.dolbyVisionConversion?.let { add(StatRow("Converter", it.converter)) }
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

/**
 * The sound's way out, as far as it is known: "E-AC-3 5.1 → FFmpeg → stereo", "AAC stereo → platform decoder → stereo",
 * "TrueHD 7.1 → sent to the receiver as TrueHD", or "DTS:X → no decoder here → no sound".
 */
private fun audioRows(audio: AudioDiagnostics?, unplayable: List<String>): List<StatRow> {
    val steps =
        when {
            audio != null -> wayOut(audio)
            unplayable.isNotEmpty() -> listOf(unplayable.joinToString(", "), "no decoder here", "no sound")
            else -> return emptyList()
        }
    return listOf(StatRow("Audio", steps.joinToString(ROUTE)))
}

/** The stream, then who decodes it and what reaches the output, or the receiver it is sent to. */
private fun wayOut(audio: AudioDiagnostics): List<String> {
    val stream = listOfNotNull(audio.codec, audio.channels?.let(::channelLayout)).joinToString(" ")
    val onward =
        if (audio.isPassthrough) {
            listOf("sent to the receiver as ${audio.outputEncoding}")
        } else {
            listOfNotNull(
                audio.decoderName?.let { if (audio.isFfmpeg) "FFmpeg" else "platform decoder" },
                audio.outputChannels?.let(::channelLayout),
            )
        }
    return listOf(stream) + onward
}

private fun channelLayout(channels: Int): String = ChannelLayouts[channels] ?: "$channels channels"

/**
 * The picture's dynamic range and what this screen shows of it: "HDR10" when the screen takes it as it is, "Dolby
 * Vision 8.1 → HDR10" when the player falls back to what the screen accepts, "... → SDR" when it has to tone-map. A
 * Dolby Vision stream no Dolby Vision decoder plays says so: "Dolby Vision 7 → HDR10 base layer", and one converted for
 * a decoder that does says that: "Dolby Vision 7 → 8.1 (converted)".
 */
private fun pictureLabel(video: VideoDiagnostics, display: Set<HdrFormat>): String {
    val stream = hdrLabel(video.hdr, video.dolbyVisionProfile)
    val conversion = video.dolbyVisionConversion
    return when {
        video.hdr == null -> stream
        video.baseLayerOnly && video.hdr == HdrFormat.DOLBY_VISION -> baseLayerLabel(stream, video, display)
        else -> {
            val played = if (conversion == null) stream else "$stream$ROUTE${conversion.toProfile} (converted)"
            val shown = hdrShownOn(video.hdr, video.dolbyVisionProfile, display)
            if (shown == video.hdr) played else "$played$ROUTE${hdrLabel(shown, null)}"
        }
    }
}

private fun baseLayerLabel(stream: String, video: VideoDiagnostics, display: Set<HdrFormat>): String {
    val base = dolbyVisionBaseLayer(video.dolbyVisionProfile)
    val shown = hdrShownOn(video.hdr, video.dolbyVisionProfile, display, baseLayerOnly = true)
    val label = "$stream$ROUTE${hdrLabel(base, null)} base layer"
    return if (shown == base) label else "$label$ROUTE${hdrLabel(shown, null)}"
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
