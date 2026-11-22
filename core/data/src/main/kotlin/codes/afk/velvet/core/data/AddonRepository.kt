package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import kotlinx.coroutines.flow.Flow

/**
 * The add-ons the user installed. The list and its order live in the encrypted store; manifests are cached in the
 * database, so the list shows at once and refreshing it never blocks.
 */
public interface AddonRepository {
    /**
     * The installed add-ons in the user's order, each with its cached manifest. An add-on whose manifest isn't cached
     * yet is left out until [refreshManifests] has fetched it.
     */
    public val addons: Flow<List<Addon>>

    /**
     * Installs the add-on at [rawUrl] (a manifest URL, or its `stremio://` form) after fetching its manifest. Adding an
     * add-on that is already installed refreshes it. [isAiostreams] makes it the user's AIOStreams add-on, replacing
     * any earlier one. Fails with [codes.afk.velvet.core.common.DomainError.NotAnAddon] when the link isn't a manifest.
     */
    public suspend fun add(rawUrl: String, isAiostreams: Boolean = false): Outcome<Addon>

    /** Uninstalls the add-on and forgets everything cached from it. Removing one that isn't installed succeeds. */
    public suspend fun remove(url: AddonUrl): Outcome<Unit>

    /** Moves the add-on to position [toIndex] (clamped to the list); the others keep their relative order. */
    public suspend fun reorder(url: AddonUrl, toIndex: Int): Outcome<Unit>

    /** Marks [url] as the user's AIOStreams add-on, or clears the mark when it is null. */
    public suspend fun markAiostreams(url: AddonUrl?): Outcome<Unit>

    /**
     * Fetches the manifests again. Unless [force] is set, manifests fetched within the last hour are left alone, so
     * starting the app often costs nothing; opening the add-on list forces. An add-on that doesn't answer keeps its
     * cached manifest. Fails only when every add-on asked failed.
     */
    public suspend fun refreshManifests(force: Boolean = false): Outcome<Unit>
}
