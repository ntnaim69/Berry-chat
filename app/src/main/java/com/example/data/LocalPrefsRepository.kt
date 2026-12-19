package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LocalPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.UUID

private val Context.berryPrefsDataStore by preferencesDataStore(name = "berry_chat_prefs")

class LocalPrefsRepository(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keyRememberSession = booleanPreferencesKey("remember_session")
    private val keyNotifPrompted = booleanPreferencesKey("notif_prompted")
    private val keySessionId = stringPreferencesKey("device_session_id")

    val prefs: Flow<LocalPrefs> = context.berryPrefsDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { data ->
            LocalPrefs(
                darkMode = data[keyDarkMode] ?: false,
                rememberSession = data[keyRememberSession] ?: true,
                notifPrompted = data[keyNotifPrompted] ?: false,
                sessionId = data[keySessionId].orEmpty(),
            )
        }

    suspend fun setDarkMode(enabled: Boolean) {
        context.berryPrefsDataStore.edit { it[keyDarkMode] = enabled }
    }

    suspend fun setRememberSession(enabled: Boolean) {
        context.berryPrefsDataStore.edit { it[keyRememberSession] = enabled }
    }

    suspend fun setNotifPrompted(prompted: Boolean) {
        context.berryPrefsDataStore.edit { it[keyNotifPrompted] = prompted }
    }

    suspend fun getOrCreateSessionId(): String {
        val existing = prefs.first().sessionId
        if (existing.isNotBlank()) return existing
        val created = "sess_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        context.berryPrefsDataStore.edit { it[keySessionId] = created }
        return created
    }
}
