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
 * decoder → stereo", "TrueHD 7.1 → sent to the receiver as TrueHD".
 */
private fun wayOut(audio: AudioDiagnostics): List<String> {
    val stream = listOfNotNull(audio.codec, audio.channels?.let(::channelLayout)).joinToString(" ")
    val onward =
        if (audio.isPassthrough) {
            listOf("sent to the receiver as ${audio.outputEncoding}")
        } else {
            listOfNotNull(
                audio.decoderName?.let { if (audio.isFfmpeg) "FFmpeg" else "platform decoder" },
                audio.outputChannels?.let { channels ->
                    listOfNotNull(channelLayout(channels), audio.mixedDownBy?.let(MixedBy::getValue)).joinToString(", ")
                },
            )
        }
    return listOf(stream) + onward
}

private val MixedBy = mapOf(Downmixer.VELVET to "mixed by Velvet", Downmixer.SYSTEM to "mixed by the system")

/** "PCM 16-bit · 48 kHz · stereo", with "passthrough", "offload" or "tunneled" when the output is so. */
private fun outputWords(audio: AudioDiagnostics, output: AudioOutputDetails): String =
    listOfNotNull(
            audio.outputEncoding,
            kilohertz(output.sampleRateHz),
            channelLayout(output.channels),
            "passthrough".takeIf { audio.isPassthrough },
            "offload".takeIf { output.offload },
            "tunneled".takeIf { output.tunneling },
        )
        .joinToString(STAT_SEPARATOR)
