package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlaybackError

private val ExpiredLinkStatuses = setOf(401, 403, 410)
private const val NOT_FOUND = 404

/** What the engine's error means to the viewer. A refused link is told apart by the status the server answered. */
internal fun PlaybackError.toKind(): FailureKind =
    when (this) {
        PlaybackError.Network -> FailureKind.Network
        is PlaybackError.SourceUnavailable ->
            when (httpCode) {
                in ExpiredLinkStatuses -> FailureKind.LinkExpired
                NOT_FOUND -> FailureKind.FileMissing
                else -> FailureKind.SourceUnavailable
            }
        PlaybackError.CorruptMedia -> FailureKind.CorruptMedia
        PlaybackError.UnsupportedFormat -> FailureKind.UnsupportedFormat
        PlaybackError.DecoderFailure -> FailureKind.DecoderFailure
        PlaybackError.Unknown -> FailureKind.Unknown
    }

private const val NEXT_READY = "The next best release is ready."

/** What a failure says: [plain], or [named] when the source that said so is known. */
private class Saying(val plain: String, val named: ((String) -> String)? = null)

private val Sayings =
    mapOf(
        FailureKind.Network to Saying("The connection dropped and Velvet could not get it back."),
        FailureKind.LinkExpired to Saying("The link has expired.") { "$it says the link has expired." },
        FailureKind.FileMissing to Saying("This file is no longer there.") { "$it no longer has this file." },
        FailureKind.SourceUnavailable to Saying("The link was refused.") { "$it refused this link." },
        FailureKind.CorruptMedia to Saying("This file is damaged and can't be read."),
        FailureKind.UnsupportedFormat to Saying("This device can't play this format."),
        FailureKind.DecoderFailure to Saying("The decoder stopped. Trying again often helps."),
        FailureKind.OnlyPlaceholders to Saying("The sources Velvet tried only had placeholder clips."),
        FailureKind.Unknown to Saying("Something went wrong with this release."),
    )

/**
 * One plain sentence about why [kind] stopped playback, naming the [source] (a debrid service or an add-on) when it is
 * the one that said so, and adding that the next best release is ready when [hasNext].
 */
internal fun failureMessage(kind: FailureKind, source: String?, hasNext: Boolean): String {
    val saying = Sayings.getValue(kind)
    val said = source?.let { saying.named?.invoke(it) } ?: saying.plain
    return if (hasNext) "$said $NEXT_READY" else said
}

/**
 * The notice for a release whose audio can't play on this device, in the same plain words as a failure: what is wrong
 * and why, naming the [formats] ("DTS:X"). Null when there is nothing to say (the sound plays, or there is none).
 */
internal fun soundNoticeOf(formats: List<String>): SoundNoticeUi? =
    if (formats.isEmpty()) null
    else SoundNoticeUi("This release's audio (${formats.joinToString(", ")}) can't play here.")

/** Whether a failed release is worth replacing with another: not for a dropped connection, which any release shares. */
internal val FailureKind.offersAnotherRelease: Boolean
    get() = this != FailureKind.Network
