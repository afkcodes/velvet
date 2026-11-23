package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.ui.fileSizeOf
import codes.afk.velvet.core.ui.releaseBadges
import java.util.Locale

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

/** The service the release plays from ("RealDebrid"), as it spells itself; null when nothing says. */
private fun serviceOf(release: Release): String? {
    val service = release.availability.service?.trim()?.takeIf { it.isNotEmpty() }
    return service?.let { ServiceNames[it.lowercase(Locale.ROOT)] ?: it.replaceFirstChar(Char::titlecase) }
}

private fun addonOf(release: Release): String? = release.addon.manifest.name.takeIf { it.isNotBlank() }

/** The service the release plays from ("RealDebrid") when it is known, else the add-on that offered it. */
internal fun sourceOf(release: Release?): String? = release?.let { serviceOf(it) ?: addonOf(it) }

/**
 * The badges and source of [release]: what the viewer would say about it ("4K", "Dolby Vision", "Atmos", RealDebrid).
 */
internal fun releaseUiOf(release: Release): ReleaseUi = ReleaseUi(releaseBadges(release.quality), sourceOf(release))

/** "About this release" for [release]: its badges, file name, size, service and add-on; never its link. */
internal fun aboutOf(release: Release): ReleaseAboutUi =
    ReleaseAboutUi(
        badges = releaseBadges(release.quality),
        fileName = release.name,
        size = fileSizeOf(release.sizeBytes),
        service = serviceOf(release),
        addon = addonOf(release),
    )
