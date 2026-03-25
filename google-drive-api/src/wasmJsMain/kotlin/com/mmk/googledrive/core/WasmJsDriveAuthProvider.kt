package com.mmk.googledrive.core

import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * WasmJS/Web-specific platform context.
 * Web doesn't need special context, but we maintain the pattern.
 */
actual class PlatformContext

/**
 * Factory function to create WasmJS auth provider.
 */
actual fun createAuthProvider(
    context: PlatformContext,
    tokenStorage: TokenStorage,
): DriveAuthProvider = WasmJsDriveAuthProvider(tokenStorage)

/**
 * WasmJS implementation of DriveAuthProvider.
 * 
 * Uses OAuth 2.0 with redirect flow for web applications.
 * This is the standard approach for web-based OAuth.
 * 
 * Flow:
 * 1. Redirect user to Google OAuth URL
 * 2. User authenticates and authorizes
 * 3. Google redirects back with auth code in URL
 * 4. Exchange auth code for tokens
 * 
 * Note: This is a stub implementation. Full web OAuth implementation
 * requires JavaScript interop for:
 * - window.location manipulation
 * - localStorage/sessionStorage access
 * - URL parsing
 */
class WasmJsDriveAuthProvider(
    private val tokenStorage: TokenStorage,
) : DriveAuthProvider {
    
    private val _authState = MutableStateFlow<AuthState>(AuthState.NotAuthenticated)
    override val authState: Flow<AuthState> = _authState
    
    override suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser> {
        _authState.value = AuthState.Authenticating
        
        // Web OAuth implementation would:
        // 1. Build OAuth URL with redirect_uri pointing to current page
        // 2. Store state in sessionStorage for CSRF protection
        // 3. Redirect to Google OAuth
        // 4. Handle callback in page load (parse code from URL)
        // 5. Exchange code for tokens via server or proxy (CORS)
        
        return DriveError.AUTHENTICATION_FAILED.toFailure(
            "Web OAuth not yet implemented. " +
            "Please implement using GAPI or redirect flow."
        )
    }
    
    override suspend fun signOut(): DriveResult<Unit> {
        return try {
            tokenStorage.clear()
            _authState.value = AuthState.NotAuthenticated
            DriveResult.Success(Unit)
        } catch (e: Exception) {
            DriveError.UNKNOWN.toFailure(e.message ?: "Sign-out failed", e)
        }
    }
    
    override suspend fun isAuthenticated(): Boolean {
        return tokenStorage.hasTokens()
    }
    
    override suspend fun restorePreviousSignIn(): DriveResult<DriveUser> {
        return try {
            val user = tokenStorage.getUser()
            val tokens = tokenStorage.getTokens()
            
            if (user != null && tokens != null) {
                _authState.value = AuthState.Authenticated(user, tokens)
                DriveResult.Success(user)
            } else {
                DriveError.NOT_AUTHENTICATED.toFailure("No previous session found")
            }
        } catch (e: Exception) {
            DriveError.NOT_AUTHENTICATED.toFailure(e.message ?: "Failed to restore session", e)
        }
    }
    
    override suspend fun getAccessToken(): DriveResult<String> {
        val tokens = tokenStorage.getTokens()
            ?: return DriveError.NOT_AUTHENTICATED.toFailure("No tokens available")
        
        return DriveResult.Success(tokens.accessToken)
    }
    
    override suspend fun refreshToken(): DriveResult<DriveAuthTokens> {
        // Web apps typically can't refresh tokens directly due to CORS
        // This would require a backend proxy
        return DriveError.NOT_AUTHENTICATED.toFailure(
            "Token refresh requires a backend proxy for web apps"
        )
    }
    
    override suspend fun requestAdditionalScopes(scopes: List<String>): DriveResult<DriveAuthTokens> {
        return DriveError.NOT_AUTHENTICATED.toFailure("Additional scopes not implemented for web")
    }
    
    override suspend fun revokeAccess(): DriveResult<Unit> {
        return signOut()
    }
}
