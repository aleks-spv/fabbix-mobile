package com.fabbixmb.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_prefs")

@Singleton
class AppPreferences @Inject constructor(@ApplicationContext context: Context) {

    private val store = context.dataStore

    val activeServerId: Flow<Int?> = store.data.map { it[KEY_ACTIVE_SERVER] }.distinctUntilChanged()
    val refreshIntervalMs: Flow<Long> =
        store.data.map { it[KEY_REFRESH_INTERVAL] ?: DEFAULT_REFRESH_MS }.distinctUntilChanged()
    val dynamicColor: Flow<Boolean> = store.data.map { it[KEY_DYNAMIC_COLOR] ?: false }.distinctUntilChanged()

    /** Disaster event ids the user was already notified about, as "serverId:eventId". */
    val notifiedEvents: Flow<Set<String>> = store.data.map { it[KEY_NOTIFIED_EVENTS].orEmpty() }

    /** The app version the user was already told about. */
    val notifiedVersion: Flow<String?> = store.data.map { it[KEY_NOTIFIED_VERSION] }

    suspend fun setActiveServer(serverId: Int) {
        store.edit { it[KEY_ACTIVE_SERVER] = serverId }
    }

    suspend fun clearActiveServer(serverId: Int) {
        store.edit { if (it[KEY_ACTIVE_SERVER] == serverId) it.remove(KEY_ACTIVE_SERVER) }
    }

    suspend fun setRefreshInterval(ms: Long) {
        store.edit { it[KEY_REFRESH_INTERVAL] = ms }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        store.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setNotifiedEvents(serverId: Int, eventIds: List<String>) {
        store.edit { prefs ->
            val others = prefs[KEY_NOTIFIED_EVENTS].orEmpty().filterNot { it.startsWith("$serverId:") }
            prefs[KEY_NOTIFIED_EVENTS] = (others + eventIds.map { "$serverId:$it" }).toSet()
        }
    }

    suspend fun setNotifiedVersion(version: String) {
        store.edit { it[KEY_NOTIFIED_VERSION] = version }
    }

    companion object {
        const val DEFAULT_REFRESH_MS = 60_000L
        private val KEY_ACTIVE_SERVER = intPreferencesKey("active_server_id")
        private val KEY_REFRESH_INTERVAL = longPreferencesKey("refresh_interval_ms")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val KEY_NOTIFIED_EVENTS = stringSetPreferencesKey("notified_events")
        private val KEY_NOTIFIED_VERSION = stringPreferencesKey("notified_version")
    }
}
