package com.example.musicpi

import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import platform.Foundation.NSData
import platform.Foundation.NSNetService
import platform.Foundation.NSNetServiceBrowser
import platform.Foundation.NSNetServiceBrowserDelegateProtocol
import platform.Foundation.NSNetServiceDelegateProtocol
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.darwin.NSObject
import platform.posix.memcpy

/** The Pis on the network. Searches as long as the flow is collected. */
fun discoverServers(): Flow<List<FoundServer>> = callbackFlow {
    val found = LinkedHashMap<String, FoundServer>()
    // iOS does not keep these alive while it looks up their details, so the app has to.
    val services = mutableMapOf<String, NSNetService>()

    val details = object : NSObject(), NSNetServiceDelegateProtocol {
        override fun netServiceDidResolveAddress(sender: NSNetService) {
            val records = sender.TXTRecordData()?.let { NSNetService.dictionaryFromTXTRecordData(it) }
            // iOS looks up .local names by itself, but not over a VPN: the IP addresses are remembered for then.
            val ipAddresses = sender.addresses.orEmpty().mapNotNull { (it as? NSData)?.toByteArray()?.let(::ipv4Address) }
            val server = foundServer(sender.name, (records?.get("url") as? NSData)?.text(), ipAddresses,
                port = sender.port.toInt(), announcedId = (records?.get("id") as? NSData)?.text())
            if (server != null) {
                found[sender.name] = server
                trySend(found.values.toList())
            }
        }
    }
    val browserEvents = object : NSObject(), NSNetServiceBrowserDelegateProtocol {
        @ObjCSignatureOverride
        override fun netServiceBrowser(browser: NSNetServiceBrowser, didFindService: NSNetService, moreComing: Boolean) {
            services[didFindService.name] = didFindService
            didFindService.delegate = details
            didFindService.resolveWithTimeout(5.0)
        }

        @ObjCSignatureOverride
        override fun netServiceBrowser(browser: NSNetServiceBrowser, didRemoveService: NSNetService, moreComing: Boolean) {
            services.remove(didRemoveService.name)
            found.remove(didRemoveService.name)
            trySend(found.values.toList())
        }
    }

    trySend(emptyList())
    val browser = NSNetServiceBrowser()
    browser.delegate = browserEvents
    browser.searchForServicesOfType("$SERVICE_TYPE.", inDomain = "local.")
    awaitClose {
        browser.stop()
        browser.delegate = null
        services.values.forEach { it.delegate = null; it.stop() }
        // Delegates are weak references; using them here keeps both alive until the search ends.
        listOf(browserEvents, details)
    }
}.flowOn(Dispatchers.Main) // The events arrive on the main thread's run loop.

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { array ->
    if (array.isNotEmpty()) array.usePinned { memcpy(it.addressOf(0), bytes, length) }
}

/**
 * The IPv4 address in an address as iOS gives it (a `sockaddr`: length, family, port, address), or null for another
 * family (IPv6) and for addresses that only work on the local link (169.254.x.x).
 */
internal fun ipv4Address(sockaddr: ByteArray): String? {
    if (sockaddr.size < 8 || sockaddr[1].toInt() != AF_INET) return null
    val octets = (4..7).map { sockaddr[it].toInt() and 0xFF }
    if (octets[0] == 169 && octets[1] == 254) return null
    return octets.joinToString(".")
}

/** The IPv4 family in iOS's sockaddr (AF_INET). */
private const val AF_INET = 2

@OptIn(kotlinx.cinterop.BetaInteropApi::class)
private fun NSData.text(): String? = NSString.create(data = this, encoding = NSUTF8StringEncoding)?.toString()
