package com.mkonieczki.valerionremote.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.projectorDataStore by preferencesDataStore(name = "projector_prefs")
private val PROJECTOR_IP_KEY = stringPreferencesKey("projector_ip")

class ProjectorPrefs(private val context: Context) {
    val savedIpAddress: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_IP_KEY] }

    suspend fun saveIpAddress(ip: String) {
        context.projectorDataStore.edit { it[PROJECTOR_IP_KEY] = ip }
    }

    suspend fun clearIpAddress() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_IP_KEY) }
    }
}
