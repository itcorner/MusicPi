package com.example.musicpi

import kotlinx.cinterop.ObjCSignatureOverride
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

/** The Pis on the network. Searches as long as the flow is collected. */
fun discoverServers(): Flow<List<FoundServer>> = callbackFlow {
    val found = LinkedHashMap<String, FoundServer>()
    // iOS does not keep these alive while it looks up their details, so the app has to.
    val services = mutableMapOf<String, NSNetService>()

    val details = object : NSObject(), NSNetServiceDelegateProtocol {
        override fun netServiceDidResolveAddress(sender: NSNetService) {
            val records = sender.TXTRecordData()?.let { NSNetService.dictionaryFromTXTRecordData(it) }
            // iOS always looks up .local names, so the IP address is not needed.
            val server = foundServer(sender.name, (records?.get("url") as? NSData)?.text(), ipAddress = null, port = 0,
                announcedId = (records?.get("id") as? NSData)?.text())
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

@OptIn(kotlinx.cinterop.BetaInteropApi::class)
private fun NSData.text(): String? = NSString.create(data = this, encoding = NSUTF8StringEncoding)?.toString()
