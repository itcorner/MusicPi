package com.example.musicpi

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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

    /** Whether the app asks for the phone's unlock. Saved on this phone only, so every phone has its own switch. */
    val appLock: Flow<Boolean> = store.data.map { saved -> saved[APP_LOCK] ?: false }

    suspend fun setAppLock(on: Boolean) {
        store.edit { saved -> saved[APP_LOCK] = on }
    }

    /** Light, dark, or as the phone is set. Saved on this phone only. */
    val theme: Flow<ThemeChoice> = store.data.map { saved ->
        // An unknown value (for example from a newer version of the app) counts as "as the phone is set".
        ThemeChoice.entries.find { it.name == saved[THEME] } ?: ThemeChoice.System
    }

    suspend fun setTheme(theme: ThemeChoice) {
        store.edit { saved -> saved[THEME] = theme.name }
    }

    private companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val SERVER_CA = stringPreferencesKey("server_ca")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val THEME = stringPreferencesKey("theme")
    }
}

/** Call this only once per process: two stores must not use the same file. */
fun createSettings(directory: String): AppSettings =
    AppSettings(PreferenceDataStoreFactory.createWithPath { "$directory/settings.preferences_pb".toPath() })
