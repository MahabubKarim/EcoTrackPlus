package com.mmk.googledrive.data.local

import com.mmk.googledrive.domain.model.DriveAuthTokens
import com.mmk.googledrive.domain.model.DriveUser
import kotlinx.browser.localStorage
import org.w3c.dom.get
import org.w3c.dom.set

/**
 * WasmJS implementation of TokenStorage using browser localStorage.
 * 
 * Note: localStorage is not secure for storing sensitive tokens.
 * For production, consider:
 * - Using HttpOnly cookies with a backend
 * - Using sessionStorage for shorter-lived sessions
 * - Implementing secure token storage via a service worker
 */
class WasmJsTokenStorage : TokenStorage {
    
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
        localStorage[Keys.ACCESS_TOKEN] = tokens.accessToken
        tokens.refreshToken?.let { localStorage[Keys.REFRESH_TOKEN] = it }
            ?: localStorage.removeItem(Keys.REFRESH_TOKEN)
        tokens.expiresInSeconds?.let { localStorage[Keys.EXPIRES_IN] = it.toString() }
            ?: localStorage.removeItem(Keys.EXPIRES_IN)
        localStorage[Keys.TOKEN_TYPE] = tokens.tokenType
        localStorage[Keys.SCOPE] = tokens.scope
    }
    
    override suspend fun getTokens(): DriveAuthTokens? {
        val accessToken = localStorage[Keys.ACCESS_TOKEN] ?: return null
        
        return DriveAuthTokens(
            accessToken = accessToken,
            refreshToken = localStorage[Keys.REFRESH_TOKEN],
            expiresInSeconds = localStorage[Keys.EXPIRES_IN]?.toLongOrNull(),
            tokenType = localStorage[Keys.TOKEN_TYPE] ?: "Bearer",
            scope = localStorage[Keys.SCOPE] ?: "",
        )
    }
    
    override suspend fun saveUser(user: DriveUser) {
        localStorage[Keys.USER_ID] = user.id
        localStorage[Keys.USER_EMAIL] = user.email
        user.displayName?.let { localStorage[Keys.USER_NAME] = it }
            ?: localStorage.removeItem(Keys.USER_NAME)
        user.photoUrl?.let { localStorage[Keys.USER_PHOTO] = it }
            ?: localStorage.removeItem(Keys.USER_PHOTO)
    }
    
    override suspend fun getUser(): DriveUser? {
        val id = localStorage[Keys.USER_ID] ?: return null
        val email = localStorage[Keys.USER_EMAIL] ?: return null
        
        return DriveUser(
            id = id,
            email = email,
            displayName = localStorage[Keys.USER_NAME],
            photoUrl = localStorage[Keys.USER_PHOTO],
        )
    }
    
    override suspend fun clear() {
        localStorage.removeItem(Keys.ACCESS_TOKEN)
        localStorage.removeItem(Keys.REFRESH_TOKEN)
        localStorage.removeItem(Keys.EXPIRES_IN)
        localStorage.removeItem(Keys.TOKEN_TYPE)
        localStorage.removeItem(Keys.SCOPE)
        localStorage.removeItem(Keys.USER_ID)
        localStorage.removeItem(Keys.USER_EMAIL)
        localStorage.removeItem(Keys.USER_NAME)
        localStorage.removeItem(Keys.USER_PHOTO)
    }
    
    override suspend fun hasTokens(): Boolean {
        return localStorage[Keys.ACCESS_TOKEN] != null
    }
    
    override suspend fun updateAccessToken(accessToken: String, expiresInSeconds: Long?) {
        localStorage[Keys.ACCESS_TOKEN] = accessToken
        expiresInSeconds?.let { localStorage[Keys.EXPIRES_IN] = it.toString() }
    }
}

/**
 * Factory function to create WasmJS token storage.
 */
fun createWasmJsTokenStorage(): TokenStorage = WasmJsTokenStorage()
