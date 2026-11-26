package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.MeasuredBitrate
import codes.afk.velvet.core.playback.TrackBitrate
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val MEGABIT = 1_000_000.0
private const val KILOBIT = 1_000.0
private const val TENTH_OF_A_MEGABIT = 10.0

/** The unit a track's bitrate is written in: kb/s for sound, Mb/s for pictures. */
internal enum class BitrateUnit(val word: String) {
    Kilobits("kb/s"),
    Megabits("Mb/s"),
}

/** A download speed: "37 Mb/s" from ten up, "4.2 Mb/s" below. */
internal fun megabits(bitsPerSecond: Long): String = "${megabitsValue(bitsPerSecond)} Mb/s"

/** A download speed's number alone, as [megabits] writes it: "37", "4.2". */
internal fun megabitsValue(bitsPerSecond: Long): String {
    val value = bitsPerSecond / MEGABIT
    return if (value >= TENTH_OF_A_MEGABIT) value.roundToInt().toString() else oneDecimal(value)
}

/**
 * A track's bitrate rows: what the container declares ("24.1 Mb/s · peak 40.0 Mb/s (declared)") when it does, else what
 * was measured ("21.4 Mb/s · avg 19.8 · peak 38.2 (measured)"), and both when both are known, the measured one on a row
 * of its own.
 */
internal fun bitrateRows(bitrate: TrackBitrate, unit: BitrateUnit): List<StatRow> {
    val declared = declared(bitrate, unit)
    val measured = bitrate.measured?.let { measured(it, unit) }
    return when {
        declared != null && measured != null ->
            listOf(StatRow("Bitrate", "$declared (declared)"), StatRow("Measured", measured))
        declared != null -> listOf(StatRow("Bitrate", "$declared (declared)"))
        measured != null -> listOf(StatRow("Bitrate", "$measured (measured)"))
        else -> emptyList()
    }
}

/** A track's bitrate in [unit], without the unit: "24.1" Mb/s, "640" kb/s. */
private fun rateNumber(bitsPerSecond: Long, unit: BitrateUnit): String =
    when (unit) {
        BitrateUnit.Megabits -> oneDecimal(bitsPerSecond / MEGABIT)
        BitrateUnit.Kilobits -> (bitsPerSecond / KILOBIT).roundToLong().toString()
    }

private fun declared(bitrate: TrackBitrate, unit: BitrateUnit): String? =
    listOfNotNull(
            bitrate.declaredAverageBps?.let { "${rateNumber(it.toLong(), unit)} ${unit.word}" },
            bitrate.declaredPeakBps?.let { "peak ${rateNumber(it.toLong(), unit)} ${unit.word}" },
        )
        .joinToString(STAT_SEPARATOR)
        .ifEmpty { null }

// The first number carries the unit; the ones after it are read in the same.
private fun measured(measured: MeasuredBitrate, unit: BitrateUnit): String? {
    val parts =
        listOfNotNull(
            measured.recentBps?.let { "" to it },
            measured.averageBps?.let { "avg " to it },
            measured.peakBps?.let { "peak " to it },
        )
    return parts
        .mapIndexed { index, (word, bps) ->
            val number = "$word${rateNumber(bps, unit)}"
            if (index == 0) "$number ${unit.word}" else number
        }
        .joinToString(STAT_SEPARATOR)
        .ifEmpty { null }
}
