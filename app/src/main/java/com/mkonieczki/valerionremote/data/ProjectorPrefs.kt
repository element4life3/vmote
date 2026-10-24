package com.mkonieczki.valerionremote.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.projectorDataStore by preferencesDataStore(name = "projector_prefs")
private val PROJECTOR_IP_KEY = stringPreferencesKey("projector_ip")
private val PROJECTOR_MAC_KEY = stringPreferencesKey("projector_mac")
private val PROJECTOR_SECURITY_CODE_KEY = stringPreferencesKey("projector_security_code")
private val PROJECTOR_MODEL_KEY = stringPreferencesKey("projector_model")
private val PROJECTOR_FIRMWARE_KEY = stringPreferencesKey("projector_firmware")
private val PICTURE_GAME_SIGHTINGS_KEY = stringPreferencesKey("picture_game_sightings")
private val MAC_PROMPT_SHOWN_KEY = booleanPreferencesKey("mac_prompt_shown")
private val APP_THEME_KEY = stringPreferencesKey("app_theme")
private val VOLUME_PRESETS_ENABLED_KEY = booleanPreferencesKey("volume_presets_enabled")
private val VOLUME_PRESET_LEVELS_KEY = stringPreferencesKey("volume_preset_levels")
private val SCENES_ENABLED_KEY = booleanPreferencesKey("scenes_enabled")
private val SCENES_KEY = stringPreferencesKey("scenes")
private val PICTURE_LISTS_KEY = stringPreferencesKey("picture_lists")
private val VOLUME_KEYS_IN_BACKGROUND_KEY = booleanPreferencesKey("volume_keys_in_background")
private val WHATS_NEW_SEEN_KEY = longPreferencesKey("whats_new_seen")

