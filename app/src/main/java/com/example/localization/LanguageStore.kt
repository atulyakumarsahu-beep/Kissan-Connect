package com.example.localization

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "freshunt_settings")

class LanguageStore(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("preferred_language")

    val languageFlow: Flow<AppLanguage> = context.dataStore.data
        .map { prefs -> AppLanguage.fromCode(prefs[keyLanguage]) }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }
}
