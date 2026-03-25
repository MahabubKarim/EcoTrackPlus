package com.mmk.googledrive.core

import com.mmk.googledrive.domain.model.*
import kotlinx.coroutines.flow.Flow

/**
 * Platform-specific authentication provider.
 * Each platform implements this interface using its native auth mechanisms.
 * 
 * - Android: Uses Credential Manager + AuthorizationClient
 * - iOS: Uses GIDSignIn
 * - Desktop: Uses OAuth browser flow
 * - Web: Uses OAuth redirect flow
 */
interface DriveAuthProvider {
    /**
     * Observe authentication state changes.
     */
    val authState: Flow<AuthState>
    
    /**
     * Sign in to Google.
     * 
     * @param config Auth configuration with client ID and scopes
     * @return Result containing user info or error
     */
    suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser>
    
    /**
     * Sign out and clear stored credentials.
     */
    suspend fun signOut(): DriveResult<Unit>
    
    /**
     * Check if user is currently authenticated.
     */
    suspend fun isAuthenticated(): Boolean
    
    /**
     * Restore previous sign-in session.
     * Called on app startup to maintain session.
     */
    suspend fun restorePreviousSignIn(): DriveResult<DriveUser>
    
    /**
     * Get current access token.
     * Refreshes if expired.
     */
    suspend fun getAccessToken(): DriveResult<String>
    
    /**
     * Refresh the access token.
     */
    suspend fun refreshToken(): DriveResult<DriveAuthTokens>
    
    /**
     * Request additional scopes.
     * Used for incremental authorization.
     */
    suspend fun requestAdditionalScopes(scopes: List<String>): DriveResult<DriveAuthTokens>
    
    /**
     * Revoke access and clear all stored data.
     */
    suspend fun revokeAccess(): DriveResult<Unit>
}

/**
 * Context provider for platform-specific operations.
 * Provides necessary context objects for auth operations.
 */
expect class PlatformContext

/**
 * Factory for creating platform-specific auth providers.
 */
expect fun createAuthProvider(
    context: PlatformContext,
    tokenStorage: com.mmk.googledrive.data.local.TokenStorage,
): DriveAuthProvider
