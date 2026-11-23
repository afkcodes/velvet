package codes.afk.velvet.core.testing

import codes.afk.velvet.core.datastore.AiostreamsAccountStore
import codes.afk.velvet.core.datastore.InstalledAddonsStore
import codes.afk.velvet.core.datastore.PlayerChoicesStore
import codes.afk.velvet.core.datastore.PreferencesStore
import codes.afk.velvet.core.datastore.RecentSearchesStore
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.PlayerChoices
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
