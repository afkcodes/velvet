package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.QualitySummary

/** The best quality a video is offered in on this device, for the quality badges on Home's hero. */
public interface QualityRepository {
    /**
     * The best [videoId] (a movie id, or an episode id such as `tt0903747:1:1`) is offered in: its releases from every
     * add-on ([StreamRepository.streams], with AIOStreams' Search API details) summed up by
     * `codes.afk.velvet.core.addons.summarizeQuality`, leaving out those this device won't play (an 8K release where
     * the decoders stop at 4K), with captions when an add-on offers at least one subtitle for it. Waits until every
     * add-on has answered or timed out, but never more than 20 seconds, and sums up what arrived by then. Null when no
     * release the player can open (a link) arrived.
     *
     * An answer is kept in memory (for the last few dozen videos) and on the device (the last 200), and trusted for 24
     * hours: a fresh one is returned at once with no request, a stale one is returned at once and asked for again in
     * the background, a missing one is asked for. So after a cold start the badges are there at once. A video is asked
     * about once. Callers asking about the same video at the same time share one request; if the caller running it is
     * cancelled, the next one waiting runs it again. Null is not kept, because it may come from a passing network
     * failure.
     */
    public suspend fun quality(type: ContentType, videoId: String): QualitySummary?

    /**
     * What is already known of [videoId], fresh or stale, from memory or the device, without asking the add-ons; null
     * when nothing is kept. A page that has to lay itself out before an answer can come (the title page's badges' row)
     * asks this.
     */
    public suspend fun known(type: ContentType, videoId: String): QualitySummary?
}
