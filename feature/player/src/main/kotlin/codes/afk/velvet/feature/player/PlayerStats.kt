package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.playback.DeviceDiagnostics
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.SourceDiagnostics
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.toImmutableList

private const val MS_PER_SECOND = 1_000L

/**
 * What the stats tell besides the engine's diagnostics: the audio formats that can't play here ([unplayableAudio], the
 * engine's `PlayerState.unplayableAudio`), the length, the release playing, the viewer's tuning, whether the display is
 * matched to the frame rate (Settings), the speed the connection in use usually sustains ([usualSpeed], what ranking
 * weighs releases against), the last step down to a lighter release ([steppedDown]) and how many chapters the file has
 * ([chapters]); each left out when not known.
 */
internal data class StatsContext(
    val unplayableAudio: List<String> = emptyList(),
    val durationMs: Long? = null,
    val about: ReleaseAboutUi? = null,
    val tuning: TuningUi = TuningUi(),
    val matchFrameRate: Boolean? = null,
    val usualSpeed: ConnectionSpeed? = null,
    val steppedDown: SteppedDown? = null,
    val chapters: Int = 0,
)

/**
 * The stats for nerds in their sections, in the order a viewer checks them: the picture, the sound, the subtitles,
 * where it comes from, the connection, and the screen and device. Only what is known: a section with nothing known is
 * left out, and so is every row.
 */
internal fun statsOf(diagnostics: PlaybackDiagnostics, context: StatsContext = StatsContext()): List<StatSection> {
    val display = diagnostics.display
    return listOfNotNull(
        section("Video", diagnostics.video?.let { videoRows(it, display.mode, display.hdrFormats) }.orEmpty()),
        section("Audio", audioRows(diagnostics.audio, context.unplayableAudio)),
        section("Subtitles", subtitleRows(diagnostics, context.tuning)),
        section("Source", sourceRows(diagnostics.source, context)),
        section("Network", networkRows(diagnostics.network, context)),
        section("Display & device", displayRows(diagnostics, context)),
    )
}

private fun section(name: String, rows: List<StatRow>): StatSection? =
    rows
        .takeIf { it.isNotEmpty() }
        ?.let { StatSection(name, it.map { row -> row.copy(value = partsKeptWhole(row.value)) }.toImmutableList()) }

/**
 * The subtitles shown ("English · SDH · SRT · add-on · 3 of 24"), or "Off" once the tracks are known; the delays set.
 */
private fun subtitleRows(diagnostics: PlaybackDiagnostics, tuning: TuningUi): List<StatRow> {
    val shown = diagnostics.subtitles
    val track =
        when {
            shown != null ->
                listOfNotNull(
                        shown.label,
                        shown.title?.let { "“$it”" },
                        if (shown.external) "add-on" else "embedded",
                        "${shown.place.number} of ${shown.place.count}",
                    )
                    .joinToString(STAT_SEPARATOR)
            diagnostics.source.tracks != null -> PlayerUiState.SUBTITLES_OFF
            else -> null
        }
    return listOfNotNull(
        track?.let { StatRow("Track", it) },
        tuning.subtitleDelayMs.takeIf { it != 0 }?.let { StatRow("Delay", delayLabel(it)) },
        tuning.audioDelayMs.takeIf { it != 0 }?.let { StatRow("Audio delay", delayLabel(it)) },
    )
}

/** The release's file, the add-on that gave it, the link's host, the container, size, length, tracks and chapters. */
private fun sourceRows(source: SourceDiagnostics, context: StatsContext): List<StatRow> {
    val about = context.about
    return listOfNotNull(
        about?.fileName?.let { StatRow("File", it, maxLines = 2) },
        about?.addon?.let { StatRow("Add-on", it) },
        source.host?.let { StatRow("Host", it) },
        source.container?.let { StatRow("Container", it) },
        about?.size?.let { StatRow("Size", "${it.value} ${it.unit}") },
        context.durationMs?.let { StatRow("Duration", durationLabel(it)) },
        source.tracks?.let { tracks ->
            val subtitles = if (tracks.subtitles == 1) "subtitle" else "subtitles"
            StatRow("Tracks", "${tracks.video} video · ${tracks.audio} audio · ${tracks.subtitles} $subtitles")
        },
        context.chapters.takeIf { it > 0 }?.let { StatRow("Chapters", "$it") },
    )
}

/**
 * Download speed (and the connections the read-ahead downloads over) and bytes, the speed this kind of network usually
 * sustains, the buffer, the stalls after the first frame and the time to it, and the last step down ("2160p → 1080p
 * (connection)").
 */
