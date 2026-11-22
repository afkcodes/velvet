package codes.afk.velvet.core.playback

import java.util.Locale
import java.util.MissingResourceException

/**
 * Add-ons, containers and viewers spell languages three ways (`en`, `eng`, `en-US`, and bibliographic `fre` next to
 * terminologic `fra`). Everything is compared as an ISO 639-2/T three-letter code.
 */
internal object LanguageCodes {
    private val undetermined = setOf("und", "zxx", "mis", "mul")

    /** ISO 639-2/B codes that differ from their /T twin; the other languages use the same code for both. */
    private val bibliographicToTerminologic =
        mapOf(
            "alb" to "sqi",
            "arm" to "hye",
            "baq" to "eus",
            "bur" to "mya",
            "chi" to "zho",
            "cze" to "ces",
            "dut" to "nld",
            "fre" to "fra",
            "geo" to "kat",
            "ger" to "deu",
            "gre" to "ell",
            "ice" to "isl",
            "mac" to "mkd",
            "mao" to "mri",
            "may" to "msa",
            "per" to "fas",
            "rum" to "ron",
            "slo" to "slk",
            "tib" to "bod",
            "wel" to "cym",
        )

    private val twoLetterToThree: Map<String, String> by lazy {
        Locale.getISOLanguages().associateWith { Locale.forLanguageTag(it).threeLetterOrNull() ?: it }
    }

    private val threeLetterToTwo: Map<String, String> by lazy {
        twoLetterToThree.entries.associate { (two, three) -> three to two }
    }

    /** The three-letter code for [code], or null when the code says nothing about the language. */
    fun normalize(code: String?): String? {
        val language = code?.trim()?.lowercase()?.split('-', '_')?.firstOrNull().orEmpty()
        return when {
            language.isEmpty() || language in undetermined -> null
            language.length == 2 -> twoLetterToThree[language] ?: language
            else -> bibliographicToTerminologic[language] ?: language
        }
    }

    /** The language's name in [locale], such as "English", or null when the code says nothing about the language. */
    fun displayName(code: String?, locale: Locale): String? {
        val three = normalize(code) ?: return null
        val tag = threeLetterToTwo[three] ?: three
        val name = Locale.forLanguageTag(tag).getDisplayLanguage(locale)
        return name.takeIf { it.isNotBlank() && it != tag }?.replaceFirstChar { it.titlecase(locale) }
    }

    private fun Locale.threeLetterOrNull(): String? =
        try {
            isO3Language.takeIf { it.isNotEmpty() }
        } catch (_: MissingResourceException) {
            null
        }
}
