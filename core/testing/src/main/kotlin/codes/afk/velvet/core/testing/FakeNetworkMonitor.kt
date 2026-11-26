package codes.afk.velvet.core.testing

import codes.afk.velvet.core.data.NetworkMonitor
import codes.afk.velvet.core.model.Transport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A [NetworkMonitor] the test switches: [online] is whether the device has a connection right now, [kind] the kind of
 * network it is.
 */
public class FakeNetworkMonitor(initiallyOnline: Boolean = true, initialKind: Transport? = Transport.Wifi) :
    NetworkMonitor {
    /** Set `value` to lose or regain the connection. */
    public val online: MutableStateFlow<Boolean> = MutableStateFlow(initiallyOnline)

    /** Set `value` to move to another kind of network, or to none. */
    public val kind: MutableStateFlow<Transport?> = MutableStateFlow(initialKind)

    override val isOnline: Flow<Boolean> = online

    override val transport: Flow<Transport?> = kind
}
