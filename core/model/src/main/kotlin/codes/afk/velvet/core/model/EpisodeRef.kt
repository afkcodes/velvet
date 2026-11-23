package codes.afk.velvet.core.model

/** Where an episode sits in its series: the season and the number within it. */
public data class EpisodeRef(val season: Int, val number: Int) : Comparable<EpisodeRef> {
    override fun compareTo(other: EpisodeRef): Int = compareValuesBy(this, other, { it.season }, { it.number })

    public companion object {
        /** The place named by an episode id such as `tt0903747:1:3`; null for a movie id or anything else. */
        public fun of(videoId: String): EpisodeRef? {
            val parts = videoId.split(':')
            val season = parts.getOrNull(1)?.toIntOrNull()
            val number = parts.getOrNull(2)?.toIntOrNull()
            return if (season != null && number != null) EpisodeRef(season, number) else null
        }
    }
}
