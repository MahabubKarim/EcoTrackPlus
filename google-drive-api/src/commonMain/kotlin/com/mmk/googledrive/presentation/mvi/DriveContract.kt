package com.mmk.googledrive.presentation.mvi

import com.mmk.googledrive.domain.model.*

/**
 * MVI State for Google Drive operations.
 * Represents the complete UI state at any point in time.
 */
data class DriveState(
    // Authentication state
    val authState: AuthState = AuthState.NotAuthenticated,
    val user: DriveUser? = null,
    
    // File list state
    val files: List<DriveFile> = emptyList(),
    val currentFolder: DriveFolder? = null,
    val isLoadingFiles: Boolean = false,
    val hasMoreFiles: Boolean = false,
    val nextPageToken: String? = null,
    
    // Upload state
    val isUploading: Boolean = false,
    val uploadProgress: UploadProgress? = null,
    val lastUploadedFile: DriveFile? = null,
    
    // Download state
    val isDownloading: Boolean = false,
    val downloadProgress: DownloadProgress? = null,
    val lastDownloadedContent: ByteArray? = null,
    
    // Storage quota
    val storageQuota: DriveQuota? = null,
    
    // Selected files for batch operations
    val selectedFiles: Set<String> = emptySet(),
    
    // Error state
    val error: DriveError? = null,
    val errorMessage: String? = null,
    
    // General loading state
    val isLoading: Boolean = false,
) {
    /**
     * Check if user is authenticated.
     */
    val isAuthenticated: Boolean
        get() = authState is AuthState.Authenticated
    
    /**
     * Check if any operation is in progress.
     */
    val isBusy: Boolean
        get() = isLoading || isLoadingFiles || isUploading || isDownloading
    
    /**
     * Get the number of selected files.
     */
    val selectedCount: Int
        get() = selectedFiles.size
    
    /**
     * Check if there's an error.
     */
    val hasError: Boolean
        get() = error != null

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as DriveState

        if (isLoadingFiles != other.isLoadingFiles) return false
        if (hasMoreFiles != other.hasMoreFiles) return false
        if (isUploading != other.isUploading) return false
        if (isDownloading != other.isDownloading) return false
        if (isLoading != other.isLoading) return false
        if (authState != other.authState) return false
        if (user != other.user) return false
        if (files != other.files) return false
        if (currentFolder != other.currentFolder) return false
        if (nextPageToken != other.nextPageToken) return false
        if (uploadProgress != other.uploadProgress) return false
        if (lastUploadedFile != other.lastUploadedFile) return false
        if (downloadProgress != other.downloadProgress) return false
        if (!lastDownloadedContent.contentEquals(other.lastDownloadedContent)) return false
        if (storageQuota != other.storageQuota) return false
        if (selectedFiles != other.selectedFiles) return false
        if (error != other.error) return false
        if (errorMessage != other.errorMessage) return false
        if (isAuthenticated != other.isAuthenticated) return false
        if (isBusy != other.isBusy) return false
        if (selectedCount != other.selectedCount) return false
        if (hasError != other.hasError) return false

        return true
    }

    override fun hashCode(): Int {
        var result = isLoadingFiles.hashCode()
        result = 31 * result + hasMoreFiles.hashCode()
        result = 31 * result + isUploading.hashCode()
        result = 31 * result + isDownloading.hashCode()
        result = 31 * result + isLoading.hashCode()
        result = 31 * result + authState.hashCode()
        result = 31 * result + (user?.hashCode() ?: 0)
        result = 31 * result + files.hashCode()
        result = 31 * result + (currentFolder?.hashCode() ?: 0)
        result = 31 * result + (nextPageToken?.hashCode() ?: 0)
        result = 31 * result + (uploadProgress?.hashCode() ?: 0)
        result = 31 * result + (lastUploadedFile?.hashCode() ?: 0)
        result = 31 * result + (downloadProgress?.hashCode() ?: 0)
        result = 31 * result + (lastDownloadedContent?.contentHashCode() ?: 0)
        result = 31 * result + (storageQuota?.hashCode() ?: 0)
        result = 31 * result + selectedFiles.hashCode()
        result = 31 * result + (error?.hashCode() ?: 0)
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        result = 31 * result + isAuthenticated.hashCode()
        result = 31 * result + isBusy.hashCode()
        result = 31 * result + selectedCount
        result = 31 * result + hasError.hashCode()
        return result
    }
}

/**
 * MVI Intent for Google Drive operations.
 * Represents all possible user actions and system events.
 */
sealed interface DriveIntent {
    // ============================================================
    // Authentication Intents
    // ============================================================
    
    /**
     * User wants to sign in to Google Drive.
     */
    data class SignIn(val config: DriveAuthConfig) : DriveIntent
    
    /**
     * User wants to sign out.
     */
    data object SignOut : DriveIntent
    
    /**
     * Restore previous sign-in session on app startup.
     */
    data object RestorePreviousSignIn : DriveIntent
    
    // ============================================================
    // File Operation Intents
    // ============================================================
    
