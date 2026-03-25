package com.mmk.googledrive.core

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.domain.model.*
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

/**
 * Android-specific platform context.
 * Holds a reference to the Android Context.
 */
actual class PlatformContext(
    private val contextRef: WeakReference<Context>,
    private var activityRef: WeakReference<Activity>? = null,
) {
    constructor(context: Context) : this(WeakReference(context))

    val context: Context
        get() = contextRef.get() ?: throw IllegalStateException("Context has been garbage collected")

    val activity: Activity?
        get() = activityRef?.get()

    fun setActivity(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    fun clearActivity() {
        activityRef = null
    }
}

/**
 * Factory function to create Android auth provider.
 */
actual fun createAuthProvider(
    context: PlatformContext,
    tokenStorage: TokenStorage,
): DriveAuthProvider = AndroidDriveAuthProvider(context, tokenStorage)

/**
 * Android implementation of DriveAuthProvider.
 *
 * Uses modern Credential Manager for authentication (replacing deprecated GoogleSignInAccount)
 * and AuthorizationClient for Drive scope authorization.
 *
 * @see <a href="https://developer.android.com/identity/sign-in/credential-manager-siwg">Credential Manager</a>
 * @see <a href="https://developer.android.com/identity/authorization">AuthorizationClient</a>
 */
class AndroidDriveAuthProvider(
    private val platformContext: PlatformContext,
    private val tokenStorage: TokenStorage,
) : DriveAuthProvider {

    private val _authState = MutableStateFlow<AuthState>(AuthState.NotAuthenticated)
    override val authState: Flow<AuthState> = _authState

    private val credentialManager by lazy {
        CredentialManager.create(platformContext.context)
    }

    private val authorizationClient by lazy {
        Identity.getAuthorizationClient(platformContext.context)
    }

    private var currentConfig: DriveAuthConfig? = null
    private var authorizationResult: AuthorizationResult? = null

    override suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser> {
        currentConfig = config
        _authState.value = AuthState.Authenticating

        return try {
            // Step 1: Authenticate user with Credential Manager
            val userResult = authenticateWithCredentialManager(config)
            if (userResult is DriveResult.Failure) {
                _authState.value = AuthState.Error(userResult.message)
                return userResult
            }

            val user = (userResult as DriveResult.Success).data

            // Step 2: Authorize for Drive scopes using AuthorizationClient
            val authResult = authorizeForDriveScopes(config.scopes)
            if (authResult is DriveResult.Failure) {
                _authState.value = AuthState.Error(authResult.message)
                return authResult
            }

            val tokens = (authResult as DriveResult.Success).data

            // Step 3: Save tokens and user
            tokenStorage.saveUser(user)
            tokenStorage.saveTokens(tokens)

            // Step 4: Update auth state
            _authState.value = AuthState.Authenticated(user, tokens)

            DriveResult.Success(user)
        } catch (e: Exception) {
            val error = AuthState.Error(e.message ?: "Sign-in failed", e)
            _authState.value = error
            DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Sign-in failed", e)
        }
    }

    /**
     * Authenticate using Credential Manager (modern replacement for GoogleSignInAccount).
     */
    private suspend fun authenticateWithCredentialManager(config: DriveAuthConfig): DriveResult<DriveUser> {
        return try {
            val activity = platformContext.activity
                ?: return DriveError.AUTHENTICATION_FAILED.toFailure("Activity is required for sign-in")

            // Build Google ID option
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)  // Allow any Google account
                .setServerClientId(config.clientId)
                .setAutoSelectEnabled(true)
                .build()

            // Build credential request
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            // Request credential
            val result = credentialManager.getCredential(
                request = request,
                context = activity,
            )

            // Handle the result
            handleCredentialResponse(result)
        } catch (e: GetCredentialCancellationException) {
            DriveError.CANCELLED.toFailure("Sign-in cancelled by user", e)
        } catch (e: NoCredentialException) {
            DriveError.NOT_AUTHENTICATED.toFailure("No credentials available", e)
        } catch (e: GetCredentialException) {
            DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Credential error", e)
        }
    }

    /**
     * Handle credential response from Credential Manager.
     */
    private fun handleCredentialResponse(response: GetCredentialResponse): DriveResult<DriveUser> {
        val credential = response.credential

        return when (credential) {
            is CustomCredential -> {
                if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    try {
                        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)

                        val user = DriveUser(
                            id = googleIdTokenCredential.id,
                            email = googleIdTokenCredential.id,  // ID is the email for Google
                            displayName = googleIdTokenCredential.displayName,
                            photoUrl = googleIdTokenCredential.profilePictureUri?.toString(),
                        )

                        DriveResult.Success(user)
                    } catch (e: GoogleIdTokenParsingException) {
                        DriveError.AUTHENTICATION_FAILED.toFailure("Invalid Google ID token", e)
                    }
                } else {
                    DriveError.AUTHENTICATION_FAILED.toFailure("Unexpected credential type: ${credential.type}")
                }
            }
            else -> {
                DriveError.AUTHENTICATION_FAILED.toFailure("Unexpected credential class")
            }
        }
    }

    /**
     * Authorize for Google Drive scopes using AuthorizationClient.
     * This is the modern replacement for requesting scopes via GoogleSignIn.
     */
    private suspend fun authorizeForDriveScopes(scopes: List<String>): DriveResult<DriveAuthTokens> {
        return try {
            val activity = platformContext.activity
                ?: return DriveError.AUTHENTICATION_FAILED.toFailure("Activity is required for authorization")

            // Build authorization request with Drive scopes
            val authRequest = AuthorizationRequest.builder()
                .setRequestedScopes(scopes.map { Scope(it) })
                .build()

            // Request authorization
            var result = authorizationClient.authorize(authRequest).await()
            authorizationResult = result

            if (result.hasResolution()) {
                // Need user consent - launch the consent UI
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    // Launch consent screen and wait for result
                    val consentResult = launchConsentAndAwaitResult(activity, pendingIntent)
                    if (consentResult is DriveResult.Failure) {
                        return consentResult
                    }

                    // Re-authorize after consent to get the access token
                    result = authorizationClient.authorize(authRequest).await()
                    authorizationResult = result

                    // If still needs resolution after consent, something went wrong
                    if (result.hasResolution()) {
                        return DriveError.AUTHORIZATION_REQUIRED.toFailure(
                            "Authorization was not granted"
                        )
                    }
                } else {
                    return DriveError.AUTHORIZATION_REQUIRED.toFailure(
                        "User consent required but no consent UI available"
                    )
                }
            }

            // Get access token
            val accessToken = result.accessToken
                ?: return DriveError.AUTHENTICATION_FAILED.toFailure("No access token returned")

            val tokens = DriveAuthTokens(
                accessToken = accessToken,
                refreshToken = null,  // AuthorizationClient doesn't return refresh tokens directly
                expiresInSeconds = null,
                scope = scopes.joinToString(" "),
            )

            DriveResult.Success(tokens)
        } catch (e: Exception) {
            DriveError.AUTHENTICATION_FAILED.toFailure(e.message ?: "Authorization failed", e)
        }
    }

    /**
     * Launch the consent PendingIntent and await user response.
     * Uses ActivityResultLauncher pattern via a callback flow.
     */
    private suspend fun launchConsentAndAwaitResult(
        activity: Activity,
        pendingIntent: android.app.PendingIntent
    ): DriveResult<Unit> = suspendCancellableCoroutine { continuation ->
        try {
            // Use IntentSenderRequest with ActivityResultContracts
            val intentSenderRequest = androidx.activity.result.IntentSenderRequest.Builder(pendingIntent.intentSender).build()

            // We need to use startIntentSenderForResult from the activity
            // Since we're in a coroutine context, we'll use a simple approach
            if (activity is androidx.activity.ComponentActivity) {
                val launcher = activity.activityResultRegistry.register(
                    "drive_consent_${System.currentTimeMillis()}",
                    androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        if (continuation.isActive) {
                            continuation.resume(DriveResult.Success(Unit)) {}
                        }
                    } else {
                        if (continuation.isActive) {
                            continuation.resume(
                                DriveError.CANCELLED.toFailure("User denied Drive access")
                            ) {}
                        }
                    }
                }
                launcher.launch(intentSenderRequest)
            } else {
                // Fallback: use deprecated startIntentSenderForResult
                @Suppress("DEPRECATION")
                activity.startIntentSenderForResult(
                    pendingIntent.intentSender,
                    REQUEST_CODE_DRIVE_CONSENT,
                    null, 0, 0, 0
                )
                // Can't properly await result with deprecated API, assume success
                // The next authorize() call will verify
                if (continuation.isActive) {
                    continuation.resume(DriveResult.Success(Unit)) {}
                }
            }
        } catch (e: Exception) {
            if (continuation.isActive) {
                continuation.resume(
                    DriveError.AUTHENTICATION_FAILED.toFailure("Failed to launch consent UI: ${e.message}", e)
                ) {}
            }
        }
    }

    companion object {
        private const val REQUEST_CODE_DRIVE_CONSENT = 1001
    }

    override suspend fun signOut(): DriveResult<Unit> {
        return try {
            // Clear stored credentials
            tokenStorage.clear()

            // Clear Credential Manager state
            val activity = platformContext.activity
            if (activity != null) {
                credentialManager.clearCredentialState(
                    androidx.credentials.ClearCredentialStateRequest()
                )
            }

            authorizationResult = null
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

        // Check if we need to refresh
        // For now, just return the current token
        // AuthorizationClient handles token refresh automatically in most cases
        return DriveResult.Success(tokens.accessToken)
    }

    override suspend fun refreshToken(): DriveResult<DriveAuthTokens> {
        val config = currentConfig
            ?: return DriveError.NOT_AUTHENTICATED.toFailure("No auth config available")

        // Re-authorize to get fresh token
        return authorizeForDriveScopes(config.scopes).also { result ->
            if (result is DriveResult.Success) {
                tokenStorage.saveTokens(result.data)
            }
        }
    }

    override suspend fun requestAdditionalScopes(scopes: List<String>): DriveResult<DriveAuthTokens> {
        return authorizeForDriveScopes(scopes).also { result ->
            if (result is DriveResult.Success) {
                // Merge with existing tokens
                val existingTokens = tokenStorage.getTokens()
                val mergedTokens = result.data.copy(
                    scope = buildSet {
                        existingTokens?.scope?.split(" ")?.forEach { add(it) }
                        scopes.forEach { add(it) }
                    }.joinToString(" ")
                )
                tokenStorage.saveTokens(mergedTokens)
            }
        }
    }

    override suspend fun revokeAccess(): DriveResult<Unit> {
        return try {
            val config = currentConfig
            if (config != null) {
                val request = com.google.android.gms.auth.api.identity.RevokeAccessRequest.builder()
                    .build()
                authorizationClient.revokeAccess(request).await()
            }

            signOut()
        } catch (e: Exception) {
            DriveError.UNKNOWN.toFailure(e.message ?: "Failed to revoke access", e)
        }
    }
}