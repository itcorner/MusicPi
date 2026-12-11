package com.example.musicpi

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember

class MainActivity : ComponentActivity() {
    // Nothing to do with the answer: the app keeps trying to connect and succeeds once it is allowed to.
    private val requestLocalNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Registered while the activity is created, as Android requires.
    private val deviceLock = ActivityDeviceLock(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val isDebugBuild = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        setContent {
            App(
                settings = (application as MusicPiApplication).settings,
                discovery = remember { discoverServers(applicationContext) },
                networkChanges = remember { networkChanges(applicationContext) },
                deviceLock = deviceLock,
                offerTestServer = isDebugBuild,
                askLocalNetwork = ::askLocalNetwork,
            )
        }
    }

    /**
     * From Android 17 on, apps may only reach devices on the local network with the user's permission. Asked when
     * the app needs it: at the first start when the user goes to find the Pi, later when a saved Pi is to be reached.
     */
    private fun askLocalNetwork() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
            checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        ) {
            requestLocalNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }
}
