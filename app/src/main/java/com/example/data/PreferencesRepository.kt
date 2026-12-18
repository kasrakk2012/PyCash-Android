package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pycash_prefs")

data class UserPrefs(
    val language: AppLanguage = AppLanguage.FA,
    val isDarkTheme: Boolean = true,
    val displayCurrency: CurrencyCode = CurrencyCode.IRR
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CURRENCY = stringPreferencesKey("display_currency")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        UserPrefs(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            displayCurrency = CurrencyCode.fromCode(prefs[Keys.CURRENCY])
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = isDark }
    }

    suspend fun setDisplayCurrency(currency: CurrencyCode) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency.code }
    }
}
