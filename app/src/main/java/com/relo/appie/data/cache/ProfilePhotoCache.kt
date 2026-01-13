package com.relo.appie.data.cache

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.profilePhotoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "profile_photo_cache"
)

/**
 * ProfilePhotoCache - Persists profile photo URL for instant loading on app start.
 * 
 * This ensures the profile picture is visible immediately (< 100ms) without
 * waiting for network/Firebase, implementing a true "local-first" approach.
 */
@Singleton
class ProfilePhotoCache @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val PHOTO_URL = stringPreferencesKey("cached_profile_photo_url")
        val USER_ID = stringPreferencesKey("cached_user_id")
    }

    /**
     * Get cached photo URL synchronously (for immediate UI display)
     */
    suspend fun getCachedPhotoUrl(): String? {
        return try {
            val preferences = context.profilePhotoDataStore.data.first()
            preferences[Keys.PHOTO_URL]
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Get cached photo URL as Flow (for reactive updates)
     */
    fun getCachedPhotoUrlFlow(): Flow<String?> {
        return context.profilePhotoDataStore.data.map { preferences ->
            preferences[Keys.PHOTO_URL]
        }
    }

    /**
     * Cache profile photo URL (call after successful profile load)
     */
    suspend fun cachePhotoUrl(userId: String, photoUrl: String) {
        context.profilePhotoDataStore.edit { preferences ->
            preferences[Keys.USER_ID] = userId
            preferences[Keys.PHOTO_URL] = photoUrl
        }
    }

    /**
     * Clear cached photo (call on logout)
     */
    suspend fun clearCache() {
        context.profilePhotoDataStore.edit { preferences ->
            preferences.clear()
        }
    }

    /**
     * Check if cache belongs to current user
     */
    suspend fun isValidForUser(userId: String): Boolean {
        return try {
            val preferences = context.profilePhotoDataStore.data.first()
            preferences[Keys.USER_ID] == userId
        } catch (e: Exception) {
            false
        }
    }
}
