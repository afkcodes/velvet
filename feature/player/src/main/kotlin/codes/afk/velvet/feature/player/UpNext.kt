package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.Chapter
import java.time.Instant

/** The up-next card counts down this long before the next episode plays. */
internal const val COUNTDOWN_SECONDS = 10

/** After this many episodes played by themselves with no touch, the player asks before the next. */
internal const val STILL_WATCHING_AFTER = 3

/** With no chapter and no hint, the credits are taken to start this long before the end. */
internal const val DEFAULT_CREDITS_MS = 40_000L

/** The up-next card is prepared (the next release found) this long before the credits. */
internal const val PRELOAD_BEFORE_CREDITS_MS = 120_000L

private val CreditsName =
    Regex("""\b(end\s+)?credits?\b|\boutro\b|\bend\s+titles?\b|\bending\b""", RegexOption.IGNORE_CASE)

/**
 * Where the credits start, for a video [durationMs] long. In order of trust: the add-on's [hintMs]; the last chapter of
 * the container named like credits (and in its second half, so "Opening Credits" never counts); else the last
 * [DEFAULT_CREDITS_MS]. Never before the middle of the video.
 */
internal fun creditsStartMs(chapters: List<Chapter>, durationMs: Long, hintMs: Long?): Long {
    val middle = durationMs / 2
    val hint = hintMs?.takeIf { it in 1 until durationMs }
    val chapter = chapters.lastOrNull {
        it.title?.let(CreditsName::containsMatchIn) == true && it.startMs in middle until durationMs
    }
    return hint ?: chapter?.startMs ?: (durationMs - DEFAULT_CREDITS_MS).coerceAtLeast(middle)
}

/**
 * The episode that follows [currentId] in [videos]: the next of its season, else the first of the next season. Specials
 * (season 0) have no next, and an episode that is not out yet at [now] is not offered.
 */
internal fun nextEpisodeOf(videos: List<Video>, currentId: String, now: Instant): Video? {
    val ordered =
        videos
            .filter { (it.season ?: 0) > 0 && it.episode != null }
            .sortedWith(compareBy({ it.season }, { it.episode }))
    val index = ordered.indexOfFirst { it.id == currentId }
    val next = if (index < 0) null else ordered.getOrNull(index + 1)
    return next?.takeIf { video -> video.released?.isAfter(now) != true }
}

/** "E4" for an episode, as the up-next card names it. */
internal fun episodeCode(video: Video): String = video.episode?.let { "E$it" }.orEmpty()
