package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.QualitySummary

/** The best quality a video is offered in, for the quality badges on Home's hero. */
public interface QualityRepository {
    /**
     * The best [videoId] (a movie id, or an episode id such as `tt0903747:1:1`) is offered in: its releases from every
     * add-on ([StreamRepository.streams], with AIOStreams' Search API details) summed up by
     * `codes.afk.velvet.core.addons.summarizeQuality`, with captions when an add-on offers at least one subtitle for
     * it. Waits until every add-on has answered or timed out, but never more than 20 seconds, and sums up what arrived
     * by then. Null when no playable release arrived.
     *
     * An answer is kept in memory for the session (for the last few dozen videos asked about), so a video is asked
     * about once. Callers asking about the same video at the same time share one request; if the caller running it is
     * cancelled, the next one waiting runs it again. Null is not kept, because it may come from a passing network
     * failure.
     */
    public suspend fun quality(type: ContentType, videoId: String): QualitySummary?
}
