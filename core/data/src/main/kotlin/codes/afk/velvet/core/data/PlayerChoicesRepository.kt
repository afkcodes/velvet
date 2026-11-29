package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.PlayerChoicesStore
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.TitleChoices
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The most titles whose player choices are kept; the ones set longest ago are forgotten first. */
internal const val MAX_REMEMBERED_TITLES = 200

/** The most videos whose last release is kept; the ones played longest ago are forgotten first. */
internal const val MAX_REMEMBERED_RELEASES = 200

/**
 * What the viewer set in the player and wants kept (for a title: the picture fit, the subtitle delay and the languages
 * picked by hand; for the device: the audio delay, night mode and dialogue boost), on the device only.
 */
public interface PlayerChoicesRepository {
    /** The choices, following changes; empty until the viewer sets one. */
    public val choices: Flow<PlayerChoices>

    /** Remembers how [titleId] is fitted to the screen. */
    public suspend fun setFit(titleId: String, fit: PictureFit): Outcome<Unit>

    /** Remembers [delayMs], how much the subtitles of [titleId] are held back (negative: shown earlier). */
    public suspend fun setSubtitleDelay(titleId: String, delayMs: Int): Outcome<Unit>

    /** Remembers [delayMs], how much the sound is held back on this device (negative: played earlier). */
    public suspend fun setAudioDelay(delayMs: Int): Outcome<Unit>

    /** Remembers whether loud scenes are evened out on this device. */
    public suspend fun setNightMode(on: Boolean): Outcome<Unit>

    /** Remembers whether voices are raised over music and effects on this device. */
    public suspend fun setDialogueBoost(on: Boolean): Outcome<Unit>

    /**
     * Remembers [language] (ISO 639-2, such as `hin`), the audio the viewer picked by hand for [titleId]; null forgets
     * it, for a track that names no language.
     */
    public suspend fun setAudioLanguage(titleId: String, language: String?): Outcome<Unit>

    /** Remembers [subtitles], the viewer's own pick for [titleId]; null forgets it. */
    public suspend fun setSubtitles(titleId: String, subtitles: PickedSubtitles?): Outcome<Unit>

    /**
     * Remembers [release] as the one [videoId] last played on, for Resume to play again; it replaces the one kept
     * before. Writes nothing when it is already the latest kept, as it is for every save of a video that plays on.
     */
    public suspend fun rememberRelease(videoId: String, release: PlayedRelease): Outcome<Unit>
}

internal class DefaultPlayerChoicesRepository @Inject constructor(private val store: PlayerChoicesStore) :
    PlayerChoicesRepository {
    override val choices: Flow<PlayerChoices> = store.choices

    override suspend fun setFit(titleId: String, fit: PictureFit): Outcome<Unit> =
        changeTitle(titleId) { it.copy(fit = fit) }

    override suspend fun setSubtitleDelay(titleId: String, delayMs: Int): Outcome<Unit> =
        changeTitle(titleId) { it.copy(subtitleDelayMs = delayMs) }

    override suspend fun setAudioDelay(delayMs: Int): Outcome<Unit> = storage {
        store.update { it.copy(audioDelayMs = delayMs) }
    }

    override suspend fun setNightMode(on: Boolean): Outcome<Unit> = storage { store.update { it.copy(nightMode = on) } }

    override suspend fun setDialogueBoost(on: Boolean): Outcome<Unit> = storage {
        store.update { it.copy(dialogueBoost = on) }
    }

    override suspend fun setAudioLanguage(titleId: String, language: String?): Outcome<Unit> =
        changeTitle(titleId) { it.copy(audioLanguage = language) }

    override suspend fun setSubtitles(titleId: String, subtitles: PickedSubtitles?): Outcome<Unit> =
        changeTitle(titleId) { it.copy(subtitles = subtitles) }

    override suspend fun rememberRelease(videoId: String, release: PlayedRelease): Outcome<Unit> {
        if (store.choices.first().releases.entries.lastOrNull()?.toPair() == (videoId to release)) {
            return Outcome.Success(Unit)
        }
        return storage { store.update { it.copy(releases = it.releases.remembering(videoId, release)) } }
    }

    private suspend fun changeTitle(titleId: String, change: (TitleChoices) -> TitleChoices): Outcome<Unit> = storage {
        store.update { choices ->
            val changed = change(choices.titles[titleId] ?: TitleChoices())
            // Set again at the end of the map, so the oldest are the ones to go.
            val titles = (choices.titles - titleId + (titleId to changed)).entries.toList()
            choices.copy(titles = titles.takeLast(MAX_REMEMBERED_TITLES).associate { it.key to it.value })
        }
    }
}

/** These releases with [release] as [videoId]'s, set again at the end so the oldest are the ones to go. */
public fun Map<String, PlayedRelease>.remembering(videoId: String, release: PlayedRelease): Map<String, PlayedRelease> =
    (this - videoId + (videoId to release)).entries.toList().takeLast(MAX_REMEMBERED_RELEASES).associate {
        it.key to it.value
    }
