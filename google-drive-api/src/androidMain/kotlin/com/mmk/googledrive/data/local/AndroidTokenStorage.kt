package com.mmk.googledrive.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mmk.googledrive.domain.model.DriveAuthTokens
import com.mmk.googledrive.domain.model.DriveUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * DataStore instance for Google Drive tokens.
 */
private val Context.driveTokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "google_drive_tokens"
)

/**
 * Android implementation of TokenStorage using DataStore.
 * Provides secure storage for OAuth tokens.
 */
class AndroidTokenStorage(
    private val context: Context,
) : TokenStorage {
    
    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey(TokenStorageKeys.ACCESS_TOKEN)
        val REFRESH_TOKEN = stringPreferencesKey(TokenStorageKeys.REFRESH_TOKEN)
        val EXPIRES_IN = longPreferencesKey(TokenStorageKeys.EXPIRES_IN)
        val TOKEN_TYPE = stringPreferencesKey(TokenStorageKeys.TOKEN_TYPE)
        val SCOPE = stringPreferencesKey(TokenStorageKeys.SCOPE)
        val USER_ID = stringPreferencesKey(TokenStorageKeys.USER_ID)
        val USER_EMAIL = stringPreferencesKey(TokenStorageKeys.USER_EMAIL)
        val USER_NAME = stringPreferencesKey(TokenStorageKeys.USER_NAME)
        val USER_PHOTO = stringPreferencesKey(TokenStorageKeys.USER_PHOTO)
    }
    
    override suspend fun saveTokens(tokens: DriveAuthTokens) {
        context.driveTokenDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = tokens.accessToken
            tokens.refreshToken?.let { prefs[Keys.REFRESH_TOKEN] = it }
            tokens.expiresInSeconds?.let { prefs[Keys.EXPIRES_IN] = it }
            prefs[Keys.TOKEN_TYPE] = tokens.tokenType
            prefs[Keys.SCOPE] = tokens.scope
        }
    }
    
    override suspend fun getTokens(): DriveAuthTokens? {
        return context.driveTokenDataStore.data.map { prefs ->
            val accessToken = prefs[Keys.ACCESS_TOKEN] ?: return@map null
            
            DriveAuthTokens(
                accessToken = accessToken,
                refreshToken = prefs[Keys.REFRESH_TOKEN],
                expiresInSeconds = prefs[Keys.EXPIRES_IN],
                tokenType = prefs[Keys.TOKEN_TYPE] ?: "Bearer",
                scope = prefs[Keys.SCOPE] ?: "",
            )
        }.first()
    }
    
    override suspend fun saveUser(user: DriveUser) {
        context.driveTokenDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = user.id
            prefs[Keys.USER_EMAIL] = user.email
            user.displayName?.let { prefs[Keys.USER_NAME] = it }
            user.photoUrl?.let { prefs[Keys.USER_PHOTO] = it }
        }
    }
    
    override suspend fun getUser(): DriveUser? {
        return context.driveTokenDataStore.data.map { prefs ->
            val id = prefs[Keys.USER_ID] ?: return@map null
            val email = prefs[Keys.USER_EMAIL] ?: return@map null
            
            DriveUser(
                id = id,
                email = email,
                displayName = prefs[Keys.USER_NAME],
                photoUrl = prefs[Keys.USER_PHOTO],
            )
        }.first()
    }
    
    override suspend fun clear() {
        context.driveTokenDataStore.edit { prefs ->
            prefs.clear()
        }
    }
    
    override suspend fun hasTokens(): Boolean {
        return context.driveTokenDataStore.data.map { prefs ->
            prefs[Keys.ACCESS_TOKEN] != null
        }.first()
    }
    
    override suspend fun updateAccessToken(accessToken: String, expiresInSeconds: Long?) {
        context.driveTokenDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            expiresInSeconds?.let { prefs[Keys.EXPIRES_IN] = it }
        }
    }
}

/**
 * Factory function to create Android token storage.
 */
fun createAndroidTokenStorage(context: Context): TokenStorage = AndroidTokenStorage(context)
