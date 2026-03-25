package com.mmk.googledrive.domain.repository

import com.mmk.googledrive.domain.model.*
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for Google Drive operations.
 * Platform-specific implementations provide the actual functionality.
 * 
 * Follows the Repository pattern from Clean Architecture to abstract
 * data access from the domain layer.
 */
interface GoogleDriveRepository {
    
    // ============================================================
    // Authentication Operations
    // ============================================================
    
    /**
     * Observe the current authentication state.
     * Emits updates when auth state changes.
     */
    val authState: Flow<AuthState>
    
    /**
     * Sign in to Google Drive.
     * On mobile, this will trigger the native sign-in flow.
     * On desktop/web, this will open a browser for OAuth.
     * 
     * @param config Authentication configuration
     * @return Result containing the authenticated user or error
     */
    suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser>
    
    /**
     * Sign out from Google Drive.
     * Clears stored tokens and resets auth state.
     */
    suspend fun signOut(): DriveResult<Unit>
    
    /**
     * Check if user is currently authenticated.
     */
    suspend fun isAuthenticated(): Boolean
    
    /**
     * Restore previous sign-in session if available.
     * Called on app startup to maintain session.
     */
    suspend fun restorePreviousSignIn(): DriveResult<DriveUser>
    
    /**
     * Refresh the access token if expired.
     */
    suspend fun refreshToken(): DriveResult<DriveAuthTokens>
    
    // ============================================================
    // File Operations
    // ============================================================
    
    /**
     * List files in Google Drive.
     * 
     * @param query Query parameters for filtering
     * @return Result containing the file list or error
     */
    suspend fun listFiles(query: DriveFileQuery = DriveFileQuery()): DriveResult<DriveFileListResult>
    
    /**
     * Get metadata for a specific file.
     * 
     * @param fileId The Drive file ID
     * @return Result containing the file metadata or error
     */
    suspend fun getFile(fileId: String): DriveResult<DriveFile>
    
    /**
     * Upload a file to Google Drive.
     * 
     * @param fileName Name for the uploaded file
     * @param mimeType MIME type of the file
     * @param content File content as byte array
     * @param config Upload configuration
     * @return Result containing the uploaded file metadata or error
     */
    suspend fun uploadFile(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig = UploadConfig(),
    ): DriveResult<DriveFile>
    
    /**
     * Upload a file with progress tracking.
     * Recommended for large files.
     * 
     * @param fileName Name for the uploaded file
     * @param mimeType MIME type of the file
     * @param content File content as byte array
     * @param config Upload configuration
     * @return Flow of upload progress and final result
     */
    fun uploadFileWithProgress(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig = UploadConfig(),
    ): Flow<DriveResult<UploadProgress>>
    
    /**
     * Download a file from Google Drive.
     * 
     * @param fileId The Drive file ID
     * @return Result containing the file content as byte array or error
     */
    suspend fun downloadFile(fileId: String): DriveResult<ByteArray>
    
    /**
     * Download a file with progress tracking.
     * Recommended for large files.
     * 
     * @param fileId The Drive file ID
     * @return Flow of download progress and final content
     */
    fun downloadFileWithProgress(fileId: String): Flow<DriveResult<DownloadProgress>>
    
    /**
     * Delete a file from Google Drive.
     * 
     * @param fileId The Drive file ID
     * @param permanent If true, permanently deletes; otherwise moves to trash
     * @return Result indicating success or error
     */
    suspend fun deleteFile(fileId: String, permanent: Boolean = false): DriveResult<Unit>
    
    /**
     * Update file metadata (name, description, etc.).
     * 
     * @param fileId The Drive file ID
     * @param name New name (optional)
     * @param description New description (optional)
     * @param starred Update starred status (optional)
     * @return Result containing the updated file metadata or error
     */
    suspend fun updateFile(
        fileId: String,
        name: String? = null,
        description: String? = null,
        starred: Boolean? = null,
    ): DriveResult<DriveFile>
    
    /**
     * Move a file to a different folder.
     * 
     * @param fileId The Drive file ID
     * @param newParentId The new parent folder ID
     * @return Result containing the updated file metadata or error
     */
    suspend fun moveFile(fileId: String, newParentId: String): DriveResult<DriveFile>
    
    /**
     * Copy a file.
     * 
     * @param fileId The source file ID
     * @param newName Name for the copy
     * @param parentFolderId Destination folder (optional)
     * @return Result containing the copied file metadata or error
     */
    suspend fun copyFile(
        fileId: String,
        newName: String,
        parentFolderId: String? = null,
    ): DriveResult<DriveFile>
    
    // ============================================================
    // Folder Operations
    // ============================================================
    
    /**
     * Create a new folder in Google Drive.
     * 
     * @param name Folder name
     * @param parentFolderId Parent folder ID (null for root)
     * @return Result containing the created folder or error
     */
    suspend fun createFolder(
        name: String,
        parentFolderId: String? = null,
    ): DriveResult<DriveFolder>
    
    /**
     * Get or create an app-specific folder.
     * Useful for organizing app data.
     * 
     * @param folderName Name of the app folder
     * @return Result containing the folder or error
     */
    suspend fun getOrCreateAppFolder(folderName: String): DriveResult<DriveFolder>
    
    // ============================================================
    // Storage Information
    // ============================================================
    
    /**
     * Get the user's Drive storage quota information.
     */
    suspend fun getStorageQuota(): DriveResult<DriveQuota>
    
    // ============================================================
    // Search Operations
    // ============================================================
    
    /**
     * Search for files by name.
     * 
     * @param searchTerm The search term
     * @param mimeTypes Filter by MIME types (optional)
     * @return Result containing matching files or error
     */
    suspend fun searchFiles(
        searchTerm: String,
        mimeTypes: List<String> = emptyList(),
    ): DriveResult<List<DriveFile>>
}

/**
 * Extension function to filter files by type.
 */
fun List<DriveFile>.images(): List<DriveFile> = filter { DriveMimeTypes.isImage(it.mimeType) }

/**
 * Extension function to filter videos.
 */
fun List<DriveFile>.videos(): List<DriveFile> = filter { DriveMimeTypes.isVideo(it.mimeType) }

/**
 * Extension function to filter files by MIME type.
 */
fun List<DriveFile>.byMimeType(mimeType: String): List<DriveFile> = filter { it.mimeType == mimeType }
