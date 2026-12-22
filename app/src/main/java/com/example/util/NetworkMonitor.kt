package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.SyncNetworkMode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class NetworkStatus(
    val isOnline: Boolean = true,
    val isWifi: Boolean = false,
    val isCellular: Boolean = false,
    val isVpn: Boolean = false,
) {
    fun allowsSync(mode: SyncNetworkMode): Boolean = when {
        !isOnline -> false
        mode == SyncNetworkMode.WIFI_AND_CELLULAR -> true
        mode == SyncNetworkMode.WIFI_ONLY -> isWifi || (isVpn && !isCellular)
        mode == SyncNetworkMode.CELLULAR_ONLY -> isCellular && !isWifi
        else -> true
    }
}

object SyncPreferences {
    private const val PREFS_NAME = "cuzdanim_sync_prefs"
    private const val KEY_MODE = "sync_network_mode"

    fun loadMode(context: Context): SyncNetworkMode {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODE, SyncNetworkMode.WIFI_AND_CELLULAR.code)
        return SyncNetworkMode.fromCode(raw)
    }

    fun saveMode(context: Context, mode: SyncNetworkMode) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.code)
            .apply()
    }
}

object NetworkMonitor {
    @Suppress("DEPRECATION")
    fun currentStatus(context: Context): NetworkStatus {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkStatus(isOnline = false)
        val activeNetwork = cm.activeNetwork
        val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        var hasInternet = false
        var isWifi = false
        var isCellular = false
        var isVpn = false

        if (activeCaps != null) {
            isVpn = activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            val hasNetCap = activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val validated = activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            // On many VPN apps (custom DNS, WireGuard, split-tunnel), Android clears NET_CAPABILITY_VALIDATED
            // even though real internet traffic flows normally through the tunnel.
            hasInternet = hasNetCap && (validated || isVpn)
            isWifi = activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            isCellular = activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        }

        // When a VPN is active (or activeNetwork lacks transport hints), inspect all physical networks
        // so Wi-Fi-only / Cellular-only sync preferences still recognize the real underlying connection.
        if (isVpn || (!isWifi && !isCellular)) {
            for (net in cm.allNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    isVpn = true
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        hasInternet = true
                    }
                    continue
                }
                val netInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val netValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (netInternet) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    ) {
                        isWifi = true
                    }
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        isCellular = true
                    }
                    if (netValidated || isVpn) {
                        hasInternet = true
                    }
                }
            }
        }

        return NetworkStatus(
            isOnline = hasInternet,
            isWifi = isWifi,
            isCellular = isCellular,
            isVpn = isVpn,
        )
    }

    fun observeStatus(context: Context): Flow<NetworkStatus> = callbackFlow {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(NetworkStatus(isOnline = false))
            close()
            return@callbackFlow
        }

        trySend(currentStatus(appContext))

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentStatus(appContext))
            }

            override fun onLost(network: Network) {
                trySend(currentStatus(appContext))
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(currentStatus(appContext))
            }
        }

        // Remove NOT_VPN default restriction so callbacks fire properly when toggling VPN on/off.
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            trySend(currentStatus(appContext))
        }

        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // ignore
            }
        }
    }.distinctUntilChanged()
}
