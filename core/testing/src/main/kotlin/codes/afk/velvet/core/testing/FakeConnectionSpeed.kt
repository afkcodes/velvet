package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ConnectionSpeedRepository
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.PlayerChoicesRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.ViewingLoader
import codes.afk.velvet.core.datastore.ConnectionSpeedStore
import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.Transport
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * A [ConnectionSpeedRepository] the test sets: [speed] is the usual speed over the network in use now (null: never
 * measured), and [recorded] every sample the player reported.
 */
public class FakeConnectionSpeedRepository(initial: ConnectionSpeed? = null) : ConnectionSpeedRepository {
    /** Set `value` to make the connection known, or unknown. */
    public val speed: MutableStateFlow<ConnectionSpeed?> = MutableStateFlow(initial)

    /** The samples [record] was given, in order. */
    public val recorded: MutableList<Long> = mutableListOf()

    override val current: Flow<ConnectionSpeed?> = speed

    override suspend fun record(bitsPerSecond: Long): Outcome<Unit> {
        recorded += bitsPerSecond
        return Outcome.Success(Unit)
    }
}

/**
 * The [ViewingLoader] ranking reads, over fakes: the viewer's [preferences], the connection's [speeds] (unknown by
 * default, so ranking is as without them), the titles' [meta] (for their runtimes) and what the viewer picked in the
 * player ([choices]: the audio language a title is watched in).
 */
public fun viewingLoader(
    preferences: PreferencesRepository = FakePreferencesRepository(),
    speeds: ConnectionSpeedRepository = FakeConnectionSpeedRepository(),
    meta: MetaRepository = FakeMetaRepository(),
    choices: PlayerChoicesRepository = FakePlayerChoicesRepository(),
): ViewingLoader = ViewingLoader(preferences, speeds, meta, choices)

/** An in-memory [ConnectionSpeedStore]. Set [failWith] to make writes fail the way a full disk does. */
public class FakeConnectionSpeedStore(initial: Map<Transport, Long> = emptyMap()) : ConnectionSpeedStore {
    private val state = MutableStateFlow(initial)

    /** When set, every [update] throws it. */
    public var failWith: IOException? = null

    override val speeds: Flow<Map<Transport, Long>> = state

    override suspend fun update(transform: (Map<Transport, Long>) -> Map<Transport, Long>) {
        failWith?.let { throw it }
        state.update(transform)
    }
}
