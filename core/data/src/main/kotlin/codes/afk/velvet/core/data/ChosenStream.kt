package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.Subtitle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The release the viewer chose for [videoId], with what the player needs besides the link: [subtitles] the add-on
 * offered with it and the languages to prefer. It lives in memory only (see [ChosenStreamHolder]); printing it shows
 * neither the stream's link nor a subtitle link.
 *
 * @property release what is known of the release (its add-on, quality, service, size and name), when the list knew.
 * @property creditsStartMs where the credits begin when the add-on says so (the protocol has no field for it yet, so
 *   nothing sets it today); the player falls back to the container's chapters, then to the last 40 seconds.
 */
public class ChosenStream(
    public val videoId: String,
    public val title: String,
    public val stream: Stream,
    public val subtitles: List<Subtitle>,
    public val preferredAudioLanguages: List<String>,
    public val preferredSubtitleLanguages: List<String>,
    public val release: Release? = null,
    public val creditsStartMs: Long? = null,
) {
    /**
     * What ties this release to the other episodes of its series, so the next one can follow on in the same release.
     */
    public val bingeGroup: String?
        get() = stream.hints.bingeGroup

    override fun toString(): String = "ChosenStream(videoId=$videoId, title=$title)"
}

/**
 * Hands the stream chosen in the stream list to the player. A stream's link carries debrid credentials, and the
 * navigation back stack is written to disk, so the link never rides in a navigation key: the list [set]s the choice
 * right before it navigates, and the player [get]s it. After the process dies there is nothing here, and the player
 * sends the viewer back to the list.
 *
 * Holds one choice, the latest, and keeps it after it was read: the player may be recreated, and Home may resume the
 * release again.
 */
@Singleton
public class ChosenStreamHolder @Inject constructor() {
    @Volatile private var chosen: ChosenStream? = null

    /** Remembers [choice], replacing any earlier one. */
    public fun set(choice: ChosenStream) {
        chosen = choice
    }

    /** The choice made for [videoId], or null when none was made for it (or the process was restarted since). */
    public fun get(videoId: String): ChosenStream? = chosen?.takeIf { it.videoId == videoId }
}

/** The device's language as add-ons and files spell it: the three-letter code and the two-letter one. */
public fun preferredLanguageCodes(locale: Locale = Locale.getDefault()): List<String> =
    listOf(locale.isO3Language, locale.language).filter { it.isNotEmpty() }.distinct()
