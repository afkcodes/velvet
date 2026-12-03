package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.SaidLength
import codes.afk.velvet.core.addons.runtimeOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail

/**
 * How long [videoId] is said to be by [detail], its title's meta (null when no add-on has it). The runtime is the
 * title's, as ranking reads it ([ViewingLoader]): a film's own, and a series' typical episode's, which says nothing of
 * a special (season 0), of an episode whose season isn't said, or of an extra that a film's meta lists.
 */
public fun saidLengthOf(type: ContentType, videoId: String, detail: MetaDetail?): SaidLength {
    val runtime = runtimeOf(detail?.runtime)
    val entry = detail?.videos?.firstOrNull { it.id == videoId }
    val isExtra = entry != null && entry.id != detail.id
    return when {
        type == ContentType.Movie && !isExtra -> SaidLength.Film(runtime)
        type == ContentType.Series && (entry?.season ?: 0) > 0 -> SaidLength.Episode(runtime)
        else -> SaidLength.Unsaid
    }
}
