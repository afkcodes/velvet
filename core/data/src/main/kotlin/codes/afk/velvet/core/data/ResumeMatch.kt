package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.detailsOf
import codes.afk.velvet.core.addons.fitOf
import codes.afk.velvet.core.addons.traitsOf
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.key

/** What a Resume finds of the release its video last played on ([PlayedRelease]) among the add-ons' answers. */
public sealed interface ResumeMatch {
    /** The add-ons still offer it, it plays here and it is not known to need a download: Resume plays it. */
    public data class Found(val release: Release) : ResumeMatch

    /** Its add-on hasn't answered yet, so whether it is still offered is not known. */
    public data object Waiting : ResumeMatch

    /** Resume plays what Play would instead, for [why]. */
    public data class Instead(val why: NotResumed) : ResumeMatch
}

/** Why a Resume doesn't play the release its video last played on; [words] say it in the log, which names no file. */
public enum class NotResumed(public val words: String) {
    NothingRemembered("no release is remembered for it"),
    Gone("the add-ons no longer offer the release it played on"),
    WontPlay("the release it played on won't play on this device"),
    NeedsDownload("the release it played on would need a download"),
    Placeholder("the release it played on is only a placeholder clip now"),
}

/**
 * What a Resume plays of [ranked], the releases ranked from [results] as Play ranks them, given [played], the release
 * the video last played on: that release when the add-ons still offer it (told as [sameReleaseAs] tells a release after
 * a failure: the same add-on first), it plays on [device], it is not known to need a download (not cached on its debrid
 * service) and it is not one of the placeholders [seen]. While it isn't found and its add-on hasn't answered,
 * [ResumeMatch.Waiting].
 */
public fun resumeMatchOf(
    played: PlayedRelease?,
    results: StreamResults?,
    ranked: List<Release>,
    device: PlaybackCapabilities,
    seen: SeenPlaceholders = SeenPlaceholders.None,
): ResumeMatch =
    when {
        played == null -> ResumeMatch.Instead(NotResumed.NothingRemembered)
        results == null -> ResumeMatch.Waiting
        else -> {
            val match = matchIn(played, results, ranked, device)
            if (match is ResumeMatch.Found && match.release in seen) ResumeMatch.Instead(NotResumed.Placeholder)
            else match
        }
    }

private fun matchIn(
    played: PlayedRelease,
    results: StreamResults,
    ranked: List<Release>,
    device: PlaybackCapabilities,
): ResumeMatch {
    val found = ranked.sameReleaseAs(played)
    val itsAddonPending = results.sources.pending.any { it.key.value == played.addon }
    return when {
        found != null -> usable(found, results, device)
        itsAddonPending -> ResumeMatch.Waiting
        else -> ResumeMatch.Instead(NotResumed.Gone)
    }
}

private fun usable(found: Release, results: StreamResults, device: PlaybackCapabilities): ResumeMatch =
    when {
        !found.playsOn(device, results) -> ResumeMatch.Instead(NotResumed.WontPlay)
        found.availability.cached == false -> ResumeMatch.Instead(NotResumed.NeedsDownload)
        else -> ResumeMatch.Found(found)
    }

// As the ranking weighs it: from the stream's words and, for AIOStreams, the Search API's details of its file.
private fun Release.playsOn(device: PlaybackCapabilities, results: StreamResults): Boolean {
    val detail = if (addon.isAiostreams) results.details.described.detailsOf(stream) else null
    return fitOf(traitsOf(stream, detail), device) != PlaybackFit.WontPlay
}
