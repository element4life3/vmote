package com.mkonieczki.valerionremote.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

private val Context.projectorDataStore by preferencesDataStore(name = "projector_prefs")

/** The saved settings (shared/.../ProjectorPrefs.kt) in Android's "projector_prefs" DataStore. */
fun ProjectorPrefs(context: Context): ProjectorPrefs = ProjectorPrefs(context.projectorDataStore)
