package com.mmk.googledrive.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents the authenticated user's account information.
 */
@Serializable
data class DriveUser(
    val id: String,
    val email: String,
    val displayName: String?,
    val photoUrl: String?,
)

/**
 * OAuth2 tokens for Google Drive API access.
 */
@Serializable
data class DriveAuthTokens(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Long?,
    val tokenType: String = "Bearer",
    val scope: String,
)

/**
 * Represents the current authentication state.
 */
sealed interface AuthState {
    /**
     * User is not authenticated.
     */
    data object NotAuthenticated : AuthState
    
    /**
     * Authentication is in progress.
     */
    data object Authenticating : AuthState
    
    /**
     * User is authenticated and ready to use Drive.
     */
    data class Authenticated(
        val user: DriveUser,
        val tokens: DriveAuthTokens,
    ) : AuthState
    
    /**
     * Authentication failed with an error.
     */
    data class Error(
        val message: String,
        val exception: Throwable? = null,
    ) : AuthState
}

/**
 * OAuth scopes for Google Drive API.
 * Choose the minimum scope needed for your use case.
 */
object DriveScopes {
    /**
     * Full, permissive scope to access all of a user's files.
     * Use with caution - requires verification.
     */
    const val DRIVE = "https://www.googleapis.com/auth/drive"
    
    /**
     * Per-file access to files created or opened by the app.
     * Recommended for most use cases.
     */
    const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    
    /**
     * Allows read-only access to file metadata and file content.
     */
    const val DRIVE_READONLY = "https://www.googleapis.com/auth/drive.readonly"
    
    /**
     * Allows access to the app-specific folder in the user's Drive.
     * Best for app data storage.
     */
    const val DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    
    /**
     * Allows read/write access to file metadata, but not content.
     */
    const val DRIVE_METADATA = "https://www.googleapis.com/auth/drive.metadata"
    
    /**
     * Allows read/write access to file metadata.
     */
    const val DRIVE_METADATA_READONLY = "https://www.googleapis.com/auth/drive.metadata.readonly"
    
    /**
     * Allows access to the photos and videos in user's Drive.
     */
    const val DRIVE_PHOTOS_READONLY = "https://www.googleapis.com/auth/drive.photos.readonly"

    /**
     * Full access scope as a list.
     */
    val fullAccess = listOf(DRIVE)
}

/**
 * Configuration for Drive authentication.
 */
data class DriveAuthConfig(
    val clientId: String,
    val clientSecret: String? = null,   // Required for Desktop/Web, not for mobile
    val scopes: List<String> = listOf(DriveScopes.DRIVE_FILE),
    val applicationName: String = "GoogleDriveModule",
    val redirectUri: String? = null,    // Platform-specific
)

/**
 * Generic result wrapper for Drive operations.
 */
sealed interface DriveResult<out T> {
    /**
     * Operation completed successfully.
     */
    data class Success<T>(val data: T) : DriveResult<T>
    
    /**
     * Operation failed with an error.
     */
    data class Failure(
        val error: DriveError,
        val message: String,
        val cause: Throwable? = null,
    ) : DriveResult<Nothing>
    
    /**
     * Check if this result is successful.
     */
    val isSuccess: Boolean
        get() = this is Success
    
    /**
     * Check if this result is a failure.
     */
    val isFailure: Boolean
        get() = this is Failure
}

/**
 * Get the data if successful, or null if failed.
 */
inline fun <T> DriveResult<T>.getOrNull(): T? = when (this) {
    is DriveResult.Success -> data
    is DriveResult.Failure -> null
}

/**
 * Get the data if successful, or throw an exception if failed.
 */
inline fun <T> DriveResult<T>.getOrThrow(): T = when (this) {
    is DriveResult.Success -> data
    is DriveResult.Failure -> throw cause ?: DriveException(error, message)
}

/**
 * Map the success value to another type.
 */
inline fun <T, R> DriveResult<T>.map(transform: (T) -> R): DriveResult<R> = when (this) {
    is DriveResult.Success -> DriveResult.Success(transform(data))
    is DriveResult.Failure -> this
}

/**
 * Execute a block if the result is successful.
 */
inline fun <T> DriveResult<T>.onSuccess(block: (T) -> Unit): DriveResult<T> {
    if (this is DriveResult.Success) block(data)
    return this
}

/**
 * Execute a block if the result is a failure.
 */
inline fun <T> DriveResult<T>.onFailure(block: (DriveError, String, Throwable?) -> Unit): DriveResult<T> {
    if (this is DriveResult.Failure) block(error, message, cause)
    return this
}

/**
 * Error types for Drive operations.
 */
enum class DriveError {
    // Authentication errors
    NOT_AUTHENTICATED,
    AUTHENTICATION_FAILED,
    AUTHORIZATION_REQUIRED,
    TOKEN_EXPIRED,
    INVALID_CREDENTIALS,
    
    // Network errors
    NETWORK_ERROR,
    TIMEOUT,
    
    // API errors
    QUOTA_EXCEEDED,
    RATE_LIMITED,
    FILE_NOT_FOUND,
    FOLDER_NOT_FOUND,
    PERMISSION_DENIED,
    INSUFFICIENT_PERMISSIONS,
    
    // File operation errors
    UPLOAD_FAILED,
    DOWNLOAD_FAILED,
    DELETE_FAILED,
    CREATE_FOLDER_FAILED,
    
    // Platform-specific errors
    PLATFORM_NOT_SUPPORTED,
    GOOGLE_PLAY_SERVICES_UNAVAILABLE,
    
    // General errors
    UNKNOWN,
    CANCELLED,
    INVALID_REQUEST,
}

/**
 * Custom exception for Drive operations.
 */
class DriveException(
    val error: DriveError,
    override val message: String,
    override val cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Extension function to create a success result.
 */
fun <T> T.toSuccess(): DriveResult<T> = DriveResult.Success(this)

/**
 * Extension function to create a failure result.
 */
fun DriveError.toFailure(message: String, cause: Throwable? = null): DriveResult<Nothing> =
    DriveResult.Failure(this, message, cause)
