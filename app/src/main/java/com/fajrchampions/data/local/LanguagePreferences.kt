package com.fajrchampions.data.local

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fajrchampions.domain.model.AppLanguage
import com.fajrchampions.domain.model.AppTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "fajr_champions_prefs")

class LanguagePreferences(private val context: Context) {

    private val languageKey = stringPreferencesKey("preferred_language")
    private val themeKey = stringPreferencesKey("preferred_theme")

    // Default language is Tamil ("ta")
    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        AppLanguage.fromTag(prefs[languageKey] ?: AppLanguage.TAMIL.tag)
    }

    // Default theme is System Default ("system")
    val themeFlow: Flow<AppTheme> = context.dataStore.data.map { prefs ->
        AppTheme.fromValue(prefs[themeKey])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[languageKey] = language.tag
        }
        applyLocale(language)
    }

    suspend fun setTheme(theme: AppTheme) {
        context.dataStore.edit { prefs ->
            prefs[themeKey] = theme.storageValue
        }
    }

    fun applyLocale(language: AppLanguage) {
        val locales = LocaleListCompat.forLanguageTags(language.tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
