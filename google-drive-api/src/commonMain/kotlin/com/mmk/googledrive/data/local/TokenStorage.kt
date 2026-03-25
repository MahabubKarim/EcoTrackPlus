package com.mmk.googledrive.data.local

import com.mmk.googledrive.domain.model.DriveAuthTokens
import com.mmk.googledrive.domain.model.DriveUser

/**
 * Interface for persisting authentication tokens.
 * Platform implementations provide secure storage.
 */
interface TokenStorage {
    /**
     * Save auth tokens securely.
     */
    suspend fun saveTokens(tokens: DriveAuthTokens)
    
    /**
     * Retrieve stored tokens.
     */
    suspend fun getTokens(): DriveAuthTokens?
    
    /**
     * Save authenticated user info.
     */
    suspend fun saveUser(user: DriveUser)
    
    /**
     * Retrieve stored user info.
     */
    suspend fun getUser(): DriveUser?
    
    /**
     * Clear all stored auth data.
     */
    suspend fun clear()
    
    /**
     * Check if tokens are stored.
     */
    suspend fun hasTokens(): Boolean
    
    /**
     * Update access token (after refresh).
     */
    suspend fun updateAccessToken(accessToken: String, expiresInSeconds: Long?)
}

/**
 * Keys used for token storage.
 */
object TokenStorageKeys {
    const val ACCESS_TOKEN = "drive_access_token"
    const val REFRESH_TOKEN = "drive_refresh_token"
    const val EXPIRES_IN = "drive_expires_in"
    const val TOKEN_TYPE = "drive_token_type"
    const val SCOPE = "drive_scope"
    const val USER_ID = "drive_user_id"
    const val USER_EMAIL = "drive_user_email"
    const val USER_NAME = "drive_user_name"
    const val USER_PHOTO = "drive_user_photo"
}
