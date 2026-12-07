package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.readDetail
import codes.afk.velvet.core.addons.protocol.readSummary
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaSummary

/**
 * A title's detail as an add-on wrote it, the `meta` of its answer, kept as [text] with only the members Velvet reads:
 * the form it is cached in. It is read only as far as each caller needs: [summary], for a card or a hero, steps over
 * the episodes, the bulk of a series' detail; [detail], for a title's page, reads them all. Each read is traced
 * (`meta.summary`, `meta.detail`) with the length of the text in characters.
 */
public class MetaJson(public val text: String) {
    /** What a card or a hero shows, with the video [videoId] when one is asked about; null when it can't be read. */
    public fun summary(videoId: String? = null): MetaSummary? =
        traced({ "meta.summary chars=${text.length}" }) { readSummary(text, videoId) }

    /** The whole detail, episodes and all; null when it can't be read. */
    public fun detail(): MetaDetail? = traced({ "meta.detail chars=${text.length}" }) { readDetail(text) }
}
