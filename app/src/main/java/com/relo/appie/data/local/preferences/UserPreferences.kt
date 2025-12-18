package com.relo.appie.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.relo.appie.domain.model.UserProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferences @Inject constructor(
    private val context: Context
) {
    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_AVATAR = stringPreferencesKey("user_avatar")
        val CREATED_AT = longPreferencesKey("created_at")
    }

    suspend fun getUserProfile(): UserProfile {
        val preferences = context.dataStore.data.first()
        return UserProfile(
            id = preferences[Keys.USER_ID] ?: "default_user",
            name = preferences[Keys.USER_NAME] ?: "Guest User",
            email = preferences[Keys.USER_EMAIL] ?: "guest@example.com",
            avatarUrl = preferences[Keys.USER_AVATAR],
            createdAt = preferences[Keys.CREATED_AT] ?: System.currentTimeMillis()
        )
    }

    suspend fun updateUserProfile(name: String, email: String) {
        context.dataStore.edit { preferences ->
            preferences[Keys.USER_NAME] = name
            preferences[Keys.USER_EMAIL] = email
        }
    }

    suspend fun clearUserData() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
