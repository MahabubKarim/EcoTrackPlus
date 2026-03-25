package com.mmk.googledrive.data.local

import com.mmk.googledrive.domain.model.DriveAuthTokens
import com.mmk.googledrive.domain.model.DriveUser
import platform.Foundation.NSUserDefaults

/**
 * iOS implementation of TokenStorage using NSUserDefaults.
 * 
 * Note: For production use, consider using Keychain for sensitive token storage.
 * This implementation uses NSUserDefaults for simplicity.
 * 
 * For Keychain implementation, you would use:
 * - Security framework via Kotlin/Native interop
 * - Or a KMP Keychain library like `com.liftric:kvault`
 */
class IosTokenStorage : TokenStorage {
    
    private val defaults = NSUserDefaults.standardUserDefaults
    
    private object Keys {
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
    
    override suspend fun saveTokens(tokens: DriveAuthTokens) {
        defaults.setObject(tokens.accessToken, Keys.ACCESS_TOKEN)
        tokens.refreshToken?.let { defaults.setObject(it, Keys.REFRESH_TOKEN) }
        tokens.expiresInSeconds?.let { defaults.setInteger(it, Keys.EXPIRES_IN) }
        defaults.setObject(tokens.tokenType, Keys.TOKEN_TYPE)
        defaults.setObject(tokens.scope, Keys.SCOPE)
        defaults.synchronize()
    }
    
    override suspend fun getTokens(): DriveAuthTokens? {
        val accessToken = defaults.stringForKey(Keys.ACCESS_TOKEN) ?: return null
        
        return DriveAuthTokens(
            accessToken = accessToken,
            refreshToken = defaults.stringForKey(Keys.REFRESH_TOKEN),
            expiresInSeconds = defaults.integerForKey(Keys.EXPIRES_IN).takeIf { it > 0 },
            tokenType = defaults.stringForKey(Keys.TOKEN_TYPE) ?: "Bearer",
            scope = defaults.stringForKey(Keys.SCOPE) ?: "",
        )
    }
    
    override suspend fun saveUser(user: DriveUser) {
        defaults.setObject(user.id, Keys.USER_ID)
        defaults.setObject(user.email, Keys.USER_EMAIL)
        user.displayName?.let { defaults.setObject(it, Keys.USER_NAME) }
        user.photoUrl?.let { defaults.setObject(it, Keys.USER_PHOTO) }
        defaults.synchronize()
    }
    
    override suspend fun getUser(): DriveUser? {
        val id = defaults.stringForKey(Keys.USER_ID) ?: return null
        val email = defaults.stringForKey(Keys.USER_EMAIL) ?: return null
        
        return DriveUser(
            id = id,
            email = email,
            displayName = defaults.stringForKey(Keys.USER_NAME),
            photoUrl = defaults.stringForKey(Keys.USER_PHOTO),
        )
    }
    
    override suspend fun clear() {
        defaults.removeObjectForKey(Keys.ACCESS_TOKEN)
        defaults.removeObjectForKey(Keys.REFRESH_TOKEN)
        defaults.removeObjectForKey(Keys.EXPIRES_IN)
        defaults.removeObjectForKey(Keys.TOKEN_TYPE)
        defaults.removeObjectForKey(Keys.SCOPE)
        defaults.removeObjectForKey(Keys.USER_ID)
        defaults.removeObjectForKey(Keys.USER_EMAIL)
        defaults.removeObjectForKey(Keys.USER_NAME)
        defaults.removeObjectForKey(Keys.USER_PHOTO)
        defaults.synchronize()
    }
    
    override suspend fun hasTokens(): Boolean {
        return defaults.stringForKey(Keys.ACCESS_TOKEN) != null
    }
    
    override suspend fun updateAccessToken(accessToken: String, expiresInSeconds: Long?) {
        defaults.setObject(accessToken, Keys.ACCESS_TOKEN)
        expiresInSeconds?.let { defaults.setInteger(it, Keys.EXPIRES_IN) }
        defaults.synchronize()
    }
}

/**
 * Factory function to create iOS token storage.
 */
fun createIosTokenStorage(): TokenStorage = IosTokenStorage()
