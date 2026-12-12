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
        saved[SERVER_URL]?.let { url ->
            Server(
                url,
                saved[SERVER_CA]?.decodeBase64()?.let(::CaCertificate),
                saved[SERVER_ID],
                saved[SERVER_ADDRESSES]?.lines()?.filter { it.isNotBlank() }.orEmpty(),
            )
        }
    }

    /** Saves the address together with its CA, so one is never used with the other's. */
    suspend fun setServer(server: Server) {
        store.edit { saved ->
            saved[SERVER_URL] = server.url
            if (server.ca == null) saved.remove(SERVER_CA) else saved[SERVER_CA] = server.ca.der.base64()
            if (server.installationId == null) saved.remove(SERVER_ID) else saved[SERVER_ID] = server.installationId
            if (server.addresses.isEmpty()) saved.remove(SERVER_ADDRESSES) else saved[SERVER_ADDRESSES] = server.addresses.joinToString("\n")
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

    /**
     * The rooms' keys ([Zone.key]) in the order the user arranged them, or empty for the Pi's order. Saved on this
     * phone only, so everyone can put their own room first.
     */
    val roomOrder: Flow<List<String>> = store.data.map { saved ->
        saved[ROOM_ORDER]?.split(",")?.filter { it.isNotEmpty() }.orEmpty()
    }

    suspend fun setRoomOrder(keys: List<String>) {
        store.edit { saved -> saved[ROOM_ORDER] = keys.joinToString(",") }
    }

    /** Whether a dot on Settings points out updates for the Pi. Off by default: only who installs updates needs it. */
    val updateNotices: Flow<Boolean> = store.data.map { saved -> saved[UPDATE_NOTICES] ?: false }

    suspend fun setUpdateNotices(on: Boolean) {
        store.edit { saved -> saved[UPDATE_NOTICES] = on }
    }

    /** The update ([PiVersion.key]) last seen in the settings: its dot is not shown again. */
    val seenUpdate: Flow<String?> = store.data.map { saved -> saved[SEEN_UPDATE] }

    suspend fun setSeenUpdate(key: String) {
        store.edit { saved -> saved[SEEN_UPDATE] = key }
    }

    private companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val SERVER_CA = stringPreferencesKey("server_ca")
        val SERVER_ID = stringPreferencesKey("server_installation_id")
        val SERVER_ADDRESSES = stringPreferencesKey("server_addresses")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val THEME = stringPreferencesKey("theme")
        val ROOM_ORDER = stringPreferencesKey("room_order")
        val UPDATE_NOTICES = booleanPreferencesKey("update_notices")
        val SEEN_UPDATE = stringPreferencesKey("seen_update")
    }
}

/** Call this only once per process: two stores must not use the same file. */
fun createSettings(directory: String): AppSettings =
    AppSettings(PreferenceDataStoreFactory.createWithPath { "$directory/settings.preferences_pb".toPath() })
