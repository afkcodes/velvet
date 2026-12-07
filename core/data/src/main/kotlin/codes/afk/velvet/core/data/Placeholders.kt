package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.opensWithoutFetching
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.key
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The releases that turned out to be placeholder clips ("not available", "downloading") when the player opened them, by
 * video, so that nothing picks them again by itself: Play, Resume, the next episode, a step down, the failure card. A
 * list of sources marks them, with how long the clip was ([SeenPlaceholders.clipOf]), and the viewer may still choose
 * one by hand. In memory, for the process: a service that was downloading may have the file by the next start. Told by
 * what they are ([PlayedRelease]), never by link.
 */
@Singleton
public class Placeholders @Inject constructor() {
    private val seen = MutableStateFlow<Map<String, SeenPlaceholders>>(emptyMap())

    /** Those of [videoId], following what is seen. */
    public fun of(videoId: String): Flow<SeenPlaceholders> =
        seen.map { it[videoId] ?: SeenPlaceholders.None }.distinctUntilChanged()

    /** Those of [videoId] seen so far. */
    public fun seen(videoId: String): SeenPlaceholders = seen.value[videoId] ?: SeenPlaceholders.None

    /** [choice] opened a placeholder: a [clip] of that length. */
    public fun add(choice: ChosenStream, clip: Duration): Unit =
        change(choice) { it + (playedReleaseOf(choice) to clip) }

    /** [choice] opened the real video: its service has it now. */
    public fun remove(choice: ChosenStream) {
        val release = choice.release?.takeIf { it in seen(choice.videoId) } ?: return
        change(choice) { seen -> seen.filterKeys { !it.names(release) } }
    }

    private fun change(
        choice: ChosenStream,
        transform: (Map<PlayedRelease, Duration>) -> Map<PlayedRelease, Duration>,
    ) = seen.update { it + (choice.videoId to SeenPlaceholders(transform(it[choice.videoId]?.clips.orEmpty()))) }
}

/** The placeholders seen of one video, each with how long its clip plays ([clips]). */
public data class SeenPlaceholders(internal val clips: Map<PlayedRelease, Duration>) {
    public operator fun contains(release: Release): Boolean = clipOf(release) != null

    /** How long the clip plays that [release] opened in place of the video; null for one that isn't a placeholder. */
    public fun clipOf(release: Release): Duration? = clips.entries.firstOrNull { it.key.names(release) }?.value

    public companion object {
        public val None: SeenPlaceholders = SeenPlaceholders(emptyMap())
    }
}

/**
 * Whether this is [release]: the same file from the same add-on, as another add-on may have the real one. A release
 * whose file can't be told ([isSameFileAs] needs a file's name and group, or a name and a size) is told by all there is
 * of it.
 */
private fun PlayedRelease.names(release: Release): Boolean =
    addon == release.addon.key.value && (release.isSameFileAs(this) || playedReleaseOf(release) == this)

/**
 * Those of these releases (best first) that Play may start when it passes over the placeholders [seen]: all of them in
 * their order when the first isn't one, else only those whose opening makes no service fetch anything, as Play never
 * falls to one that may start a download. May be empty. Traced as `placeholders.without` with the number of releases.
 */
public fun List<Release>.without(seen: SeenPlaceholders): List<Release> =
    traced({ "placeholders.without n=$size" }) {
        val real = filterNot { it in seen }
        val passesOver = firstOrNull()?.let { it in seen } == true
        if (passesOver) real.filter { it.opensWithoutFetching } else real
    }

/**
 * What Play chooses among of these releases (best first): those [without] the placeholders [seen]; when that leaves
 * none, all of them still, as a service may have the file by now. The player looks at what it opens, so a placeholder
 * is found again and never plays as the film.
 */
public fun List<Release>.forPlay(seen: SeenPlaceholders): List<Release> = without(seen).ifEmpty { this }
