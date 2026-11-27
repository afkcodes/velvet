package codes.afk.velvet.core.playback

import android.net.Uri
import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where links led when they were last opened. An add-on's `/resolve/` link (AIOStreams, Torrentio) asks the debrid
 * service for a download link every time it is opened and redirects there; a film's start opens its file several times
 * (the first read, the index at the file's end, the resume point), and every seek, read-ahead piece and parallel
 * connection opens it again. Once a link has redirected, later opens go straight to where it led ([RedirectingSource]),
 * for as long as that answers.
 *
 * In memory only, for the process, each for at most [KEEP_MS] and the newest [MAX_LINKS] links: a debrid link is a
 * secret, like a manifest URL, so it is never stored, logged or shown. Shared by every player, its read-ahead and the
 * warm-up, so a start the title page got ready goes straight to the file too.
 */
@Singleton
internal class RedirectMemory(private val nowMs: () -> Long) {
    @Inject constructor() : this(SystemClock::elapsedRealtime)

    private class Landing(val target: Uri, val atMs: Long)

    // Guards the landings; nothing blocks while it is held.
    private val lock = Any()

    private val landings =
        object : LinkedHashMap<Uri, Landing>(MAX_LINKS, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Uri, Landing>?): Boolean = size > MAX_LINKS
        }

    /** Where [link] led when it was last opened, if that was within [KEEP_MS]; null otherwise. */
    fun targetOf(link: Uri): Uri? =
        synchronized(lock) {
            val landing = landings[link] ?: return null
            if (nowMs() - landing.atMs < KEEP_MS) {
                landing.target
            } else {
                landings.remove(link)
                null
            }
        }

    /** [link] redirected to [target] just now. */
    fun remember(link: Uri, target: Uri) {
        synchronized(lock) { landings[link] = Landing(target, nowMs()) }
    }

    /** Where [link] led no longer answers, or the start it served heard nothing: it is opened afresh next time. */
    fun forget(link: Uri) {
        synchronized(lock) { landings.remove(link) }
    }

    private val routes =
        object : LinkedHashMap<Uri, LinkRoute>(MAX_LINKS, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Uri, LinkRoute>?): Boolean = size > MAX_LINKS
        }

    /**
     * Whether [link] was just opened by another [route] than the open before it: its first open, a redirect followed
     * again, where it led reached, the fall back to the link after that failed. Only those are logged, not every
     * read-ahead piece and seek that goes the way the last one did.
     */
    fun routeChanged(link: Uri, route: LinkRoute): Boolean = synchronized(lock) { routes.put(link, route) != route }

    companion object {
        /** A debrid link lasts hours; an hour keeps well inside that, and a film's start and seeks well inside it. */
        const val KEEP_MS: Long = 60 * 60 * 1_000L

        /** Far more links than a session opens: each player follows one, the warm-up one more. */
        const val MAX_LINKS: Int = 32

        private const val LOAD_FACTOR = 0.75f
    }
}
