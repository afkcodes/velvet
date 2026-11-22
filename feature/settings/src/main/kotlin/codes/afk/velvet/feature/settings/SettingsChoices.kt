package codes.afk.velvet.feature.settings

/**
 * The languages a viewer can pick for audio and subtitles, as BCP 47 tags in the order the list shows them. "The
 * device's language" is not in the list: it is the choice of none (a null tag).
 */
internal val LanguageTags: List<String> =
    listOf("en", "es", "fr", "de", "it", "pt", "nl", "sv", "pl", "tr", "ru", "ar", "hi", "ja", "ko", "zh")

/** A library the app ships with, for the licences page. */
internal data class Licence(val library: String, val licence: String)

/**
 * The open-source libraries and fonts Velvet ships, by name and licence, one entry per family of the version catalog.
 * Kept by hand: there is no licence plugin, and a new library family needs the owner's approval anyway.
 */
internal val Licences: List<Licence> =
    listOf(
        Licence("AndroidX (Compose, Room, DataStore, Navigation 3, Lifecycle, Hilt)", "Apache-2.0"),
        Licence("Coil", "Apache-2.0"),
        Licence("Dagger and Hilt", "Apache-2.0"),
        Licence("DM Sans and DM Mono", "SIL Open Font Licence 1.1"),
        Licence("Kotlin, kotlinx.coroutines, kotlinx.serialization and kotlinx.collections.immutable", "Apache-2.0"),
        Licence("Media3 (ExoPlayer)", "Apache-2.0"),
        Licence("OkHttp and Okio", "Apache-2.0"),
        Licence("Remix Icon", "Apache-2.0"),
        Licence("Tink", "Apache-2.0"),
    )
