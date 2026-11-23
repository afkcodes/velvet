package codes.afk.velvet.core.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** Whether the device has a connection, the one source every screen reads to say "offline". */
public interface NetworkMonitor {
    /**
     * True while the device has a network that reaches the internet, false while it has none, following changes (the
     * current value first). A network that is up but whose internet check has not passed counts as online: the add-ons
     * may live on the home network, so only having no connection at all is "offline".
     */
    public val isOnline: Flow<Boolean>
}

@Singleton
internal class ConnectivityNetworkMonitor @Inject constructor(@ApplicationContext private val context: Context) :
    NetworkMonitor {
    override val isOnline: Flow<Boolean> = callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    trySend(capabilities.hasInternet())
                }

                override fun onLost(network: Network) {
                    trySend(false)
                }
            }
        // The current state at once: the callback only reports changes after it, and nothing at all offline.
        trySend(manager.activeNetwork?.let(manager::getNetworkCapabilities)?.hasInternet() == true)
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }
        .conflate()
        .distinctUntilChanged()
}

private fun NetworkCapabilities.hasInternet(): Boolean = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
