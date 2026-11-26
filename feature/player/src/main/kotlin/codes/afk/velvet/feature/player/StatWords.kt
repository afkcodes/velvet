package codes.afk.velvet.feature.player

import codes.afk.velvet.core.ui.fileSizeOf
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** How the stats write numbers: rates, sizes, times and counts, the same way in every row. */
internal const val STAT_SEPARATOR = " · "

/** Between the steps of a way: "TrueHD 7.1 → FFmpeg → stereo". */
internal const val STAT_ROUTE = " → "

private const val NO_BREAK_SPACE = '\u00A0'

// A slash is a place to break a line; between word joiners (invisible, no width) it is not.
private const val JOINED_SLASH = "\u2060/\u2060"

/**
 * [value] with the words of each of its parts held together, so that a value too long for its line wraps only between
 * its parts ("·" and "→"), never inside "1920 × 1080" or "58.4 Mb/s".
 */
internal fun partsKeptWhole(value: String): String =
    value.split(STAT_SEPARATOR).joinToString(STAT_SEPARATOR) { part ->
        part.split(STAT_ROUTE).joinToString(STAT_ROUTE) { it.replace(' ', NO_BREAK_SPACE).replace("/", JOINED_SLASH) }
    }

private const val MS_PER_SECOND = 1_000L
private const val MS_PER_MINUTE = 60_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
private const val HERTZ_PER_KILOHERTZ = 1_000.0
private const val FRAME_RATE_TOLERANCE = 0.001f
private val ChannelLayouts = mapOf(1 to "mono", 2 to "stereo", 6 to "5.1", 8 to "7.1")

/** "1.24 GB", "312 MB"; null for nothing. */
internal fun bytesLabel(bytes: Long?): String? = fileSizeOf(bytes)?.let { "${it.value} ${it.unit}" }

/** "3.4 s". */
internal fun secondsLabel(ms: Long): String = "${oneDecimal(ms / MS_PER_SECOND.toDouble())} s"

/** A stretch of media in whole minutes, "9 min", or in whole seconds under a minute, "40 s". */
internal fun aheadLabel(ms: Long): String =
    if (ms < MS_PER_MINUTE) "${ms / MS_PER_SECOND} s" else "${ms / MS_PER_MINUTE} min"

/** A length as a clock reads it: "2:46:12", "49:16". */
internal fun durationLabel(ms: Long): String {
    val seconds = ms / MS_PER_SECOND
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
    else String.format(Locale.ROOT, "%d:%02d", minutes, rest)
}

/** "41,232". */
internal fun count(value: Number): String = String.format(Locale.ROOT, "%,d", value.toLong())

/** "48 kHz", "44.1 kHz". */
internal fun kilohertz(hertz: Int): String {
    val value = hertz / HERTZ_PER_KILOHERTZ
    val text = if (value == value.roundToInt().toDouble()) value.roundToInt().toString() else oneDecimal(value)
    return "$text kHz"
}

internal fun channelLayout(channels: Int): String = ChannelLayouts[channels] ?: "$channels channels"

/** 23.976, 24, 59.94, 60: whole rates without decimals, the others with the three that tell them apart. */
internal fun rateLabel(rate: Float): String =
    if (abs(rate - rate.roundToInt()) < FRAME_RATE_TOLERANCE) rate.roundToInt().toString()
    else String.format(Locale.ROOT, "%.3f", rate).trimEnd('0').trimEnd('.')

/** "4.2". */
internal fun oneDecimal(value: Double): String = String.format(Locale.ROOT, "%.1f", value)
