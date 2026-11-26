package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.ConnectionSpeedStore
import codes.afk.velvet.core.model.ConnectionSpeed
import javax.inject.Inject
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * How much a new sample moves the usual speed: a fifth, so a slow evening shows within a few minutes of playing, and
 * one bad window doesn't undo a week of good ones.
 */
private const val SAMPLE_WEIGHT = 0.2

/**
 * The download speed the device usually sustains over each kind of network (Wi-Fi, mobile data, wired), learned while
 * videos play and kept on the device: ranking weighs releases against it, and the stats show it.
 */
public interface ConnectionSpeedRepository {
    /**
     * The usual speed over the kind of network the device uses now, following changes of network and new samples; null
     * until one has been measured over it, and while there is no network.
     */
    public val current: Flow<ConnectionSpeed?>

    /** Learns [bitsPerSecond], a sustained speed just measured over the network in use now. */
    public suspend fun record(bitsPerSecond: Long): Outcome<Unit>
}

internal class DefaultConnectionSpeedRepository
@Inject
constructor(private val store: ConnectionSpeedStore, private val network: NetworkMonitor) : ConnectionSpeedRepository {
    override val current: Flow<ConnectionSpeed?> =
        combine(network.transport, store.speeds) { transport, speeds ->
                transport?.let { kind -> speeds[kind]?.let { ConnectionSpeed(kind, it) } }
            }
            .distinctUntilChanged()

    override suspend fun record(bitsPerSecond: Long): Outcome<Unit> {
        val transport = network.transport.first()
        if (transport == null || bitsPerSecond <= 0) return Outcome.Success(Unit)
        return storage {
            store.update { speeds -> speeds + (transport to movingAverage(speeds[transport], bitsPerSecond)) }
        }
    }
}

/** The usual speed once [sample] is learned: the first sample as it is, then each moving it by [SAMPLE_WEIGHT]. */
internal fun movingAverage(usual: Long?, sample: Long): Long =
    if (usual == null) sample else (usual + (sample - usual) * SAMPLE_WEIGHT).roundToLong()
