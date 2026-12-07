package com.example.musicpi

import android.Manifest
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

/** Announces a Pi from the device itself and finds it again. Run with `./gradlew :shared:connectedAndroidDeviceTest`. */
class DiscoveryTest {
    @Test
    fun findsAnAnnouncedPi() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
        val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val announcement = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(service: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(service: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(service: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(service: NsdServiceInfo, errorCode: Int) = Unit
        }
        val service = NsdServiceInfo().apply {
            serviceName = "device-test"
            serviceType = SERVICE_TYPE
            port = 8443
            setAttribute("url", "https://10.0.2.2:8443")
        }
        nsd.registerService(service, NsdManager.PROTOCOL_DNS_SD, announcement)
        try {
            runBlocking {
                withTimeout(20_000) {
                    val found = discoverServers(context).first { servers -> servers.any { it.name == "device-test" } }
                    assertEquals("https://10.0.2.2:8443", found.first { it.name == "device-test" }.urls.first())
                }
            }
        } finally {
            nsd.unregisterService(announcement)
        }
    }
}
