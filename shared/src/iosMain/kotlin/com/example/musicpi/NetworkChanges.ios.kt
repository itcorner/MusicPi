package com.example.musicpi

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import platform.Network.nw_interface_get_name
import platform.Network.nw_path_enumerate_interfaces
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.darwin.dispatch_get_main_queue

/**
 * Emits whenever the network the phone uses changes or goes away: Wi-Fi off, airplane mode, a VPN starting or
 * stopping. Not for the network in use when collecting starts. Watches only while collected.
 */
@OptIn(ExperimentalForeignApi::class)
fun networkChanges(): Flow<Unit> = callbackFlow {
    val monitor = nw_path_monitor_create()
    var last: String? = null
    nw_path_monitor_set_update_handler(monitor) { path ->
        // Whether there is a network, and through which interfaces (en0 for Wi-Fi, pdp_ip0 for mobile data, utun for
        // a VPN): a change in either is a change of network.
        val interfaces = mutableListOf<String>()
        nw_path_enumerate_interfaces(path) { networkInterface ->
            nw_interface_get_name(networkInterface)?.toKString()?.let(interfaces::add)
            true
        }
        val now = "${nw_path_get_status(path)} ${interfaces.joinToString()}"
        // The monitor reports the network in use as soon as it starts; that is no change.
        if (last != null && now != last) trySend(Unit)
        last = now
    }
    nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
    nw_path_monitor_start(monitor)
    awaitClose { nw_path_monitor_cancel(monitor) }
}.conflate()
