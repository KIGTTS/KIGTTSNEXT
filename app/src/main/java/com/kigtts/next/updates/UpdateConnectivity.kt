package com.kigtts.next.updates

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** A null value waits for a usable default route. A new route also wakes a failed check. */
internal fun appUpdateNetwork(context: Context): Flow<Long?> = callbackFlow {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    var available: Network? = null
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            available = network.takeIf {
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
            }
            trySend(available?.networkHandle)
        }

        override fun onLost(network: Network) {
            if (network == available) {
                available = null
                trySend(null)
            }
        }
    }
    val registered = manager != null && runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
    if (!registered) trySend(0L)
    awaitClose { if (registered) runCatching { manager?.unregisterNetworkCallback(callback) } }
}.conflate()
