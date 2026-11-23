package codes.afk.velvet.core.navigation.stage

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey

/**
 * A key at its place: which tab's stack, how deep, and what.
 *
 * Its [contentKey] is the identity the entry decorators keep state under. A key alone is not one: the same stream list
 * can sit on two tabs' stacks, and each of those is a page with its own scroll and its own ViewModel. An entry's depth
 * never changes while it lives (stacks only grow and shrink at the top), so the key is stable for as long as the entry.
 */
public data class Placed(val root: NavKey, val depth: Int, val key: NavKey) {
    val contentKey: String
        get() = "$root/$depth/$key"
}

/** Where a page sits on its stack, from what [rememberStageEntries] put on it. */
internal val NavEntry<Placed>.place: Placed
    get() = metadata[PLACE_KEY] as? Placed ?: error("An entry on the stage did not come from rememberStageEntries")

internal const val PLACE_KEY = "codes.afk.velvet.place"

/** What a destination tells the stage about how it comes and goes, as its entry's metadata. */
public object StageMetadata {
    /**
     * The page cross-fades in and out instead of sliding: for the one page whose arrival turns the screen (the player),
     * where Uta, which never turns, has only its reduced-motion cross-fade to offer.
     */
    public fun crossFade(): Map<String, Any> = mapOf(CROSS_FADE_KEY to true)
}

/** The page arrives and leaves as a cross-fade ([StageMetadata.crossFade]). */
internal val NavEntry<Placed>.crossFades: Boolean
    get() = metadata[CROSS_FADE_KEY] == true

private const val CROSS_FADE_KEY = "codes.afk.velvet.crossFade"
