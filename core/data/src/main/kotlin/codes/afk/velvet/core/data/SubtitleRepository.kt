package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Subtitle

/** Subtitles for a video from every add-on that offers them. */
public interface SubtitleRepository {
    /**
     * Subtitles for [videoId] from every installed add-on that serves them, asked in parallel and merged by language
     * code (lowercase, in the order the languages first appear, add-ons in the user's order). The same link offered
     * twice appears once. [extras] describe the file (`videoHash`, `videoSize`, `filename`) so add-ons can match it.
     * Fails only when every add-on asked failed; no add-on to ask is an empty success.
     */
    public suspend fun subtitles(
        type: ContentType,
        videoId: String,
        extras: Map<String, String> = emptyMap(),
    ): Outcome<Map<String, List<Subtitle>>>
}
