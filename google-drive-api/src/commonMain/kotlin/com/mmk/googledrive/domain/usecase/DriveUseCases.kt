package com.mmk.googledrive.domain.usecase

import com.mmk.googledrive.domain.model.*
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import kotlinx.coroutines.flow.Flow

/**
 * Base interface for use cases.
 * Use cases encapsulate business logic and orchestrate data flow.
 */
interface UseCase

// ============================================================
// Authentication Use Cases
// ============================================================

/**
 * Use case for signing in to Google Drive.
 */
class SignInUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(config: DriveAuthConfig): DriveResult<DriveUser> =
        repository.signIn(config)
}

/**
 * Use case for signing out from Google Drive.
 */
class SignOutUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(): DriveResult<Unit> = repository.signOut()
}

/**
 * Use case for observing authentication state.
 */
class ObserveAuthStateUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    operator fun invoke(): Flow<AuthState> = repository.authState
}

/**
 * Use case for restoring previous sign-in session.
 */
class RestorePreviousSignInUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(): DriveResult<DriveUser> = repository.restorePreviousSignIn()
}

/**
 * Use case for checking if user is authenticated.
 */
class IsAuthenticatedUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(): Boolean = repository.isAuthenticated()
}

// ============================================================
// File Operation Use Cases
// ============================================================

/**
 * Use case for listing files in Google Drive.
 */
class ListFilesUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        query: DriveFileQuery = DriveFileQuery(),
    ): DriveResult<DriveFileListResult> = repository.listFiles(query)
}

/**
 * Use case for getting a specific file's metadata.
 */
class GetFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(fileId: String): DriveResult<DriveFile> =
        repository.getFile(fileId)
}

/**
 * Use case for uploading a file to Google Drive.
 */
class UploadFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig = UploadConfig(),
    ): DriveResult<DriveFile> = repository.uploadFile(fileName, mimeType, content, config)
}

/**
 * Use case for uploading a file with progress tracking.
 */
class UploadFileWithProgressUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    operator fun invoke(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig = UploadConfig(),
    ): Flow<DriveResult<UploadProgress>> =
        repository.uploadFileWithProgress(fileName, mimeType, content, config)
}

/**
 * Use case for downloading a file from Google Drive.
 */
class DownloadFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(fileId: String): DriveResult<ByteArray> =
        repository.downloadFile(fileId)
}

/**
 * Use case for downloading a file with progress tracking.
 */
class DownloadFileWithProgressUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    operator fun invoke(fileId: String): Flow<DriveResult<DownloadProgress>> =
        repository.downloadFileWithProgress(fileId)
}

/**
 * Use case for deleting a file from Google Drive.
 */
class DeleteFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        fileId: String,
        permanent: Boolean = false,
    ): DriveResult<Unit> = repository.deleteFile(fileId, permanent)
}

/**
 * Use case for updating file metadata.
 */
class UpdateFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        fileId: String,
        name: String? = null,
        description: String? = null,
        starred: Boolean? = null,
    ): DriveResult<DriveFile> = repository.updateFile(fileId, name, description, starred)
}

/**
 * Use case for moving a file to a different folder.
 */
class MoveFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        fileId: String,
        newParentId: String,
    ): DriveResult<DriveFile> = repository.moveFile(fileId, newParentId)
}

/**
 * Use case for copying a file.
 */
class CopyFileUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        fileId: String,
        newName: String,
        parentFolderId: String? = null,
    ): DriveResult<DriveFile> = repository.copyFile(fileId, newName, parentFolderId)
}

// ============================================================
// Folder Operation Use Cases
// ============================================================

/**
 * Use case for creating a folder in Google Drive.
 */
class CreateFolderUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        name: String,
        parentFolderId: String? = null,
    ): DriveResult<DriveFolder> = repository.createFolder(name, parentFolderId)
}

/**
 * Use case for getting or creating an app-specific folder.
 */
class GetOrCreateAppFolderUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(folderName: String): DriveResult<DriveFolder> =
        repository.getOrCreateAppFolder(folderName)
}

// ============================================================
// Storage and Search Use Cases
// ============================================================

/**
 * Use case for getting storage quota information.
 */
class GetStorageQuotaUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(): DriveResult<DriveQuota> = repository.getStorageQuota()
}

