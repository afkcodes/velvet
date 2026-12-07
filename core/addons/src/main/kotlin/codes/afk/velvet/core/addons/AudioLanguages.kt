package codes.afk.velvet.core.addons

import java.util.Locale
import java.util.MissingResourceException
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

// The languages of a release's sound, as release names and the add-ons' descriptions say them. Ranking reads them to
// keep the viewer's language when the connection makes it choose another release (see ConnectionOrder.kt), and to put
// first the releases in the language a title is watched in ([SpokenLanguage], see rankReleases).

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

/**
 * Each language's English name ("italian") and three-letter code ("ita"), in lowercase, with the language each stands
 * for. Each is one word, so a release's text names a language where one of its whole words is one of these, in any case
 * (see [languagesNamedIn]).
 */
internal val LanguageWords: Map<String, String> by
    part("languageWords") {
        KnownLanguages.flatMap { code ->
                val locale = Locale.forLanguageTag(code)
                listOf(
                    locale.getDisplayLanguage(Locale.ENGLISH).lowercase(Locale.ROOT) to code,
                    locale.isO3Language to code,
                )
            }
            .filter { (word, _) -> word !in AmbiguousCodes }
            .toMap() + BibliographicCodes
    }

/** The longest word of [LanguageWords]. */
private val LongestLanguageWord by
    part("longestLanguageWord") {
        LanguageWords.keys.maxOf { it.length }
    }

/**
 * Each word of [LanguageWords] by its first letter and its length, as a table: a word whose first letter, in lowercase,
 * and length are not among them is none of them, and is not looked up (see [mayBeLanguageWord]).
 */
private val LanguageWordShapes: Array<BooleanArray> by
    part("languageWordShapes") {
        Array('z' - 'a' + 1) { BooleanArray(LongestLanguageWord + 1) }
            .also { shapes ->
                LanguageWords.keys
                    .filter { it.first() in 'a'..'z' }
                    .forEach { shapes[it.first() - 'a'][it.length] = true }
            }
    }

/** The first letters of [LanguageWords] outside a to z, should a language's English name begin with one. */
private val OtherFirstLetters by
    part("otherFirstLetters") {
        LanguageWords.keys.map { it.first() }.filter { it !in 'a'..'z' }.toSet()
    }

/** Whether a word beginning with [first] and [length] long may be one of [LanguageWords]. */
private fun mayBeLanguageWord(first: Char, length: Int): Boolean {
    val letter = first.lowercaseChar()
    return length <= LongestLanguageWord &&
        if (letter in 'a'..'z') LanguageWordShapes[letter - 'a'][length] else letter in OtherFirstLetters
}

private const val REGIONAL_A = 0x1F1E6

/** Two regional indicators, a flag; every one of them begins with the same high surrogate. */
private val Flag by
    part("flag") {
        Regex("""[\x{1F1E6}-\x{1F1FF}]{2}""").screenedBy { '\uD83C' in it }
    }

/** "MULTi", "DUAL", "Multi Audio": more languages than the text lists, usually the film's own among them. */
private val ManyLanguages by
    part("manyLanguages") {
        word("""Multi(?:[ ._-]?Audio)?|Dual(?:[ ._-]?Audio)?""", anyOf("multi", "dual", ignoringCase = true))
    }

private fun countryOf(flag: String): String =
    flag.codePoints().toArray().joinToString("") { (it - REGIONAL_A + 'A'.code).toChar().toString() }

/** The languages [text] says a release's sound is in, by flag and by name, as two-letter codes. */
internal fun audioLanguagesOf(text: String): Set<String> =
    Flag.findAll(text).mapNotNullTo(LinkedHashSet()) { FlagLanguages[countryOf(it.value)] } + languagesNamedIn(text)

/**
 * The languages [text] names by a whole word of [LanguageWords], in the order written. A whole word is bounded as
 * [word] bounds one (a run of letters and digits), and only a word of the shape of one of them ([mayBeLanguageWord]) is
 * looked up. Reading the words once finds what one pattern of every language's words found, for a fraction of its cost:
 * such a pattern tried each of them, ignoring case, at the start of every word.
 */
