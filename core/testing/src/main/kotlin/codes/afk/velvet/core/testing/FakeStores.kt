package codes.afk.velvet.core.testing

import codes.afk.velvet.core.datastore.AddonHealthStore
import codes.afk.velvet.core.datastore.AiostreamsAccountStore
import codes.afk.velvet.core.datastore.CachedIntroTimings
import codes.afk.velvet.core.datastore.CachedQuality
import codes.afk.velvet.core.datastore.HostConnectionsStore
import codes.afk.velvet.core.datastore.InstalledAddonsStore
import codes.afk.velvet.core.datastore.IntroTimingsStore
import codes.afk.velvet.core.datastore.LastBackupStore
import codes.afk.velvet.core.datastore.PlayerChoicesStore
import codes.afk.velvet.core.datastore.PreferencesStore
import codes.afk.velvet.core.datastore.QualityStore
import codes.afk.velvet.core.datastore.RecentSearchesStore
import codes.afk.velvet.core.datastore.TmdbTokenStore
import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.LastBackup
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.TmdbToken
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** An in-memory [InstalledAddonsStore]. Set [failWith] to make writes fail the way a full disk does. */
public class FakeInstalledAddonsStore(initial: List<InstalledAddon> = emptyList()) : InstalledAddonsStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val addons: Flow<List<InstalledAddon>> = state

    override suspend fun update(transform: (List<InstalledAddon>) -> List<InstalledAddon>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [AiostreamsAccountStore]. Set [failWith] to make writes fail. */
public class FakeAiostreamsAccountStore(initial: AiostreamsAccount? = null) : AiostreamsAccountStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [set] throws it. */
    public var failWith: IOException? = null

    override val account: Flow<AiostreamsAccount?> = state

    override suspend fun set(account: AiostreamsAccount?) {
        failWith?.let { throw it }
        state.value = account
    }
}

/** An in-memory [TmdbTokenStore]. Set [failWith] to make writes fail. */
public class FakeTmdbTokenStore(initial: TmdbToken? = null) : TmdbTokenStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [set] throws it. */
    public var failWith: IOException? = null

    override val token: Flow<TmdbToken?> = state

    override suspend fun set(token: TmdbToken?) {
        failWith?.let { throw it }
        state.value = token
    }
}

/** An in-memory [PreferencesStore]. Set [failWith] to make writes fail. */
public class FakePreferencesStore(initial: AppPreferences = AppPreferences()) : PreferencesStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val preferences: Flow<AppPreferences> = state

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [AddonHealthStore]. Set [failWith] to make writes fail. */
public class FakeAddonHealthStore(initial: Map<AddonKey, List<AddonCall>> = emptyMap()) : AddonHealthStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val calls: Flow<Map<AddonKey, List<AddonCall>>> = state

    override suspend fun update(transform: (Map<AddonKey, List<AddonCall>>) -> Map<AddonKey, List<AddonCall>>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [RecentSearchesStore]. Set [failWith] to make writes fail. */
public class FakeRecentSearchesStore(initial: List<String> = emptyList()) : RecentSearchesStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val queries: Flow<List<String>> = state

    override suspend fun update(transform: (List<String>) -> List<String>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [PlayerChoicesStore]. Set [failWith] to make writes fail. */
public class FakePlayerChoicesStore(initial: PlayerChoices = PlayerChoices()) : PlayerChoicesStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val choices: Flow<PlayerChoices> = state

    override suspend fun update(transform: (PlayerChoices) -> PlayerChoices) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [QualityStore]. Set [failWith] to make writes fail. */
public class FakeQualityStore(initial: Map<String, CachedQuality> = emptyMap()) : QualityStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val entries: Flow<Map<String, CachedQuality>> = state

    override suspend fun update(transform: (Map<String, CachedQuality>) -> Map<String, CachedQuality>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [IntroTimingsStore]. Set [failWith] to make writes fail. */
public class FakeIntroTimingsStore(initial: Map<String, CachedIntroTimings> = emptyMap()) : IntroTimingsStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val entries: Flow<Map<String, CachedIntroTimings>> = state

    override suspend fun update(transform: (Map<String, CachedIntroTimings>) -> Map<String, CachedIntroTimings>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}

/** An in-memory [LastBackupStore]. Set [failWith] to make writes fail. */
public class FakeLastBackupStore(initial: LastBackup? = null) : LastBackupStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [set] throws it. */
    public var failWith: IOException? = null

    override val last: Flow<LastBackup?> = state

    override suspend fun set(backup: LastBackup) {
        failWith?.let { throw it }
        state.value = backup
    }
}

/** An in-memory [HostConnectionsStore]. Set [failWith] to make writes fail the way a full disk does. */
public class FakeHostConnectionsStore(initial: Map<String, HostConnections> = emptyMap()) : HostConnectionsStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val hosts: Flow<Map<String, HostConnections>> = state

    override suspend fun update(transform: (Map<String, HostConnections>) -> Map<String, HostConnections>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}
