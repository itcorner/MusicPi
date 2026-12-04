package com.example.musicpi

import android.app.Application

/** Lives as long as the app's process, so the settings file is opened only once. */
class MusicPiApplication : Application() {
    val settings: AppSettings by lazy { createSettings(filesDir.path) }
}
