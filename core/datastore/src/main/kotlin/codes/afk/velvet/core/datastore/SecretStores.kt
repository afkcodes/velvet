package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.TmdbToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private const val MANIFEST_SUFFIX = "/manifest.json"

/**
 * The add-ons the user installed, in their order. Add-on URLs embed the user's configuration and credentials, so the
 * list is kept encrypted (docs/ENGINEERING_STANDARDS.md, "Security"). This module is the only place URLs are stored.
 */
public interface InstalledAddonsStore {
    /** The installed add-ons in the user's order; empty when none, or when the stored list could not be read. */
    public val addons: Flow<List<InstalledAddon>>

    /**
     * Replaces the list with what [transform] makes of the current one. Updates run one at a time, so two quick calls
     * both apply. Throws [java.io.IOException] when the file can't be written; callers turn that into an error.
     */
    public suspend fun update(transform: (List<InstalledAddon>) -> List<InstalledAddon>)
}

/** The login for the owner's AIOStreams server, kept encrypted: it holds a password. */
public interface AiostreamsAccountStore {
    /** The account, or null when none is set (or the stored one could not be read). */
    public val account: Flow<AiostreamsAccount?>

    /** Stores [account], or forgets the account when it is null. Throws [java.io.IOException] on a write failure. */
    public suspend fun set(account: AiostreamsAccount?)
}

/** The viewer's TMDB token, kept encrypted as the add-ons' links are (ADR 0019). */
public interface TmdbTokenStore {
    /** The token, or null when none is set (or the stored one could not be read). */
    public val token: Flow<TmdbToken?>

    /** Stores [token], or forgets it when it is null. Throws [java.io.IOException] on a write failure. */
    public suspend fun set(token: TmdbToken?)
}

// These hold the secrets in the clear in memory while they are encoded, so their toString prints nothing.

@Serializable
internal data class StoredAddon(
    val url: String,
    val isAiostreams: Boolean = false,
    val isEnabled: Boolean = true,
) {
    override fun toString(): String = "StoredAddon(redacted)"
}

@Serializable internal data class StoredAddons(val addons: List<StoredAddon> = emptyList())

@Serializable
internal data class StoredAccount(val serverUrl: String, val uuid: String, val password: String) {
    override fun toString(): String = "StoredAccount(redacted)"
}

@Serializable internal data class StoredAccountFile(val account: StoredAccount? = null)

@Serializable
internal data class StoredTmdbToken(val token: String? = null) {
    override fun toString(): String = "StoredTmdbToken(redacted)"
}

internal class DataStoreInstalledAddonsStore(private val store: DataStore<StoredAddons>) : InstalledAddonsStore {
    // An entry that no longer parses is dropped rather than failing the whole list.
    override val addons: Flow<List<InstalledAddon>> =
        store.data.map { stored -> stored.addons.mapNotNull { it.toInstalled() } }

    override suspend fun update(transform: (List<InstalledAddon>) -> List<InstalledAddon>) {
        store.updateData { stored ->
            StoredAddons(transform(stored.addons.mapNotNull { it.toInstalled() }).map { it.toStored() })
        }
    }

    private fun StoredAddon.toInstalled(): InstalledAddon? =
        AddonUrl.parse(url)?.let { InstalledAddon(it, isAiostreams, isEnabled) }

    private fun InstalledAddon.toStored() = StoredAddon(url.reveal() + MANIFEST_SUFFIX, isAiostreams, isEnabled)
}

internal class DataStoreAiostreamsAccountStore(private val store: DataStore<StoredAccountFile>) :
    AiostreamsAccountStore {
    override val account: Flow<AiostreamsAccount?> =
        store.data.map { file -> file.account?.let { AiostreamsAccount(it.serverUrl, it.uuid, it.password) } }

    override suspend fun set(account: AiostreamsAccount?) {
        store.updateData {
            StoredAccountFile(account?.let { StoredAccount(it.serverUrl, it.uuid, it.password) })
        }
    }
}

internal class DataStoreTmdbTokenStore(private val store: DataStore<StoredTmdbToken>) : TmdbTokenStore {
    override val token: Flow<TmdbToken?> = store.data.map { stored -> stored.token?.let(TmdbToken::parse) }

    override suspend fun set(token: TmdbToken?) {
        store.updateData { StoredTmdbToken(token?.reveal()) }
    }
}
