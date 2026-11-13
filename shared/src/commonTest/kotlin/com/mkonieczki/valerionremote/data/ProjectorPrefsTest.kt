package com.mkonieczki.valerionremote.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Settings kept in memory, standing in for the DataStore file.
private class MemoryStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(state.value).also { state.value = it }
}

class ProjectorPrefsTest {
    @Test
    fun `removing the MAC lets the after-connect prompt ask for it again`() = runTest {
        val prefs = ProjectorPrefs(MemoryStore())
        prefs.setMacPromptShown()
        prefs.saveMacAddress("00:1a:2b:3c:4d:5e")

        prefs.clearMacAddress()

        assertEquals(null, prefs.savedMacAddress.first())
        assertFalse(prefs.macPromptShown.first())
    }

    @Test
    fun `saying Not now stays final while no MAC was ever saved`() = runTest {
        val prefs = ProjectorPrefs(MemoryStore())
        prefs.setMacPromptShown()

        // What Disconnect does: forgets the address, nothing else.
        prefs.saveIpAddress("192.168.1.20")
        prefs.clearIpAddress()

        assertTrue(prefs.macPromptShown.first())
    }
}
