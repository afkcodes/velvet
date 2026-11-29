package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.AudioDevice
import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.AudioOutputDetails
import codes.afk.velvet.core.playback.Downmixer

private val DeviceNames =
    mapOf(
        AudioDevice.SPEAKER to "Speaker",
        AudioDevice.WIRED to "Wired",
        AudioDevice.BLUETOOTH to "Bluetooth",
        AudioDevice.USB to "USB",
        AudioDevice.HDMI to "HDMI",
        AudioDevice.HDMI_ARC to "HDMI ARC",
        AudioDevice.HDMI_EARC to "HDMI eARC",
    )

/**
 * The sound's rows: the track, its codec, channels and bitrate; its way out; who decodes it, how the output was opened,
 * what it plays on and how often it ran dry. [unplayable] names the audio formats when none can play here, and then the
 * way out is all there is to say.
 */
internal fun audioRows(audio: AudioDiagnostics?, unplayable: List<String>): List<StatRow> =
    when {
        audio != null -> playingRows(audio)
        unplayable.isNotEmpty() ->
            listOf(StatRow("Way out", listOf(unplayable.joinToString(", "), "no decoder here", "no sound").route()))
        else -> emptyList()
    }

private fun playingRows(audio: AudioDiagnostics): List<StatRow> =
    listOfNotNull(trackRow(audio), StatRow("Codec", codecWords(audio)), channelsRow(audio)) +
        bitrateRows(audio.bitrate, BitrateUnit.Kilobits) +
        listOfNotNull(
            StatRow("Way out", wayOut(audio).route()),
            audio.decoderName?.let { StatRow("Decoder", "$it · ${if (audio.isFfmpeg) "FFmpeg" else "platform"}") },
            audio.output?.let { StatRow("Output", outputWords(audio, it)) },
            audio.device?.let { StatRow("Device", DeviceNames.getValue(it)) },
            StatRow("Underruns", count(audio.underruns)).takeIf { audio.output != null },
        )

private fun List<String>.route(): String = joinToString(STAT_ROUTE)

/** "English · “Surround 7.1” · 2 of 6". */
private fun trackRow(audio: AudioDiagnostics): StatRow? {
    val track = audio.track ?: return null
    val parts =
        listOfNotNull(
            track.language,
            track.title?.let { "“$it”" },
            track.place?.let { "${it.number} of ${it.count}" },
        )
    return parts.takeIf { it.isNotEmpty() }?.let { StatRow("Track", it.joinToString(STAT_SEPARATOR)) }
}

/** "Dolby Digital Plus Atmos · E-AC-3 JOC": the codec as the box names it, then as engineers do. */
private fun codecWords(audio: AudioDiagnostics): String {
    val track = audio.track
    val name = track?.codecName?.let { if (track.atmos) "$it Atmos" else it }
    return listOfNotNull(name, audio.codec.takeIf { it != track?.codecName }).joinToString(STAT_SEPARATOR)
}

/** "5.1 (6 ch) · 48 kHz · 24-bit". */
private fun channelsRow(audio: AudioDiagnostics): StatRow? =
    listOfNotNull(
            audio.channels?.let { "${channelLayout(it)} ($it ch)" },
            audio.sampleRateHz?.let(::kilohertz),
            audio.track?.bitDepth?.let { "$it-bit" },
        )
        .takeIf { it.isNotEmpty() }
        ?.let { StatRow("Channels", it.joinToString(STAT_SEPARATOR)) }

/**
 * The sound's way out, as far as it is known: "E-AC-3 5.1 → FFmpeg → stereo, mixed by Velvet", "AAC stereo → platform
 * decoder → stereo", "TrueHD 7.1 → sent to the receiver as TrueHD", and what a device's own Dolby decoder makes of an
 * Atmos track: "Dolby Digital Plus Atmos → the device's Dolby decoder → 7.1.4, played by the system" (#96). What comes
 * out is named as it was opened ("7.1.4"), and never "stereo" when the system's own processing takes every channel.
 */
private fun wayOut(audio: AudioDiagnostics): List<String> {
    val onward =
        if (audio.isPassthrough) {
            listOf("sent to the receiver as ${audio.outputEncoding}")
        } else {
            listOfNotNull(audio.decoderName?.let { decoderWords(audio) }, reachingWords(audio))
        }
    return listOf(streamWords(audio)) + onward
}

/**
 * "E-AC-3 5.1"; an Atmos track whose decoder rendered more than its bed, by what came through: "Dolby Digital Plus
 * Atmos". A decoder that plays the bed alone (FFmpeg) leaves the objects out, and the track is its codec and its bed.
 */
private fun streamWords(audio: AudioDiagnostics): String {
    val track = audio.track
    if (audio.widerThanTrack && track?.atmos == true) {
        return "${track.codecName ?: audio.codec.removeSuffix(JOC)} Atmos"
    }
    return listOfNotNull(audio.codec, audio.channels?.let(::channelLayout)).joinToString(" ")
}

private const val JOC = " JOC"

private fun decoderWords(audio: AudioDiagnostics): String =
    when {
        audio.isFfmpeg -> "FFmpeg"
        audio.isDolbyDecoder -> "the device's Dolby decoder"
        else -> "platform decoder"
    }

/** What reaches the device: "stereo, mixed by Velvet", "7.1.4, played by the system"; null before the output opens. */
private fun reachingWords(audio: AudioDiagnostics): String? {
    val channels = audio.outputChannels ?: return null
    // Mixed down by the system, the device's channels reach it; otherwise those the output was opened for.
    val layout =
        if (audio.mixedDownBy == Downmixer.SYSTEM) channelLayout(channels)
        else audio.outputLayout ?: channelLayout(channels)
    return listOfNotNull(layout, audio.mixedDownBy?.let(MixedBy::getValue)).joinToString(", ")
}

private val MixedBy =
    mapOf(
        Downmixer.VELVET to "mixed by Velvet",
        Downmixer.SYSTEM to "mixed by the system",
        Downmixer.SYSTEM_PROCESSING to "played by the system",
    )

/** "PCM 16-bit · 48 kHz · stereo", with "passthrough", "offload" or "tunneled" when the output is so. */
private fun outputWords(audio: AudioDiagnostics, output: AudioOutputDetails): String =
    listOfNotNull(
            audio.outputEncoding,
            kilohertz(output.sampleRateHz),
            audio.outputLayout ?: channelLayout(output.channels),
            "passthrough".takeIf { audio.isPassthrough },
            "offload".takeIf { output.offload },
            "tunneled".takeIf { output.tunneling },
        )
        .joinToString(STAT_SEPARATOR)
