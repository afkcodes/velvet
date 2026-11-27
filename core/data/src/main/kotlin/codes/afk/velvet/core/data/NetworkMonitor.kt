package codes.afk.velvet.core.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import codes.afk.velvet.core.model.Transport
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The device's connection: the one source every screen reads to say "offline", and what kind of network it is. */
public interface NetworkMonitor {
    /**
     * True while the device has a network that reaches the internet, false while it has none, following changes (the
     * current value first). A network that is up but whose internet check has not passed counts as online: the add-ons
     * may live on the home network, so only having no connection at all is "offline".
     */
    public val isOnline: Flow<Boolean>

    /**
     * The kind of network the device uses now (Wi-Fi, mobile data, wired), following changes (the current one first);
     * null while it has none, or one of another kind. Only the kind: knowing which Wi-Fi would take a permission.
     */
    public val transport: Flow<Transport?>

    /**
     * True while the network the device uses costs by the byte (mobile data, or a hotspot the system marks metered),
     * following changes (the current state first); true with no network. A start got ready ahead then fetches its link
     * and index, not its media.
     */
    public val isMetered: Flow<Boolean>
}

@Singleton
internal class ConnectivityNetworkMonitor @Inject constructor(@ApplicationContext private val context: Context) :
    NetworkMonitor {
    /** The default network's capabilities, following changes; null while there is none. */
    private val capabilities: Flow<NetworkCapabilities?> = callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    trySend(capabilities)
                }

                override fun onLost(network: Network) {
                    trySend(null)
                }
            }
        // The current state at once: the callback only reports changes after it, and nothing at all offline.
        trySend(manager.activeNetwork?.let(manager::getNetworkCapabilities))
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }
        .conflate()

    override val isOnline: Flow<Boolean> = capabilities.map { it?.hasInternet() == true }.distinctUntilChanged()

    override val transport: Flow<Transport?> = capabilities.map { it?.transport() }.distinctUntilChanged()

    override val isMetered: Flow<Boolean> =
        capabilities
            .map { it?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true }
            .distinctUntilChanged()
}

private fun NetworkCapabilities.hasInternet(): Boolean = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

/**
 * The kind of network these capabilities are of. A VPN (Tailscale) reports the network under it too, so the kind is
 * that network's.
 */
private fun NetworkCapabilities.transport(): Transport? =
    when {
        hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.Wired
        hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.Wifi
        hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.Cellular
        else -> null
    }
