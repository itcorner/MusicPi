package com.example.musicpi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Emits whenever the network the phone uses changes or goes away: Wi-Fi off, airplane mode, a VPN starting or
 * stopping. Not for the network in use when collecting starts. Watches only while collected.
 */
fun networkChanges(context: Context): Flow<Unit> = callbackFlow {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val callback = object : ConnectivityManager.NetworkCallback() {
        // Android reports the network in use right after registering; that is no change.
        private var current: Network? = connectivity.activeNetwork

        override fun onAvailable(network: Network) {
            if (network != current) {
                current = network
                trySend(Unit)
            }
        }

        override fun onLost(network: Network) {
            if (network == current) {
                current = null
                trySend(Unit)
            }
        }
    }
    connectivity.registerDefaultNetworkCallback(callback)
    awaitClose { connectivity.unregisterNetworkCallback(callback) }
}.conflate()