private fun networkRows(network: NetworkDiagnostics, context: StatsContext): List<StatRow> {
    val usual = context.usualSpeed
    val connections = network.connections
    val speed =
        listOfNotNull(
                network.currentBps?.let { "${megabits(it)} now" },
                network.averageBps?.let { "${megabits(it)} average" },
                connections.takeIf { it > 0 }?.let { if (it == 1) "1 connection" else "$it connections" },
            )
            .joinToString(STAT_SEPARATOR)
    val started = network.startupMs
    return listOfNotNull(
        speed.takeIf { it.isNotEmpty() }?.let { StatRow("Download", it) },
        usual?.let { StatRow("Usual speed", "${megabits(it.bitsPerSecond)} (${transportName(it.transport)})") },
        bytesLabel(network.downloadedBytes)?.let { StatRow("Downloaded", it) },
        StatRow("Buffer", bufferWords(network)),
        StatRow("Stalls", stallWords(network)).takeIf { started != null },
        started?.let { StatRow("Startup", "${secondsLabel(it)} to first frame") },
        context.steppedDown?.let { StatRow("Stepped down", stepWords(it)) },
    )
}

/**
 * "48 s · 112 MB" in memory; with the storage buffer, what it holds after that too: "48 s in memory (112 MB) · 9 min on
 * storage (1.2 GB)".
 */
private fun bufferWords(network: NetworkDiagnostics): String {
    val seconds = "${network.bufferedMs / MS_PER_SECOND} s"
    val bytes = bytesLabel(network.bufferedBytes)
    val storage = network.storageAhead ?: return listOfNotNull(seconds, bytes).joinToString(STAT_SEPARATOR)
    val memory = "$seconds in memory" + bytes?.let { " ($it)" }.orEmpty()
    val stored = bytesLabel(storage.bytes)
    val ms = storage.ms
    val ahead =
        when {
            stored == null -> "nothing on storage yet"
            ms == null -> "$stored on storage"
            else -> "${aheadLabel(ms)} on storage ($stored)"
        }
    return memory + STAT_SEPARATOR + ahead
}

/** The kind of network as the viewer calls it. */
private fun transportName(transport: Transport): String =
    when (transport) {
        Transport.Wifi -> "Wi-Fi"
        Transport.Cellular -> "mobile data"
        Transport.Wired -> "wired"
    }

/** "0", or "2 · 3.4 s" with the time they took. */
private fun stallWords(network: NetworkDiagnostics): String =
    if (network.stalls == 0) "0" else "${network.stalls}$STAT_SEPARATOR${secondsLabel(network.stalledMs)}"

/** The screen's mode and HDR, frame-rate matching, the playback speed, the storage buffer, and the device. */
private fun displayRows(diagnostics: PlaybackDiagnostics, context: StatsContext): List<StatRow> {
    val mode = diagnostics.display.mode
    val match = context.matchFrameRate
    return listOfNotNull(
        // The player is always wide: a phone's panel, 1080 × 2400 as it stands, is 2400 × 1080 here.
        mode?.let {
            val wide = "${max(it.widthPx, it.heightPx)} × ${min(it.widthPx, it.heightPx)}"
            StatRow("Screen", "$wide at ${rateLabel(it.refreshRateHz)} Hz")
        },
        mode?.let { StatRow("HDR", screenHdr(diagnostics.display.hdrFormats)) },
        match?.let {
            val now = mode?.let { "display at ${rateLabel(it.refreshRateHz)} Hz" }
            StatRow("Rate match", if (it) listOfNotNull("On", now).joinToString(STAT_SEPARATOR) else "Off")
        },
        StatRow("Speed", speedLabel(context.tuning.speed)),
        diagnostics.storage?.let {
            StatRow("Storage buffer", "${bytesLabel(it.usedBytes) ?: "0 MB"} of ${bytesLabel(it.budgetBytes)}")
        },
        diagnostics.device?.let { StatRow("Device", deviceWords(it)) },
    )
}

private val ScreenHdrOrder = listOf(HdrFormat.DOLBY_VISION, HdrFormat.HDR10_PLUS, HdrFormat.HDR10, HdrFormat.HLG)

/** "Dolby Vision · HDR10 · HLG", or "SDR only". */
private fun screenHdr(formats: Set<HdrFormat>): String =
    ScreenHdrOrder.filter { it in formats }.joinToString(STAT_SEPARATOR) { hdrLabel(it, null) }.ifEmpty { "SDR only" }

/** "POCO 22021211RG · Android 17 · Media3 1.11.1". */
private fun deviceWords(device: DeviceDiagnostics): String =
    "${device.model}$STAT_SEPARATOR" +
        "Android ${device.androidVersion}$STAT_SEPARATOR" +
        "Media3 ${device.media3Version}"
