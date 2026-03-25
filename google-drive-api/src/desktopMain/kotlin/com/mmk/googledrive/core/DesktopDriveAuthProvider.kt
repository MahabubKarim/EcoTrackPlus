package com.mmk.googledrive.core

import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.domain.model.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.URI
import java.net.URLEncoder

/**
 * Desktop-specific platform context.
 * Desktop doesn't need special context, but we maintain the pattern.
 */
actual class PlatformContext

/**
 * Factory function to create Desktop auth provider.
 */
actual fun createAuthProvider(
    context: PlatformContext,
    tokenStorage: TokenStorage,
): DriveAuthProvider = DesktopDriveAuthProvider(tokenStorage)

/**
 * Desktop implementation of DriveAuthProvider.
 * 
 * Uses OAuth 2.0 with a local redirect server for the authorization callback.
 * This is the standard approach for desktop applications.
 * 
 * Flow:
 * 1. Start local HTTP server on a random port
 * 2. Open browser with Google OAuth URL
 * 3. User authenticates and authorizes
 * 4. Google redirects to local server with auth code
 * 5. Exchange auth code for tokens
 */
class DesktopDriveAuthProvider(
    private val tokenStorage: TokenStorage,
    private val httpClient: HttpClient = HttpClient(),
) : DriveAuthProvider {
    
    companion object {
        private const val OAUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth"
        private const val TOKEN_URL = "https://oauth2.googleapis.com/token"
        private const val REVOKE_URL = "https://oauth2.googleapis.com/revoke"
        private const val REDIRECT_PATH = "/oauth2callback"
    }
    
    private val _authState = MutableStateFlow<AuthState>(AuthState.NotAuthenticated)
    override val authState: Flow<AuthState> = _authState
    
    private var currentConfig: DriveAuthConfig? = null
    
    override suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser> {
        currentConfig = config
        _authState.value = AuthState.Authenticating
        
        return withContext(Dispatchers.IO) {
            try {
                // Step 1: Start local server for OAuth callback
                val (port, authCode) = startLocalServerAndGetAuthCode(config)
                
                if (authCode == null) {
                    _authState.value = AuthState.Error("No auth code received")
                    return@withContext DriveError.AUTHENTICATION_FAILED.toFailure("Authorization failed - no code received")
                }
                
                // Step 2: Exchange auth code for tokens
                val redirectUri = "http://localhost:$port$REDIRECT_PATH"
                val tokensResult = exchangeCodeForTokens(config, authCode, redirectUri)
                
                if (tokensResult is DriveResult.Failure) {
                    _authState.value = AuthState.Error(tokensResult.message)
                    return@withContext tokensResult
                }
                
                val tokens = (tokensResult as DriveResult.Success).data
                
                // Step 3: Get user info
                val userResult = getUserInfo(tokens.accessToken)
                
                if (userResult is DriveResult.Failure) {
                    _authState.value = AuthState.Error(userResult.message)
                    return@withContext userResult
                }
                
                val user = (userResult as DriveResult.Success).data
                
                // Step 4: Save and update state
                tokenStorage.saveTokens(tokens)
                tokenStorage.saveUser(user)
                
                _authState.value = AuthState.Authenticated(user, tokens)
                
                DriveResult.Success(user)
            } catch (e: Exception) {
                val error = AuthState.Error(e.message ?: "Sign-in failed", e)
                _authState.value = error
                DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Sign-in failed", e)
            }
        }
    }
    
    /**
     * Start a local HTTP server and open the browser for OAuth.
     * Returns the port and the authorization code.
     */
    private suspend fun startLocalServerAndGetAuthCode(config: DriveAuthConfig): Pair<Int, String?> {
        // Find an available port
        val serverSocket = ServerSocket(0)
        val port = serverSocket.localPort
        
        try {
            val redirectUri = "http://localhost:$port$REDIRECT_PATH"
            
            // Build OAuth URL
            val authUrl = buildString {
                append(OAUTH_URL)
                append("?client_id=").append(URLEncoder.encode(config.clientId, "UTF-8"))
                append("&redirect_uri=").append(URLEncoder.encode(redirectUri, "UTF-8"))
                append("&response_type=code")
                append("&scope=").append(URLEncoder.encode(config.scopes.joinToString(" "), "UTF-8"))
                append("&access_type=offline")
                append("&prompt=consent")
            }
            
            // Open browser
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(authUrl))
            } else {
                println("Please open this URL in your browser:\n$authUrl")
            }
            
            // Wait for callback (with timeout)
            serverSocket.soTimeout = 300_000 // 5 minutes timeout
            val clientSocket = serverSocket.accept()
            
            val reader = BufferedReader(InputStreamReader(clientSocket.getInputStream()))
            val writer = PrintWriter(clientSocket.getOutputStream(), true)
            
            // Read the HTTP request
            val requestLine = reader.readLine()
            
            // Parse the authorization code from the request
            var authCode: String? = null
            var error: String? = null
            
            if (requestLine != null && requestLine.contains(REDIRECT_PATH)) {
                val queryStart = requestLine.indexOf("?")
                val queryEnd = requestLine.indexOf(" HTTP")
                
                if (queryStart != -1 && queryEnd != -1) {
                    val queryString = requestLine.substring(queryStart + 1, queryEnd)
                    val params = queryString.split("&").associate {
                        val parts = it.split("=", limit = 2)
                        parts[0] to (parts.getOrNull(1) ?: "")
                    }
                    
                    authCode = params["code"]
                    error = params["error"]
                }
            }
            
            // Send response to browser
            val responseBody = if (authCode != null) {
                """
                <!DOCTYPE html>
                <html>
                <head><title>Authorization Successful</title></head>
                <body>
                    <h1>Authorization Successful!</h1>
                    <p>You can close this window and return to the application.</p>
                    <script>window.close();</script>
                </body>
                </html>
                """.trimIndent()
            } else {
                """
                <!DOCTYPE html>
                <html>
                <head><title>Authorization Failed</title></head>
                <body>
                    <h1>Authorization Failed</h1>
                    <p>Error: ${error ?: "Unknown error"}</p>
                    <p>Please close this window and try again.</p>
                </body>
                </html>
                """.trimIndent()
            }
            
            writer.println("HTTP/1.1 200 OK")
            writer.println("Content-Type: text/html")
            writer.println("Content-Length: ${responseBody.length}")
            writer.println()
            writer.println(responseBody)
            
            clientSocket.close()
            
            return port to authCode
        } finally {
            serverSocket.close()
        }
    }
    
    /**
     * Exchange authorization code for tokens.
     */
    private suspend fun exchangeCodeForTokens(
        config: DriveAuthConfig,
        code: String,
        redirectUri: String
    ): DriveResult<DriveAuthTokens> {
        return try {
            val response = httpClient.post(TOKEN_URL) {
                contentType(ContentType.Application.FormUrlEncoded)
                setBody(FormDataContent(Parameters.build {
                    append("client_id", config.clientId)
                    config.clientSecret?.let { append("client_secret", it) }
                    append("code", code)
                    append("redirect_uri", redirectUri)
                    append("grant_type", "authorization_code")
                }))
            }
            
            if (response.status.isSuccess()) {
                val tokenResponse: TokenResponse = response.body()
                
                DriveResult.Success(
                    DriveAuthTokens(
                        accessToken = tokenResponse.accessToken,
                        refreshToken = tokenResponse.refreshToken,
                        expiresInSeconds = tokenResponse.expiresIn,
                        scope = tokenResponse.scope ?: config.scopes.joinToString(" "),
                    )
                )
            } else {
                DriveError.AUTHENTICATION_FAILED.toFailure("Token exchange failed: ${response.status}")
            }
        } catch (e: Exception) {
            DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Token exchange failed", e)
        }
    }
    
    /**
     * Get user info from Google.
     */
    private suspend fun getUserInfo(accessToken: String): DriveResult<DriveUser> {
        return try {
            val response = httpClient.get("https://www.googleapis.com/oauth2/v2/userinfo") {
                bearerAuth(accessToken)
            }
            
            if (response.status.isSuccess()) {
                val userInfo: UserInfoResponse = response.body()
                
                DriveResult.Success(
                    DriveUser(
                        id = userInfo.id,
                        email = userInfo.email,
                        displayName = userInfo.name,
                        photoUrl = userInfo.picture,
                    )
                )
            } else {
                DriveError.AUTHENTICATION_FAILED.toFailure("Failed to get user info: ${response.status}")
            }
        } catch (e: Exception) {
            DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Failed to get user info", e)
        }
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
        
        // TODO: Check token expiration and refresh if needed
        return DriveResult.Success(tokens.accessToken)
    }
    
    override suspend fun refreshToken(): DriveResult<DriveAuthTokens> {
        val config = currentConfig
            ?: return DriveError.NOT_AUTHENTICATED.toFailure("No auth config available")
        
        val tokens = tokenStorage.getTokens()
            ?: return DriveError.NOT_AUTHENTICATED.toFailure("No tokens available")
        
        val refreshToken = tokens.refreshToken
            ?: return DriveError.NOT_AUTHENTICATED.toFailure("No refresh token available")
        
        return try {
            val response = httpClient.post(TOKEN_URL) {
                contentType(ContentType.Application.FormUrlEncoded)
                setBody(FormDataContent(Parameters.build {
                    append("client_id", config.clientId)
                    config.clientSecret?.let { append("client_secret", it) }
                    append("refresh_token", refreshToken)
                    append("grant_type", "refresh_token")
                }))
            }
            
            if (response.status.isSuccess()) {
                val tokenResponse: TokenResponse = response.body()
                
                val newTokens = DriveAuthTokens(
                    accessToken = tokenResponse.accessToken,
                    refreshToken = tokenResponse.refreshToken ?: refreshToken,
                    expiresInSeconds = tokenResponse.expiresIn,
                    scope = tokenResponse.scope ?: tokens.scope,
                )
                
                tokenStorage.saveTokens(newTokens)
                
                DriveResult.Success(newTokens)
            } else {
                DriveError.AUTHENTICATION_FAILED.toFailure("Token refresh failed: ${response.status}")
            }
        } catch (e: Exception) {
            DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Token refresh failed", e)
        }
    }
    
    override suspend fun requestAdditionalScopes(scopes: List<String>): DriveResult<DriveAuthTokens> {
        // For desktop, we need to go through the full OAuth flow again with new scopes
        val config = currentConfig
            ?: return DriveError.NOT_AUTHENTICATED.toFailure("No auth config available")
        
        val newConfig = config.copy(scopes = (config.scopes + scopes).distinct())
        
        return signIn(newConfig).map { tokenStorage.getTokens()!! }
    }
    
    override suspend fun revokeAccess(): DriveResult<Unit> {
        return try {
            val tokens = tokenStorage.getTokens()
            
            if (tokens != null) {
                httpClient.post(REVOKE_URL) {
                    contentType(ContentType.Application.FormUrlEncoded)
                    setBody(FormDataContent(Parameters.build {
                        append("token", tokens.accessToken)
                    }))
                }
            }
            
            signOut()
        } catch (e: Exception) {
            DriveError.UNKNOWN.toFailure(e.message ?: "Failed to revoke access", e)
        }
    }
}

/**
 * Token response from OAuth endpoint.
 */
@kotlinx.serialization.Serializable
private data class TokenResponse(
    @kotlinx.serialization.SerialName("access_token")
    val accessToken: String,
    @kotlinx.serialization.SerialName("refresh_token")
    val refreshToken: String? = null,
    @kotlinx.serialization.SerialName("expires_in")
    val expiresIn: Long? = null,
    @kotlinx.serialization.SerialName("scope")
    val scope: String? = null,
    @kotlinx.serialization.SerialName("token_type")
    val tokenType: String? = null,
)

/**
 * User info response from Google.
 */
@kotlinx.serialization.Serializable
private data class UserInfoResponse(
    val id: String,
    val email: String,
    val name: String? = null,
    val picture: String? = null,
)
