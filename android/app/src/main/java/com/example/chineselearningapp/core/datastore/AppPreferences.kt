package com.example.chineselearningapp.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.appPreferences by preferencesDataStore("app_preferences")

/** Non-sensitive preferences only; this is not session token storage. */
@Singleton
class AppPreferences @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val languageKey = stringPreferencesKey("interface_language")
    val interfaceLanguage = context.appPreferences.data.map { it[languageKey] ?: "vi" }

    suspend fun setInterfaceLanguage(language: String) {
        require(language in setOf("vi", "en"))
        context.appPreferences.edit { it[languageKey] = language }
    }

    private val audioVolumeKey = floatPreferencesKey("audio_volume")
    val audioVolume: Flow<Float> = context.appPreferences.data.map { it[audioVolumeKey] ?: 1.0f }

    suspend fun setAudioVolume(volume: Float) {
        context.appPreferences.edit { it[audioVolumeKey] = volume.coerceIn(0f, 1f) }
    }

    private val soundEffectsEnabledKey = booleanPreferencesKey("sound_effects_enabled")
    val soundEffectsEnabled: Flow<Boolean> = context.appPreferences.data.map { it[soundEffectsEnabledKey] ?: true }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.appPreferences.edit { it[soundEffectsEnabledKey] = enabled }
    }

    private val hapticsEnabledKey = booleanPreferencesKey("haptics_enabled")
    val hapticsEnabled: Flow<Boolean> = context.appPreferences.data.map { it[hapticsEnabledKey] ?: true }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.appPreferences.edit { it[hapticsEnabledKey] = enabled }
    }

    private val selectedMascotIdKey = stringPreferencesKey("selected_mascot_id")
    val selectedMascotId: Flow<String> = context.appPreferences.data.map { it[selectedMascotIdKey] ?: "TIGER" }

    suspend fun setSelectedMascotId(mascotId: String) {
        context.appPreferences.edit { it[selectedMascotIdKey] = mascotId }
    }

    private val pendingMascotSyncKey = booleanPreferencesKey("pending_mascot_sync")
    val pendingMascotSync: Flow<Boolean> = context.appPreferences.data.map { it[pendingMascotSyncKey] ?: false }

    suspend fun setPendingMascotSync(pending: Boolean) {
        context.appPreferences.edit { it[pendingMascotSyncKey] = pending }
    }

    private val freePracticeCountKey = stringPreferencesKey("free_practice_count")
    private val freePracticeWordFilterKey = stringPreferencesKey("free_practice_word_filter")
    private val freePracticeModeKey = stringPreferencesKey("free_practice_mode")

    val freePracticeFilter: Flow<com.example.chineselearningapp.domain.model.FreePracticeFilter> =
        context.appPreferences.data.map { prefs ->
            val count = prefs[freePracticeCountKey]
                ?.let { name -> com.example.chineselearningapp.domain.model.FreePracticeCountOption.entries.firstOrNull { it.name == name } }
                ?: com.example.chineselearningapp.domain.model.FreePracticeCountOption.TEN
            val wordFilter = prefs[freePracticeWordFilterKey]
                ?.let { name -> com.example.chineselearningapp.domain.model.FreePracticeWordFilter.entries.firstOrNull { it.name == name } }
                ?: com.example.chineselearningapp.domain.model.FreePracticeWordFilter.ALL
            val mode = prefs[freePracticeModeKey]
                ?.let { name -> com.example.chineselearningapp.domain.model.FreePracticeMode.entries.firstOrNull { it.name == name } }
                ?: com.example.chineselearningapp.domain.model.FreePracticeMode.MIXED
            com.example.chineselearningapp.domain.model.FreePracticeFilter(
                countOption = count,
                wordFilter = wordFilter,
                mode = mode
            )
        }

    suspend fun setFreePracticeFilter(filter: com.example.chineselearningapp.domain.model.FreePracticeFilter) {
        context.appPreferences.edit { prefs ->
            prefs[freePracticeCountKey] = filter.countOption.name
            prefs[freePracticeWordFilterKey] = filter.wordFilter.name
            prefs[freePracticeModeKey] = filter.mode.name
        }
    }

    /** Clear user-specific preferences (e.g., character selection) on sign out. */
    suspend fun clearUserPreferences() {
        context.appPreferences.edit { prefs ->
            prefs.remove(selectedMascotIdKey)
            prefs.remove(pendingMascotSyncKey)
        }
    }
}
