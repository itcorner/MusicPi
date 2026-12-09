package com.example.musicpi

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.Inet4Address
import kotlin.coroutines.resume

/** The Pis on the network. Searches as long as the flow is collected. */
fun discoverServers(context: Context): Flow<List<FoundServer>> = callbackFlow {
    val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    val found = LinkedHashMap<String, FoundServer>()
    val toResolve = Channel<NsdServiceInfo>(Channel.UNLIMITED)

    val listener = object : NsdManager.DiscoveryListener {
        override fun onServiceFound(service: NsdServiceInfo) {
            toResolve.trySend(service)
        }

        override fun onServiceLost(service: NsdServiceInfo) {
            launch {
                found.remove(service.serviceName)
                send(found.values.toList())
            }
        }

        override fun onDiscoveryStarted(serviceType: String) = Unit
        override fun onDiscoveryStopped(serviceType: String) = Unit

        // For example without the permission for the local network. Typing the address still works.
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
    }

    // Android looks up the details of only one service at a time.
    launch {
        for (service in toResolve) {
            val server = nsd.resolve(service) ?: continue
            found[service.serviceName] = server
            send(found.values.toList())
        }
    }
    send(emptyList())
    nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    awaitClose { nsd.stopServiceDiscovery(listener) }
}

// The replacement needs Android 14; this works on every version the app supports.
@Suppress("DEPRECATION")
private suspend fun NsdManager.resolve(service: NsdServiceInfo): FoundServer? = suspendCancellableCoroutine { result ->
    resolveService(service, object : NsdManager.ResolveListener {
        override fun onServiceResolved(resolved: NsdServiceInfo) {
            result.resume(
                foundServer(
                    name = resolved.serviceName,
                    announcedUrl = resolved.attributes["url"]?.decodeToString(),
                    ipAddresses = listOfNotNull((resolved.host as? Inet4Address)?.hostAddress),
                    port = resolved.port,
                    announcedId = resolved.attributes["id"]?.decodeToString(),
                ),
            )
        }

        override fun onResolveFailed(failed: NsdServiceInfo, errorCode: Int) = result.resume(null)
    })
}
