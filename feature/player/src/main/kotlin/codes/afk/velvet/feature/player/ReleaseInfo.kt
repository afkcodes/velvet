package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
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

/** The service the release plays from ("RealDebrid") when it is known, else the add-on that offered it. */
internal fun sourceOf(release: Release?): String? {
    release ?: return null
    val service = release.availability.service?.trim()?.takeIf { it.isNotEmpty() }
    return service?.let { ServiceNames[it.lowercase(Locale.ROOT)] ?: it.replaceFirstChar(Char::titlecase) }
        ?: release.addon.manifest.name.takeIf { it.isNotBlank() }
}

/**
 * The badges and source of [release]: what the viewer would say about it ("4K", "Dolby Vision", "Atmos", RealDebrid).
 */
internal fun releaseUiOf(release: Release): ReleaseUi = ReleaseUi(releaseBadges(release.quality), sourceOf(release))
