package codes.afk.velvet.core.data

import java.util.IllformedLocaleException
import java.util.Locale
import java.util.MissingResourceException
import javax.inject.Inject
import javax.inject.Qualifier

/** The device's two-letter country code (`US`); empty when unknown. Stream restrictions are checked against it. */
@Qualifier @Retention(AnnotationRetention.RUNTIME) internal annotation class DeviceCountry

/**
 * Decides whether a stream may be shown here. A stream's `countryWhitelist` lists where it works; add-ons write the
 * codes in two letters (`us`) or three (`usa`), in either case, and this accepts both. A stream without a whitelist
 * works anywhere; with an unknown device country only those are shown.
 */
internal class CountryFilter @Inject constructor(@DeviceCountry deviceCountry: String) {
    private val codes: Set<String> = codesOf(deviceCountry)

    fun allows(whitelist: List<String>): Boolean = whitelist.isEmpty() || whitelist.any { it.lowercase() in codes }

    private fun codesOf(country: String): Set<String> {
        val alpha2 = country.trim().uppercase()
        if (alpha2.isEmpty()) return emptySet()
        val alpha3 =
            try {
                Locale.Builder().setRegion(alpha2).build().getISO3Country().lowercase()
            } catch (_: IllformedLocaleException) {
                null
            } catch (_: MissingResourceException) {
                null
            }
        return setOfNotNull(alpha2.lowercase(), alpha3)
    }
}
