package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.PreferencesStore
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.SubtitleStyle
import java.util.Locale
import java.util.MissingResourceException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** What the viewer chose in Settings, kept on the device. Everything that follows a choice reads it from here. */
public interface PreferencesRepository {
    /** The choices, following changes; the defaults until the viewer makes one. */
    public val preferences: Flow<AppPreferences>

    /** Changes the playback choices to what [change] makes of the current ones. */
    public suspend fun updatePlayback(change: (PlaybackPreferences) -> PlaybackPreferences): Outcome<Unit>

    /** Changes how Velvet looks (its paper and accent) to what [change] makes of the current appearance. */
    public suspend fun updateAppearance(change: (Appearance) -> Appearance): Outcome<Unit>

    /** Changes how subtitles look to what [change] makes of the current style. */
    public suspend fun updateSubtitleStyle(change: (SubtitleStyle) -> SubtitleStyle): Outcome<Unit>
}

internal class DefaultPreferencesRepository @Inject constructor(private val store: PreferencesStore) :
    PreferencesRepository {
    override val preferences: Flow<AppPreferences> = store.preferences

    override suspend fun updatePlayback(change: (PlaybackPreferences) -> PlaybackPreferences): Outcome<Unit> = storage {
        store.update { it.copy(playback = change(it.playback)) }
    }

    override suspend fun updateAppearance(change: (Appearance) -> Appearance): Outcome<Unit> = storage {
        store.update { it.copy(appearance = change(it.appearance)) }
    }

    override suspend fun updateSubtitleStyle(change: (SubtitleStyle) -> SubtitleStyle): Outcome<Unit> = storage {
        store.update { it.copy(subtitleStyle = change(it.subtitleStyle)) }
    }
}

/** The audio languages to prefer, as add-ons and files spell them (`eng`, `en`): the chosen one, else the device's. */
public fun PlaybackPreferences.audioLanguageCodes(device: Locale = Locale.getDefault()): List<String> =
    languageCodes(audioLanguage, device)

/**
 * The subtitle languages to prefer. With subtitles off the list is empty, so only the forced subtitles that translate
 * foreign lines in the audio language are ever shown.
 */
public fun PlaybackPreferences.subtitleLanguageCodes(device: Locale = Locale.getDefault()): List<String> =
    if (subtitles == SubtitleMode.Off) emptyList() else languageCodes(subtitleLanguage, device)

private fun languageCodes(tag: String?, device: Locale): List<String> =
    preferredLanguageCodes(tag?.let(Locale::forLanguageTag) ?: device)

/** A three-letter code's two-letter twin (`fra` to `fr`), for the languages the device knows. */
private val TwoLetterCodes: Map<String, String> by lazy {
    Locale.getISOLanguages()
        .mapNotNull { two ->
            try {
                Locale.forLanguageTag(two).isO3Language.takeIf { it.isNotEmpty() }?.let { it to two }
            } catch (_: MissingResourceException) {
                null
            }
        }
        .toMap()
}

/** A track's language ([code], ISO 639-2 such as `eng`) as releases and add-ons spell it: `eng` and `en`. */
internal fun spellingsOf(code: String): List<String> = listOfNotNull(code, TwoLetterCodes[code]).distinct()