/**
 * Use case for searching files.
 */
class SearchFilesUseCase(
    private val repository: GoogleDriveRepository,
) : UseCase {
    suspend operator fun invoke(
        searchTerm: String,
        mimeTypes: List<String> = emptyList(),
    ): DriveResult<List<DriveFile>> = repository.searchFiles(searchTerm, mimeTypes)
}

// ============================================================
// Composite Use Cases
// ============================================================

/**
 * Use case for uploading an image to Google Drive.
 * Convenience wrapper that handles MIME type detection.
 */
class UploadImageUseCase(
    private val uploadFileUseCase: UploadFileUseCase,
) : UseCase {
    suspend operator fun invoke(
        fileName: String,
        imageData: ByteArray,
        config: UploadConfig = UploadConfig(),
    ): DriveResult<DriveFile> {
        val mimeType = when {
            fileName.endsWith(".png", ignoreCase = true) -> DriveMimeTypes.IMAGE_PNG
            fileName.endsWith(".gif", ignoreCase = true) -> DriveMimeTypes.IMAGE_GIF
            fileName.endsWith(".webp", ignoreCase = true) -> DriveMimeTypes.IMAGE_WEBP
            fileName.endsWith(".heic", ignoreCase = true) -> DriveMimeTypes.IMAGE_HEIC
            else -> DriveMimeTypes.IMAGE_JPEG
        }
        return uploadFileUseCase(fileName, mimeType, imageData, config)
    }
}

/**
 * Use case for uploading a video to Google Drive.
 * Convenience wrapper that handles MIME type detection.
 */
class UploadVideoUseCase(
    private val uploadFileUseCase: UploadFileUseCase,
) : UseCase {
    suspend operator fun invoke(
        fileName: String,
        videoData: ByteArray,
        config: UploadConfig = UploadConfig(),
    ): DriveResult<DriveFile> {
        val mimeType = when {
            fileName.endsWith(".mov", ignoreCase = true) -> DriveMimeTypes.VIDEO_QUICKTIME
            fileName.endsWith(".avi", ignoreCase = true) -> DriveMimeTypes.VIDEO_AVI
            fileName.endsWith(".webm", ignoreCase = true) -> DriveMimeTypes.VIDEO_WEBM
            fileName.endsWith(".mkv", ignoreCase = true) -> DriveMimeTypes.VIDEO_MKV
            fileName.endsWith(".3gp", ignoreCase = true) -> DriveMimeTypes.VIDEO_3GP
            else -> DriveMimeTypes.VIDEO_MP4
        }
        return uploadFileUseCase(fileName, mimeType, videoData, config)
    }
}

/**
 * Use case for listing images in Google Drive.
 */
class ListImagesUseCase(
    private val listFilesUseCase: ListFilesUseCase,
) : UseCase {
    suspend operator fun invoke(
        parentFolderId: String? = null,
    ): DriveResult<List<DriveFile>> {
        val result = listFilesUseCase(
            DriveFileQuery(
                parentFolderId = parentFolderId,
                mimeTypes = listOf(
                    DriveMimeTypes.IMAGE_JPEG,
                    DriveMimeTypes.IMAGE_PNG,
                    DriveMimeTypes.IMAGE_GIF,
                    DriveMimeTypes.IMAGE_WEBP,
                    DriveMimeTypes.IMAGE_HEIC,
                )
            )
        )
        return result.map { it.files }
    }
}

/**
 * Use case for listing videos in Google Drive.
 */
class ListVideosUseCase(
    private val listFilesUseCase: ListFilesUseCase,
) : UseCase {
    suspend operator fun invoke(
        parentFolderId: String? = null,
    ): DriveResult<List<DriveFile>> {
        val result = listFilesUseCase(
            DriveFileQuery(
                parentFolderId = parentFolderId,
                mimeTypes = listOf(
                    DriveMimeTypes.VIDEO_MP4,
                    DriveMimeTypes.VIDEO_QUICKTIME,
                    DriveMimeTypes.VIDEO_AVI,
                    DriveMimeTypes.VIDEO_WEBM,
                    DriveMimeTypes.VIDEO_MKV,
                    DriveMimeTypes.VIDEO_3GP,
                )
            )
        )
        return result.map { it.files }
    }
}
