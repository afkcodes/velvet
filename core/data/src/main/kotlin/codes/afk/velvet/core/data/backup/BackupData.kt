package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.model.TmdbToken
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

private const val MANIFEST_SUFFIX = "/manifest.json"

/**
 * Everything a backup holds (ADR 0017): the add-ons in the viewer's order with their links and the TMDB token (secrets:
 * they leave the device only inside the ciphertext), the preferences, the player's choices, the recent searches, the
 * watchlist, the watch progress and how the add-ons have been answering. Not the caches (manifests, catalogs, titles,
 * the quality videos are offered in), which fill again, and not when the last backup was made, which is about this
 * device.
 */
internal data class BackupData(
    val addons: List<InstalledAddon>,
    val preferences: AppPreferences,
    val playerChoices: PlayerChoices,
    val recentSearches: List<String>,
    val watchlist: List<WatchlistItem>,
    val progress: List<WatchProgress>,
    val addonHealth: Map<AddonKey, List<AddonCall>>,
    val tmdb: BackedUpTmdb? = null,
)

/**
 * The TMDB token as a backup has it: a null [token] when the device it was made on had none. A backup made before there
 * was one has no such part, and restoring it leaves the token on the device alone.
 */
internal data class BackedUpTmdb(val token: TmdbToken?)

// The payload as JSON. Its names are the file format's, not the stores': they change only with a new version.

@Serializable
internal data class PayloadJson(
    val format: String = PAYLOAD_FORMAT,
    val version: Int = PAYLOAD_VERSION,
    val created: String,
    val data: DataJson,
)

@Serializable
internal data class DataJson(
    val addons: List<AddonJson> = emptyList(),
    val preferences: PreferencesJson = PreferencesJson(),
    val playerChoices: PlayerChoicesJson = PlayerChoicesJson(),
    val recentSearches: List<String> = emptyList(),
    val watchlist: List<WatchlistJson> = emptyList(),
    val progress: List<ProgressJson> = emptyList(),
    val addonHealth: Map<String, List<CallJson>> = emptyMap(),
    /** Optional within version 1: a backup made before it has none, which is not the same as having no token. */
    val tmdb: TmdbJson? = null,
)

/** An add-on's manifest link in the clear: only ever inside the ciphertext. */
@Serializable
internal data class AddonJson(val url: String, val aiostreams: Boolean = false, val enabled: Boolean = true) {
    override fun toString(): String = "AddonJson(redacted)"
}

/** The TMDB token in the clear: only ever inside the ciphertext. */
@Serializable
internal data class TmdbJson(val token: String? = null) {
    override fun toString(): String = "TmdbJson(redacted)"
}

@Serializable
internal data class PreferencesJson(
    val quality: String = PreferredQuality.Best.name,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val subtitles: String = SubtitleMode.WhenNeeded.name,
    val matchFrameRate: Boolean = true,
    val askBeforeResuming: Boolean = true,
    /** Optional within version 1: a backup made before intro timings restores as on. */
    val findIntroTimings: Boolean = true,
    /** Optional within version 1: a backup made before the step-down choice restores switching automatically. */
    val stepDown: String = StepDownMode.Automatic.name,
    /** Optional within version 1: a backup made before the subtitle style restores the default style. */
    val subtitleStyle: SubtitleStyleJson? = null,
    /** Optional within version 1: a backup made before the storage buffer restores its default. */
    val storageBuffer: String = StorageBufferSize.Two.name,
    /** Optional within version 1: a backup made before parallel downloading restores its default. */
    val parallelDownloading: String = ParallelDownloading.Automatic.name,
    /**
     * Optional within version 1: a backup made before Hanji restores Ink, and so does one made on `Paper`, the light
     * paper removed on 2026-12-08.
     */
    val paper: String = PaperChoice.Ink.name,
    /** Optional within version 1: a backup made before Hanji restores Scarlet. */
    val accent: String = AccentChoice.Scarlet.name,
)

@Serializable
internal data class SubtitleStyleJson(
    val size: String = SubtitleSize.Large.name,
    val color: String = SubtitleColor.White.name,
    val edge: String = SubtitleEdge.Shadow.name,
    val boxDarkness: String = BoxDarkness.Medium.name,
    val height: String = SubtitleHeight.Standard.name,
    val keepClearOfControls: Boolean = true,
)

@Serializable
internal data class WatchlistJson(
    val type: String,
    val id: String,
    val name: String,
    val poster: String? = null,
    val addedAt: Long,
)