class ProjectorPrefs(private val context: Context) {
    val savedIpAddress: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_IP_KEY] }

    suspend fun saveIpAddress(ip: String) {
        context.projectorDataStore.edit { it[PROJECTOR_IP_KEY] = ip }
    }

    suspend fun clearIpAddress() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_IP_KEY) }
    }

    // For Wake-on-LAN (see WakeOnLan). Stored normalized; entered by the user because the app
    // can't discover it.
    val savedMacAddress: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_MAC_KEY] }

    suspend fun saveMacAddress(mac: String) {
        context.projectorDataStore.edit { it[PROJECTOR_MAC_KEY] = mac }
    }

    suspend fun clearMacAddress() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_MAC_KEY) }
    }

    // The AWOL Link security code (SecurityCode.kt). Kept across disconnects like the MAC; a
    // projector without a code greets "PJLINK 0" and never asks for it.
    val savedSecurityCode: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_SECURITY_CODE_KEY] }

    suspend fun saveSecurityCode(code: String) {
        context.projectorDataStore.edit { it[PROJECTOR_SECURITY_CODE_KEY] = code }
    }

    suspend fun clearSecurityCode() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_SECURITY_CODE_KEY) }
    }

    // The projector's model (%1INF2), so the Remote tab can show it before the projector answers.
    val savedProjectorModel: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_MODEL_KEY] }

    suspend fun saveProjectorModel(model: String) {
        context.projectorDataStore.edit { it[PROJECTOR_MODEL_KEY] = model }
    }

    suspend fun clearProjectorModel() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_MODEL_KEY) }
    }

    // The last firmware reading (%2SVER), so About can show it while the projector is in standby.
    // It belongs to the projector the model does, and is cleared along with it.
    val savedProjectorFirmware: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_FIRMWARE_KEY] }

    suspend fun saveProjectorFirmware(firmware: String) {
        context.projectorDataStore.edit { it[PROJECTOR_FIRMWARE_KEY] = firmware }
    }

    suspend fun clearProjectorFirmware() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_FIRMWARE_KEY) }
    }

    // Per picture format, whether its %3PICL list on HDMI had a game mode (see PictureModeList.kt).
    val savedGameSightings: Flow<String?> = context.projectorDataStore.data.map { it[PICTURE_GAME_SIGHTINGS_KEY] }

    suspend fun saveGameSightings(encoded: String) {
        context.projectorDataStore.edit { it[PICTURE_GAME_SIGHTINGS_KEY] = encoded }
    }

    suspend fun clearGameSightings() {
        context.projectorDataStore.edit { it.remove(PICTURE_GAME_SIGHTINGS_KEY) }
    }

    // Whether the one-time "Turn it on from VMote" MAC prompt has been shown.
    val macPromptShown: Flow<Boolean> = context.projectorDataStore.data.map { it[MAC_PROMPT_SHOWN_KEY] ?: false }

    suspend fun setMacPromptShown() {
        context.projectorDataStore.edit { it[MAC_PROMPT_SHOWN_KEY] = true }
    }

    // The color theme's AppTheme name (see AppTheme.fromStored for unknown values).
    val savedThemeName: Flow<String?> = context.projectorDataStore.data.map { it[APP_THEME_KEY] }

    suspend fun saveThemeName(name: String) {
        context.projectorDataStore.edit { it[APP_THEME_KEY] = name }
    }

    // Volume presets (app-wide, not per projector): off by default; levels as "5,10,15" (see decodePresets).
    val savedVolumePresetsEnabled: Flow<Boolean> =
        context.projectorDataStore.data.map { it[VOLUME_PRESETS_ENABLED_KEY] ?: false }

    suspend fun saveVolumePresetsEnabled(enabled: Boolean) {
        context.projectorDataStore.edit { it[VOLUME_PRESETS_ENABLED_KEY] = enabled }
    }

    val savedVolumePresetLevels: Flow<String?> = context.projectorDataStore.data.map { it[VOLUME_PRESET_LEVELS_KEY] }

    suspend fun saveVolumePresetLevels(text: String) {
        context.projectorDataStore.edit { it[VOLUME_PRESET_LEVELS_KEY] = text }
    }

    // Scenes (app-wide, kept when the projector changes): on by default (user 2026-10-13), so
    // updaters see the card too; turning it off is remembered. See Scenes.kt for the text.
    val savedScenesEnabled: Flow<Boolean> = context.projectorDataStore.data.map { it[SCENES_ENABLED_KEY] ?: true }

    suspend fun saveScenesEnabled(enabled: Boolean) {
        context.projectorDataStore.edit { it[SCENES_ENABLED_KEY] = enabled }
    }

    // Phone volume buttons → Also in the background (VolumeKeysService): off unless switched on.
    val savedVolumeKeysInBackground: Flow<Boolean> =
        context.projectorDataStore.data.map { it[VOLUME_KEYS_IN_BACKGROUND_KEY] ?: false }

    suspend fun saveVolumeKeysInBackground(enabled: Boolean) {
        context.projectorDataStore.edit { it[VOLUME_KEYS_IN_BACKGROUND_KEY] = enabled }
    }

    // The app version the What's new sheet was last closed on (see WhatsNew.kt); null if never.
    val savedWhatsNewSeen: Flow<Long?> = context.projectorDataStore.data.map { it[WHATS_NEW_SEEN_KEY] }

    suspend fun saveWhatsNewSeen(versionCode: Long) {
        context.projectorDataStore.edit { it[WHATS_NEW_SEEN_KEY] = versionCode }
    }

    val savedScenes: Flow<String?> = context.projectorDataStore.data.map { it[SCENES_KEY] }

    suspend fun saveScenes(text: String) {
        context.projectorDataStore.edit { it[SCENES_KEY] = text }
    }

    // Each format's %3PICL names, per projector (see LearnedPictureLists.kt); cleared with the model.
    val savedPictureLists: Flow<String?> = context.projectorDataStore.data.map { it[PICTURE_LISTS_KEY] }

    suspend fun savePictureLists(text: String) {
        context.projectorDataStore.edit { it[PICTURE_LISTS_KEY] = text }
    }

    suspend fun clearPictureLists() {
        context.projectorDataStore.edit { it.remove(PICTURE_LISTS_KEY) }
    }
}
