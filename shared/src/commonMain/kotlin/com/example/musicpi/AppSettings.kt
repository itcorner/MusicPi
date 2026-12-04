package com.example.musicpi

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

/** What the app remembers between starts. */
class AppSettings internal constructor(private val store: DataStore<Preferences>) {
    /** Where the Pi is, such as `https://musicpi.local`, or null before the first setup. */
    val serverUrl: Flow<String?> = store.data.map { it[SERVER_URL] }

    suspend fun setServerUrl(url: String) {
        store.edit { it[SERVER_URL] = url }
    }

    private companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
    }
}

/** Call this only once per process: two stores must not use the same file. */
fun createSettings(directory: String): AppSettings =
    AppSettings(PreferenceDataStoreFactory.createWithPath { "$directory/settings.preferences_pb".toPath() })
