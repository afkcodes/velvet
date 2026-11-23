package codes.afk.velvet.core.model

/**
 * Whether one release can start at once, as facts. [cached] is true when a debrid or Usenet service already holds the
 * file, false when it must fetch it first (the release starts slower, or not at all), null when nothing says. [service]
 * is that service as AIOStreams names it (`realdebrid`, `torbox`, `easynews`), null when unknown.
 */
public data class ReleaseAvailability(val cached: Boolean?, val service: String?) {
    public companion object {
        /** Nothing is known about the release. */
        public val Unknown: ReleaseAvailability = ReleaseAvailability(cached = null, service = null)
    }
}
