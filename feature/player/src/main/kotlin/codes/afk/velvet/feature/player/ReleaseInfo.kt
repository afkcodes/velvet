package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseQualityOf
import codes.afk.velvet.core.data.FileSize
import codes.afk.velvet.core.data.ReleaseOrigin
import codes.afk.velvet.core.data.fileSizeOf
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.Stream
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList

/** Debrid and Usenet services as their own name spells them; the Search API names them in lower case. */
private val ServiceNames =
    mapOf(
        "realdebrid" to "RealDebrid",
        "alldebrid" to "AllDebrid",
        "torbox" to "TorBox",
        "premiumize" to "Premiumize",
        "debridlink" to "Debrid-Link",
        "easydebrid" to "EasyDebrid",
        "offcloud" to "Offcloud",
        "pikpak" to "PikPak",
        "easynews" to "Easynews",
    )

private fun Resolution.badge(): String =
    when (this) {
        Resolution.Uhd -> "4K"
        Resolution.FullHd -> "1080p"
        Resolution.Hd -> "720p"
        Resolution.Sd -> "480p"
    }

private fun DynamicRange.badge(): String =
    when (this) {
        DynamicRange.DolbyVision -> "Dolby Vision"
        DynamicRange.Hdr10Plus -> "HDR10+"
        DynamicRange.Hdr10 -> "HDR10"
    }

private fun AudioFormat.badge(): String =
    when (this) {
        AudioFormat.Atmos -> "Atmos"
        AudioFormat.Surround71 -> "7.1"
        AudioFormat.Surround51 -> "5.1"
    }

/** The service the release plays from ("RealDebrid") when the Search API named one, else the add-on that offered it. */
internal fun sourceOf(origin: ReleaseOrigin?): String? {
    origin ?: return null
    val service = origin.details?.service?.trim()?.takeIf { it.isNotEmpty() }
    return service?.let { ServiceNames[it.lowercase(Locale.ROOT)] ?: it.replaceFirstChar(Char::titlecase) }
        ?: origin.addonName.takeIf { it.isNotBlank() }
}

/**
 * The badges and source of [stream]: what the viewer would say about it ("4K", "Dolby Vision", "Atmos", RealDebrid).
 */
internal fun releaseUiOf(stream: Stream, origin: ReleaseOrigin?): ReleaseUi {
    val quality = releaseQualityOf(stream, origin?.details)
    val badges = listOfNotNull(quality.resolution?.badge(), quality.dynamicRange?.badge(), quality.audio?.badge())
    return ReleaseUi(badges.toImmutableList(), sourceOf(origin))
}

/** The file name the release is known by, when the add-on or the Search API gave one. */
internal fun fileNameOf(stream: Stream, origin: ReleaseOrigin?): String? =
    (stream.hints.filename ?: origin?.details?.filename)?.takeIf { it.isNotBlank() }

/** The file's size, from the Search API when it said, else from the add-on's hint. */
internal fun sizeOf(stream: Stream, origin: ReleaseOrigin?): FileSize? =
    fileSizeOf(origin?.details?.sizeBytes ?: stream.hints.videoSize)
