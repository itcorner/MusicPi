package com.example.musicpi

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.ByteString.Companion.decodeBase64
import okio.Path.Companion.toPath

/** What the app remembers between starts. */
class AppSettings internal constructor(private val store: DataStore<Preferences>) {
    /** The Pi to connect to, or null before the first setup. */
    val server: Flow<Server?> = store.data.map { saved ->
        saved[SERVER_URL]?.let { url -> Server(url, saved[SERVER_CA]?.decodeBase64()?.let(::CaCertificate)) }
    }

    /** Saves the address together with its CA, so one is never used with the other's. */
    suspend fun setServer(server: Server) {
        store.edit { saved ->
            saved[SERVER_URL] = server.url
            if (server.ca == null) saved.remove(SERVER_CA) else saved[SERVER_CA] = server.ca.der.base64()
        }
    }

    private companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val SERVER_CA = stringPreferencesKey("server_ca")
    }
}

/** Call this only once per process: two stores must not use the same file. */
fun createSettings(directory: String): AppSettings =
    AppSettings(PreferenceDataStoreFactory.createWithPath { "$directory/settings.preferences_pb".toPath() })
