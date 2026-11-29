package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.TitleChoices
import kotlinx.serialization.Serializable

// The player's choices in a backup's payload (see BackupData.kt): their names are the file format's, not the store's.

@Serializable
internal data class PlayerChoicesJson(
    val audioDelayMs: Int = 0,
    val titles: Map<String, TitleChoicesJson> = emptyMap(),
    /** Optional within version 1: a backup made before night mode restores it off. */
    val nightMode: Boolean = false,
    /** Optional within version 1: a backup made before dialogue boost restores it off. */
    val dialogueBoost: Boolean = false,
    /** Optional within version 1: a backup made before them restores none, and Resume plays Play's pick. */
    val releases: List<PlayedReleaseJson> = emptyList(),
)

/** The release [videoId] last played on, in the order kept (the latest last); never a link. */
@Serializable
internal data class PlayedReleaseJson(
    val videoId: String,
    val addon: String,
    val bingeGroup: String? = null,
    val fileName: String? = null,
    val name: String? = null,
    val sizeBytes: Long? = null,
)

/**
 * A title's choices. The languages are optional within version 1: a backup made before them restores nothing picked.
 * [subtitlesOff] says the subtitles were turned off, else [subtitleLanguage] names the language picked.
 */
@Serializable
internal data class TitleChoicesJson(
    val fit: String = PictureFit.Fit.name,
    val subtitleDelayMs: Int = 0,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val subtitlesOff: Boolean = false,
)

internal fun PlayerChoices.toJson() =
    PlayerChoicesJson(
        audioDelayMs = audioDelayMs,
        titles = titles.mapValues { (_, it) -> it.toJson() },
        nightMode = nightMode,
        dialogueBoost = dialogueBoost,
        releases =
            releases.map { (videoId, it) ->
                PlayedReleaseJson(videoId, it.addon, it.bingeGroup, it.fileName, it.name, it.sizeBytes)
            },
    )

internal fun PlayerChoicesJson.toModel() =
    PlayerChoices(
        audioDelayMs = audioDelayMs,
        titles = titles.mapValues { (_, it) -> it.toModel() },
        nightMode = nightMode,
        dialogueBoost = dialogueBoost,
        releases =
            releases.associate {
                it.videoId to PlayedRelease(it.addon, it.bingeGroup, it.fileName, it.name, it.sizeBytes)
            },
    )

private fun TitleChoices.toJson() =
    TitleChoicesJson(
        fit = fit.name,
        subtitleDelayMs = subtitleDelayMs,
        audioLanguage = audioLanguage,
        subtitleLanguage = (subtitles as? PickedSubtitles.InLanguage)?.code,
        subtitlesOff = subtitles == PickedSubtitles.Off,
    )

private fun TitleChoicesJson.toModel() =
    TitleChoices(
        fit = fit.asEnum(PictureFit.Fit),
        subtitleDelayMs = subtitleDelayMs,
        audioLanguage = audioLanguage,
        subtitles = if (subtitlesOff) PickedSubtitles.Off else subtitleLanguage?.let(PickedSubtitles::InLanguage),
    )
