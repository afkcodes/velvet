package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.Subtitle

private const val PER_LANGUAGE = 3

/**
 * The external subtitle files to give the player: the ones the stream offers, then the add-ons' ([byLanguage], from
 * `SubtitleRepository`) in the [preferred] languages, at most three each. The player fetches every file it is given
 * when it starts, so a title with a hundred languages must not hand over all of them. A file offered twice appears
 * once.
 */
public fun mergeSubtitles(
    own: List<Subtitle>,
    byLanguage: Map<String, List<Subtitle>>,
    preferred: List<String>,
): List<Subtitle> {
    val wanted = preferred.map { it.lowercase() }.toSet()
    val known = own.mapTo(mutableSetOf()) { it.url }
    val fromAddons =
        byLanguage
            .filterKeys { it.lowercase() in wanted }
            .values
            .flatMap { files -> files.filter { it.url !in known }.take(PER_LANGUAGE) }
    return own + fromAddons.distinctBy { it.url }
}