@Serializable
internal data class ProgressJson(
    val videoId: String,
    val titleId: String,
    val type: String,
    val title: String,
    val poster: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

@Serializable internal data class CallJson(val at: Long, val answered: Boolean, val ms: Long)

internal fun BackupData.toJson(): DataJson =
    DataJson(
        addons = addons.map { AddonJson(it.url.reveal() + MANIFEST_SUFFIX, it.isAiostreams, it.isEnabled) },
        preferences = preferences.toJson(),
        playerChoices = playerChoices.toJson(),
        recentSearches = recentSearches,
        watchlist =
            watchlist.map { WatchlistJson(it.type.value, it.id, it.name, it.poster, it.addedAt.toEpochMilli()) },
        progress = progress.map { it.toJson() },
        addonHealth =
            addonHealth.entries.associate { (key, calls) ->
                key.value to calls.map { CallJson(it.at.toEpochMilli(), it.answered, it.elapsed.inWholeMilliseconds) }
            },
        tmdb = tmdb?.let { TmdbJson(it.token?.reveal()) },
    )

/**
 * The data, or null when an add-on's link or the TMDB token is not one (a damaged file): a backup is restored whole or
 * not at all.
 */
internal fun DataJson.toModel(): BackupData? {
    val installed = addons.map { json ->
        AddonUrl.parse(json.url)?.let { InstalledAddon(it, json.aiostreams, json.enabled) }
    }
    val token = tmdb?.let { BackedUpTmdb(it.token?.let(TmdbToken::parse)) }
    val tokenIsDamaged = tmdb?.token != null && token?.token == null
    if (null in installed || tokenIsDamaged) return null
    return BackupData(
        addons = installed.filterNotNull(),
        preferences = preferences.toModel(),
        playerChoices = playerChoices.toModel(),
        recentSearches = recentSearches,
        watchlist =
            watchlist.map {
                WatchlistItem(ContentType(it.type), it.id, it.name, it.poster, Instant.ofEpochMilli(it.addedAt))
            },
        progress = progress.map { it.toModel() },
        addonHealth =
            addonHealth.entries.associate { (key, calls) ->
                AddonKey(key) to calls.map { AddonCall(Instant.ofEpochMilli(it.at), it.answered, it.ms.milliseconds) }
            },
        tmdb = token,
    )
}

private fun AppPreferences.toJson() =
    PreferencesJson(
        quality = playback.quality.name,
        audioLanguage = playback.audioLanguage,
        subtitleLanguage = playback.subtitleLanguage,
        subtitles = playback.subtitles.name,
        matchFrameRate = playback.matchFrameRate,
        askBeforeResuming = playback.askBeforeResuming,
        findIntroTimings = playback.findIntroTimings,
        stepDown = playback.stepDown.name,
        subtitleStyle = subtitleStyle.toJson(),
        storageBuffer = playback.storageBuffer.name,
        parallelDownloading = playback.parallelDownloading.name,
        paper = appearance.paper.name,
        accent = appearance.accent.name,
    )

private fun SubtitleStyle.toJson() =
    SubtitleStyleJson(size.name, color.name, edge.name, boxDarkness.name, height.name, keepClearOfControls)

private fun SubtitleStyleJson.toModel() =
    SubtitleStyle(
        size = size.asEnum(SubtitleSize.Large),
        color = color.asEnum(SubtitleColor.White),
        edge = edge.asEnum(SubtitleEdge.Shadow),
        boxDarkness = boxDarkness.asEnum(BoxDarkness.Medium),
        height = height.asEnum(SubtitleHeight.Standard),
        keepClearOfControls = keepClearOfControls,
    )

private fun PreferencesJson.toModel() =
    AppPreferences(
        playback =
            PlaybackPreferences(
                quality = quality.asEnum(PreferredQuality.Best),
                audioLanguage = audioLanguage,
                subtitleLanguage = subtitleLanguage,
                subtitles = subtitles.asEnum(SubtitleMode.WhenNeeded),
                matchFrameRate = matchFrameRate,
                askBeforeResuming = askBeforeResuming,
                findIntroTimings = findIntroTimings,
                stepDown = stepDown.asEnum(StepDownMode.Automatic),
                storageBuffer = storageBuffer.asEnum(StorageBufferSize.Two),
                parallelDownloading = parallelDownloading.asEnum(ParallelDownloading.Automatic),
            ),
        appearance = Appearance(paper.asEnum(PaperChoice.Ink), accent.asEnum(AccentChoice.Scarlet)),
        subtitleStyle = subtitleStyle?.toModel() ?: SubtitleStyle(),
    )

private fun WatchProgress.toJson() =
    ProgressJson(
        videoId = videoId,
        titleId = title.id,
        type = title.type.value,
        title = title.name,
        poster = title.poster,
        positionMs = position.inWholeMilliseconds,
        durationMs = duration.inWholeMilliseconds,
        updatedAt = updatedAt.toEpochMilli(),
    )

private fun ProgressJson.toModel() =
    WatchProgress(
        videoId = videoId,
        title = WatchedTitle(titleId, ContentType(type), title, poster),
        position = positionMs.milliseconds,
        duration = durationMs.milliseconds,
        updatedAt = Instant.ofEpochMilli(updatedAt),
    )

/** A choice written by a later Velvet that this one does not know falls back to its default, as the stores do. */
internal inline fun <reified E : Enum<E>> String.asEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default
