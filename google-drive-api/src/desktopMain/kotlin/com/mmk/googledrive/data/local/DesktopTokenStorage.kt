package com.mmk.googledrive.data.local

import com.mmk.googledrive.domain.model.DriveAuthTokens
import com.mmk.googledrive.domain.model.DriveUser
import java.util.prefs.Preferences

/**
 * Desktop implementation of TokenStorage using Java Preferences API.
 * 
 * Preferences are stored in:
 * - Windows: Registry under HKEY_CURRENT_USER\Software\JavaSoft\Prefs
 * - macOS: ~/Library/Preferences/com.apple.java.util.prefs.plist
 * - Linux: ~/.java/.userPrefs/
 * 
 * Note: For more secure storage, consider using a library like 
 * java-keyring or platform-specific credential managers.
 */
class DesktopTokenStorage : TokenStorage {
    
    private val prefs: Preferences = Preferences.userRoot().node("googledrive")
    
    private object Keys {
        const val ACCESS_TOKEN = "access_token"
        const val REFRESH_TOKEN = "refresh_token"
        const val EXPIRES_IN = "expires_in"
        const val TOKEN_TYPE = "token_type"
        const val SCOPE = "scope"
        const val USER_ID = "user_id"
        const val USER_EMAIL = "user_email"
        const val USER_NAME = "user_name"
        const val USER_PHOTO = "user_photo"
    }
    
    override suspend fun saveTokens(tokens: DriveAuthTokens) {
        prefs.put(Keys.ACCESS_TOKEN, tokens.accessToken)
        tokens.refreshToken?.let { prefs.put(Keys.REFRESH_TOKEN, it) }
            ?: prefs.remove(Keys.REFRESH_TOKEN)
        tokens.expiresInSeconds?.let { prefs.putLong(Keys.EXPIRES_IN, it) }
            ?: prefs.remove(Keys.EXPIRES_IN)
        prefs.put(Keys.TOKEN_TYPE, tokens.tokenType)
        prefs.put(Keys.SCOPE, tokens.scope)
        prefs.flush()
    }
    
    override suspend fun getTokens(): DriveAuthTokens? {
        val accessToken = prefs.get(Keys.ACCESS_TOKEN, null) ?: return null
        
        return DriveAuthTokens(
            accessToken = accessToken,
            refreshToken = prefs.get(Keys.REFRESH_TOKEN, null),
            expiresInSeconds = prefs.getLong(Keys.EXPIRES_IN, -1).takeIf { it > 0 },
            tokenType = prefs.get(Keys.TOKEN_TYPE, "Bearer"),
            scope = prefs.get(Keys.SCOPE, ""),
        )
    }
    
    override suspend fun saveUser(user: DriveUser) {
        prefs.put(Keys.USER_ID, user.id)
        prefs.put(Keys.USER_EMAIL, user.email)
        user.displayName?.let { prefs.put(Keys.USER_NAME, it) }
            ?: prefs.remove(Keys.USER_NAME)
        user.photoUrl?.let { prefs.put(Keys.USER_PHOTO, it) }
            ?: prefs.remove(Keys.USER_PHOTO)
        prefs.flush()
    }
    
    override suspend fun getUser(): DriveUser? {
        val id = prefs.get(Keys.USER_ID, null) ?: return null
        val email = prefs.get(Keys.USER_EMAIL, null) ?: return null
        
        return DriveUser(
            id = id,
            email = email,
            displayName = prefs.get(Keys.USER_NAME, null),
            photoUrl = prefs.get(Keys.USER_PHOTO, null),
        )
    }
    
    override suspend fun clear() {
        prefs.remove(Keys.ACCESS_TOKEN)
        prefs.remove(Keys.REFRESH_TOKEN)
        prefs.remove(Keys.EXPIRES_IN)
        prefs.remove(Keys.TOKEN_TYPE)
        prefs.remove(Keys.SCOPE)
        prefs.remove(Keys.USER_ID)
        prefs.remove(Keys.USER_EMAIL)
        prefs.remove(Keys.USER_NAME)
        prefs.remove(Keys.USER_PHOTO)
        prefs.flush()
    }
    
    override suspend fun hasTokens(): Boolean {
        return prefs.get(Keys.ACCESS_TOKEN, null) != null
    }
    
    override suspend fun updateAccessToken(accessToken: String, expiresInSeconds: Long?) {
        prefs.put(Keys.ACCESS_TOKEN, accessToken)
        expiresInSeconds?.let { prefs.putLong(Keys.EXPIRES_IN, it) }
        prefs.flush()
    }
}

/**
 * Factory function to create Desktop token storage.
 */
fun createDesktopTokenStorage(): TokenStorage = DesktopTokenStorage()