internal fun languagesNamedIn(text: String): List<String> {
    val named = ArrayList<String>(2)
    var start = -1
    var at = 0
    while (at <= text.length) {
        val point = if (at < text.length) text.codePointAt(at) else -1
        val inWord = point >= 0 && isLetterOrNumber(point)
        if (inWord && start < 0) start = at
        if (!inWord && start >= 0) {
            if (mayBeLanguageWord(text[start], at - start)) {
                LanguageWords[text.substring(start, at).lowercase(Locale.ROOT)]?.let(named::add)
            }
            start = -1
        }
        at += if (point >= 0) Character.charCount(point) else 1
    }
    return named
}

/** A letter or a number, as `\p{L}` and `\p{N}` take them. */
private fun isLetterOrNumber(point: Int): Boolean =
    Character.isLetter(point) ||
        when (Character.getType(point).toByte()) {
            Character.DECIMAL_DIGIT_NUMBER,
            Character.LETTER_NUMBER,
            Character.OTHER_NUMBER -> true
            else -> false
        }

/**
 * Whether [text] says a release's sound is in languages none of which is one of [preferred] (codes as `eng` and `en`).
 * A release that names no language, or says it has more than it lists, lacks nothing.
 */
internal fun lacksLanguage(text: String, preferred: List<String>): Boolean = SpokenIn(text).lacks(preferred)

/** The languages a release's [text] says its sound is in, each read the first time it is asked for. */
internal class SpokenIn(val text: String) {
    /** The languages it names, by flag and by name (see [audioLanguagesOf]). */
    val named: Set<String> by lazy { audioLanguagesOf(text) }

    /** It says it has more languages than it lists ("MULTi", "Dual Audio"). */
    private val many: Boolean by lazy { ManyLanguages.containsMatchIn(text) }

    /** Whether its sound is in languages none of which is one of [preferred] (see [lacksLanguage]). */
    fun lacks(preferred: List<String>): Boolean =
        preferred.isNotEmpty() && !many && named.isNotEmpty() && named.none { it in preferred }
}

/** Every language the device knows, by its three-letter codes (`hin`, and `fre` beside `fra`), as two letters. */
private val TwoLetterCodes: Map<String, String> by
    part("languageCodes") {
        Locale.getISOLanguages().mapNotNull { two -> threeLetterOf(two)?.let { it to two } }.toMap() +
            BibliographicCodes
    }

/**
 * Each language asked for ([SpokenLanguage.of]), by the code it was asked by: ranking asks for the title's language
 * every time it ranks, and making one looks names up and builds a pattern.
 */
private val SpokenLanguages = ConcurrentHashMap<String, Optional<SpokenLanguage>>()

private fun threeLetterOf(two: String): String? =
    try {
        Locale.forLanguageTag(two).isO3Language.takeIf { it.isNotEmpty() }
    } catch (_: MissingResourceException) {
        null
    }

/**
 * One language as release names and the add-ons' descriptions say it: by its flag, its English name or its three-letter
 * codes (`Hindi`, `HIN`, 🇮🇳), read as [audioLanguagesOf] reads them, and for a language that reading doesn't list, by
 * its own name and codes. A bare two-letter code in a release's text is never read, as there: "HI" also says
 * hearing-impaired, "IT" is a word. A release that names no language, or only "MULTi", does not name this one.
 */
internal class SpokenLanguage private constructor(private val code: String, private val words: Regex?) {
    /** Whether [text] says a release's sound is in this language. */
    fun isNamedIn(text: String): Boolean = isNamedIn(SpokenIn(text))

    /** Whether a release's [spoken] languages say its sound is in this language. */
    fun isNamedIn(spoken: SpokenIn): Boolean = code in spoken.named || words?.containsMatchIn(spoken.text) == true

    companion object {
        /**
         * [language] as a two- or three-letter code (`hi`, `hin`, `fre`); null for one the device doesn't know. Made
         * once for each code.
         */
        fun of(language: String): SpokenLanguage? =
            SpokenLanguages.getOrPut(language) { Optional.ofNullable(made(language)) }.orElse(null)

        private fun made(language: String): SpokenLanguage? {
            val lower = language.lowercase(Locale.ROOT)
            val code = if (lower.length == 2) lower else TwoLetterCodes[lower] ?: return null
            val name = Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH).takeIf { it.isNotBlank() }
            val names =
                (listOfNotNull(name, threeLetterOf(code)) + BibliographicCodes.filterValues { it == code }.keys)
                    .filter { it.lowercase(Locale.ROOT) !in AmbiguousCodes && it.length > 2 }
            return SpokenLanguage(
                code,
                names.takeIf { it.isNotEmpty() }?.let { word(it.joinToString("|", transform = Regex::escape)) },
            )
        }
    }
}
