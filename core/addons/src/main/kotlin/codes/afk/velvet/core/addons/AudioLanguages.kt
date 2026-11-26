package codes.afk.velvet.core.addons

import java.util.Locale

// The languages of a release's sound, as release names and the add-ons' descriptions say them. Ranking reads them only
// to keep the viewer's language when the connection makes it choose another release (see ConnectionOrder.kt).

/** The languages read from release names, as two-letter codes: the common ones, and those of India's big releases. */
private val KnownLanguages =
    listOf(
        "en",
        "it",
        "es",
        "fr",
        "de",
        "pt",
        "ru",
        "uk",
        "pl",
        "cs",
        "nl",
        "sv",
        "da",
        "fi",
        "no",
        "tr",
        "el",
        "hu",
        "ro",
        "ja",
        "ko",
        "zh",
        "hi",
        "he",
        "ar",
        "th",
        "vi",
        "ta",
        "te",
        "ml",
        "kn",
    )

/** The flags Torrentio and others mark a release's sound with ("🇬🇧 / 🇮🇹"), by country, as languages. */
private val FlagLanguages =
    mapOf(
        "GB" to "en",
        "US" to "en",
        "IT" to "it",
        "ES" to "es",
        "MX" to "es",
        "FR" to "fr",
        "DE" to "de",
        "PT" to "pt",
        "BR" to "pt",
        "RU" to "ru",
        "UA" to "uk",
        "PL" to "pl",
        "CZ" to "cs",
        "NL" to "nl",
        "SE" to "sv",
        "DK" to "da",
        "FI" to "fi",
        "NO" to "no",
        "TR" to "tr",
        "GR" to "el",
        "HU" to "hu",
        "RO" to "ro",
        "JP" to "ja",
        "KR" to "ko",
        "CN" to "zh",
        "TW" to "zh",
        "IN" to "hi",
        "IL" to "he",
        "SA" to "ar",
        "TH" to "th",
        "VN" to "vi",
    )

/** Three-letter codes that are also everyday words ("Dan", "Fin", "Nor"): too likely to be a title's, never read. */
private val AmbiguousCodes = setOf("dan", "fin", "nor")

/** The older three-letter codes release names still use ("FRE", "GER"), beside the ones [Locale] gives. */
private val BibliographicCodes =
    mapOf("fre" to "fr", "ger" to "de", "cze" to "cs", "dut" to "nl", "gre" to "el", "rum" to "ro", "chi" to "zh")

/** Each language's English name ("Italian") and three-letter code ("ita"), with the language each stands for. */
private val LanguageWords: Map<String, String> =
    KnownLanguages.flatMap { code ->
            val locale = Locale.forLanguageTag(code)
            listOf(
                locale.getDisplayLanguage(Locale.ENGLISH).lowercase(Locale.ROOT) to code,
                locale.isO3Language to code,
            )
        }
        .filter { (word, _) -> word !in AmbiguousCodes }
        .toMap() + BibliographicCodes

private val LanguageWordPattern = word(LanguageWords.keys.joinToString("|"))

private const val REGIONAL_A = 0x1F1E6
private val Flag = Regex("""[\x{1F1E6}-\x{1F1FF}]{2}""")

/** "MULTi", "DUAL", "Multi Audio": more languages than the text lists, usually the film's own among them. */
private val ManyLanguages = word("""Multi(?:[ ._-]?Audio)?|Dual(?:[ ._-]?Audio)?""")

private fun countryOf(flag: String): String =
    flag.codePoints().toArray().joinToString("") { (it - REGIONAL_A + 'A'.code).toChar().toString() }

/** The languages [text] says a release's sound is in, by flag and by name, as two-letter codes. */
internal fun audioLanguagesOf(text: String): Set<String> =
    Flag.findAll(text).mapNotNull { FlagLanguages[countryOf(it.value)] }.toSet() +
        LanguageWordPattern.findAll(text).mapNotNull { LanguageWords[it.value.lowercase(Locale.ROOT)] }

/**
 * Whether [text] says a release's sound is in languages none of which is one of [preferred] (codes as `eng` and `en`).
 * A release that names no language, or says it has more than it lists, lacks nothing.
 */
internal fun lacksLanguage(text: String, preferred: List<String>): Boolean {
    if (preferred.isEmpty() || ManyLanguages.containsMatchIn(text)) return false
    val named = audioLanguagesOf(text)
    return named.isNotEmpty() && named.none { it in preferred }
}
