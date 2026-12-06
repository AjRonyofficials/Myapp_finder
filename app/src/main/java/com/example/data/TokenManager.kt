package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "repo_finder_prefs")

class TokenManager(private val context: Context) {

    companion object {
        private val GITHUB_TOKEN_KEY = stringPreferencesKey("github_token")
        
        // Default token is empty to comply with GitHub secret scanning security rules
        const val DEFAULT_TOKEN = ""
    }

    val tokenFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[GITHUB_TOKEN_KEY] ?: DEFAULT_TOKEN
    }

    suspend fun saveToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[GITHUB_TOKEN_KEY] = token.trim()
        }
    }
}
