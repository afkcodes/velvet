package codes.afk.velvet.core.testing

import codes.afk.velvet.core.data.NetworkMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A [NetworkMonitor] the test switches: [online] is what the device's connection is right now. */
public class FakeNetworkMonitor(initiallyOnline: Boolean = true) : NetworkMonitor {
    /** Set `value` to lose or regain the connection. */
    public val online: MutableStateFlow<Boolean> = MutableStateFlow(initiallyOnline)

    override val isOnline: Flow<Boolean> = online
}