    /**
     * Load files from current folder or root.
     */
    data class LoadFiles(val query: DriveFileQuery = DriveFileQuery()) : DriveIntent
    
    /**
     * Load more files (pagination).
     */
    data object LoadMoreFiles : DriveIntent
    
    /**
     * Navigate to a folder.
     */
    data class NavigateToFolder(val folder: DriveFolder) : DriveIntent
    
    /**
     * Navigate to parent folder.
     */
    data object NavigateUp : DriveIntent
    
    /**
     * Refresh the file list.
     */
    data object RefreshFiles : DriveIntent
    
    /**
     * Upload a file.
     */
    data class UploadFile(
        val fileName: String,
        val mimeType: String,
        val content: ByteArray,
        val config: UploadConfig = UploadConfig(),
    ) : DriveIntent
    
    /**
     * Download a file.
     */
    data class DownloadFile(val fileId: String) : DriveIntent
    
    /**
     * Delete a file.
     */
    data class DeleteFile(val fileId: String, val permanent: Boolean = false) : DriveIntent
    
    /**
     * Delete selected files.
     */
    data class DeleteSelectedFiles(val permanent: Boolean = false) : DriveIntent
    
    /**
     * Update file metadata.
     */
    data class UpdateFile(
        val fileId: String,
        val name: String? = null,
        val description: String? = null,
        val starred: Boolean? = null,
    ) : DriveIntent
    
    /**
     * Move a file.
     */
    data class MoveFile(val fileId: String, val newParentId: String) : DriveIntent
    
    /**
     * Copy a file.
     */
    data class CopyFile(
        val fileId: String,
        val newName: String,
        val parentFolderId: String? = null,
    ) : DriveIntent
    
    // ============================================================
    // Folder Operation Intents
    // ============================================================
    
    /**
     * Create a new folder.
     */
    data class CreateFolder(
        val name: String,
        val parentFolderId: String? = null,
    ) : DriveIntent
    
    // ============================================================
    // Selection Intents
    // ============================================================
    
    /**
     * Toggle file selection.
     */
    data class ToggleFileSelection(val fileId: String) : DriveIntent
    
    /**
     * Select all files.
     */
    data object SelectAllFiles : DriveIntent
    
    /**
     * Clear all selections.
     */
    data object ClearSelection : DriveIntent
    
    // ============================================================
    // Search Intents
    // ============================================================
    
    /**
     * Search for files.
     */
    data class SearchFiles(
        val searchTerm: String,
        val mimeTypes: List<String> = emptyList(),
    ) : DriveIntent
    
    // ============================================================
    // Storage Intents
    // ============================================================
    
    /**
     * Load storage quota information.
     */
    data object LoadStorageQuota : DriveIntent
    
    // ============================================================
    // Error Handling Intents
    // ============================================================
    
    /**
     * Clear the current error.
     */
    data object ClearError : DriveIntent
    
    /**
     * Cancel current operation.
     */
    data object CancelOperation : DriveIntent
}

/**
 * MVI Effect for Google Drive operations.
 * Represents one-time side effects that should be handled by the UI.
 */
sealed interface DriveEffect {
    // ============================================================
    // Navigation Effects
    // ============================================================
    
    /**
     * Navigate to sign-in screen.
     */
    data object NavigateToSignIn : DriveEffect
    
    /**
     * Navigate back after sign out.
     */
    data object NavigateAfterSignOut : DriveEffect
    
    /**
     * Sign in was successful.
     */
    data class SignInSuccess(val user: DriveUser) : DriveEffect
    
    /**
     * Sign out was successful.
     */
    data object SignOutSuccess : DriveEffect
    
    // ============================================================
    // Success Effects
    // ============================================================
    
    /**
     * File uploaded successfully.
     */
    data class FileUploaded(val file: DriveFile) : DriveEffect
    
    /**
     * File downloaded successfully.
     */
    data class FileDownloaded(val fileId: String, val content: ByteArray) : DriveEffect
    
    /**
     * File deleted successfully.
     */
    data class FileDeleted(val fileId: String) : DriveEffect
    
    /**
     * Files deleted successfully.
     */
    data class FilesDeleted(val fileIds: List<String>) : DriveEffect
    
    /**
     * Folder created successfully.
     */
    data class FolderCreated(val folder: DriveFolder) : DriveEffect
    
    /**
     * File updated successfully.
     */
    data class FileUpdated(val file: DriveFile) : DriveEffect
    
    // ============================================================
    // Error Effects
    // ============================================================
    
    /**
     * Show an error message.
     */
    data class ShowError(val error: DriveError, val message: String) : DriveEffect
    
    /**
     * Show a toast message.
     */
    data class ShowToast(val message: String) : DriveEffect
    
    // ============================================================
    // Permission Effects
    // ============================================================
    
    /**
     * Request additional permissions.
     */
    data class RequestPermissions(val scopes: List<String>) : DriveEffect
}

/**
 * Reducer function type for state updates.
 */
typealias DriveReducer = (DriveState, DriveIntent) -> DriveState
