package codes.afk.velvet.feature.settings

import androidx.annotation.StringRes
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StorageBufferSize

/**
 * The languages a viewer can pick for audio and subtitles, as BCP 47 tags in the order the list shows them. "The
 * device's language" is not in the list: it is the choice of none (a null tag).
 */
internal val LanguageTags: List<String> =
    listOf("en", "es", "fr", "de", "it", "pt", "nl", "sv", "pl", "tr", "ru", "ar", "hi", "ja", "ko", "zh")

/**
 * One row of the "Preferred quality" sheet: the quality, its name and what it means in one line (string resources,
 * which the screen reads). [isDefault] shows the "Default" tag; [isSelected] the tick.
 */
internal data class QualityChoice(
    val quality: PreferredQuality,
    @StringRes val label: Int,
    @StringRes val meaning: Int,
    val isDefault: Boolean,
    val isSelected: Boolean,
)

/** The qualities in the order the sheet lists them, [selected] ticked. Best available is the default. */
internal fun qualityChoices(selected: PreferredQuality): List<QualityChoice> =
    listOf(
            Triple(PreferredQuality.Best, R.string.settings_quality_best, R.string.settings_quality_best_meaning),
            Triple(PreferredQuality.Uhd, R.string.settings_quality_uhd, R.string.settings_quality_uhd_meaning),
            Triple(PreferredQuality.FullHd, R.string.settings_quality_fhd, R.string.settings_quality_fhd_meaning),
            Triple(PreferredQuality.Hd, R.string.settings_quality_hd, R.string.settings_quality_hd_meaning),
        )
        .map { (quality, label, meaning) ->
            QualityChoice(
                quality,
                label,
                meaning,
                isDefault = quality == PreferredQuality.Best,
                isSelected = quality == selected,
            )
        }

/**
 * One size of the storage buffer, as its sheet lists it: the size, what it keeps ahead (a string resource), whether it
 * is the default ("Default") and whether it is the one chosen (the tick).
 */
internal data class StorageChoice(
    val size: StorageBufferSize,
    @StringRes val meaning: Int,
    val isDefault: Boolean,
    val isSelected: Boolean,
)

/** The storage buffer's sizes, smallest first, [selected] ticked. 2 GB is the default. */
internal fun storageChoices(selected: StorageBufferSize): List<StorageChoice> =
    listOf(
            StorageBufferSize.One to R.string.settings_storage_one_meaning,
            StorageBufferSize.Two to R.string.settings_storage_two_meaning,
            StorageBufferSize.Four to R.string.settings_storage_four_meaning,
        )
        .map { (size, meaning) ->
            StorageChoice(size, meaning, isDefault = size == StorageBufferSize.Two, isSelected = size == selected)
        }

/**
 * A library the app ships with, or a service whose data it shows, for the licences page. [isTmdb]: TMDB's logo stands
 * with its notice.
 */
internal data class Licence(val library: String, val licence: String, val isTmdb: Boolean = false)

/**
 * The open-source libraries and fonts Velvet ships, by name and licence, one entry per family of the version catalog,
 * and the notice of the one service whose data it shows. Kept by hand: there is no licence plugin, and a new library
 * family needs the owner's approval anyway.
 */
internal val Licences: List<Licence> =
    listOf(
        Licence("AndroidX (Compose, Room, DataStore, Navigation 3, Lifecycle, Hilt)", "Apache-2.0"),
        Licence("Coil", "Apache-2.0"),
        Licence("Dagger and Hilt", "Apache-2.0"),
        Licence("FFmpeg (AC-3, E-AC-3, TrueHD and DTS decoders)", "LGPL-2.1-or-later"),
        // The fonts Velvet ships (ADR 0020): Figtree for words, DM Mono for data.
        Licence("Figtree and DM Mono", "SIL Open Font Licence 1.1"),
        // Velvet's glyphs (ADR 0020): CC BY 4.0 asks for the drawings' makers to be credited.
        Licence("Hanji icons, reshaped from Solar by 480 Design", "CC BY 4.0"),
        Licence("Kotlin, kotlinx.coroutines, kotlinx.serialization and kotlinx.collections.immutable", "Apache-2.0"),
        Licence("libdovi and its Rust crates (Dolby Vision profile 7 to 8.1)", "MIT"),
        Licence("Media3 (ExoPlayer)", "Apache-2.0"),
        Licence("OkHttp and Okio", "Apache-2.0"),
        Licence("Tink", "Apache-2.0"),
        // TMDB's own words, which its terms ask for (ADR 0019).
        Licence(
            "TMDB (cast and person pages)",
            "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            isTmdb = true,
        ),
    )
