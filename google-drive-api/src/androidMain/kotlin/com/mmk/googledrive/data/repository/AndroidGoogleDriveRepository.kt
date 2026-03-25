package com.mmk.googledrive.data.repository

import android.content.Context
import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File as GoogleFile
import com.mmk.googledrive.core.DriveAuthProvider
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.data.mapper.toDomain
import com.mmk.googledrive.data.mapper.toQueryString
import com.mmk.googledrive.data.remote.DriveApiService
import com.mmk.googledrive.domain.model.*
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import java.io.ByteArrayOutputStream
import java.util.Collections

/**
 * Android implementation of GoogleDriveRepository.
 *
 * Uses:
 * - DriveAuthProvider for authentication (Credential Manager + AuthorizationClient)
 * - Google Drive SDK for file operations (with modern NetHttpTransport instead of deprecated AndroidHttp)
 * - DriveApiService (Ktor) for additional REST operations
 */
class AndroidGoogleDriveRepository(
    private val context: Context,
    private val authProvider: DriveAuthProvider,
    private val tokenStorage: TokenStorage,
    private val driveApiService: DriveApiService,
    private val applicationName: String = "GoogleDriveModule",
) : GoogleDriveRepository {

    // Lazy initialization of Drive service
    private var driveService: Drive? = null

    override val authState: Flow<AuthState>
        get() = authProvider.authState

    // ============================================================
    // Authentication Operations
    // ============================================================

    override suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser> {
        return authProvider.signIn(config).also { result ->
            if (result is DriveResult.Success) {
                // Initialize Drive service after successful sign-in
                initializeDriveService(config.scopes)
            }
        }
    }

    override suspend fun signOut(): DriveResult<Unit> {
        driveService = null
        return authProvider.signOut()
    }

    override suspend fun isAuthenticated(): Boolean {
        return authProvider.isAuthenticated()
    }

    override suspend fun restorePreviousSignIn(): DriveResult<DriveUser> {
        return authProvider.restorePreviousSignIn().also { result ->
            if (result is DriveResult.Success) {
                val tokens = tokenStorage.getTokens()
                tokens?.scope?.split(" ")?.let { scopes ->
                    initializeDriveService(scopes)
                }
            }
        }
    }

    override suspend fun refreshToken(): DriveResult<DriveAuthTokens> {
        return authProvider.refreshToken()
    }

    // ============================================================
    // File Operations
    // ============================================================

    override suspend fun listFiles(query: DriveFileQuery): DriveResult<DriveFileListResult> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val request = service.files().list()
                    .setPageSize(query.pageSize)
                    .setFields("nextPageToken, files(id, name, mimeType, size, createdTime, modifiedTime, " +
                            "webViewLink, webContentLink, thumbnailLink, parents, description, starred, trashed)")

                // Apply query filters
                val queryString = query.toQueryString()
                if (queryString.isNotEmpty()) {
                    request.setQ(queryString)
                }

                query.pageToken?.let { request.setPageToken(it) }
                request.setOrderBy(query.orderBy.value)

                val result = request.execute()

                val files = result.files?.map { it.toDriveFile() } ?: emptyList()

                DriveResult.Success(
                    DriveFileListResult(
                        files = files,
                        nextPageToken = result.nextPageToken,
                    )
                )
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override suspend fun getFile(fileId: String): DriveResult<DriveFile> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val file = service.files().get(fileId)
                    .setFields("id, name, mimeType, size, createdTime, modifiedTime, " +
                            "webViewLink, webContentLink, thumbnailLink, parents, description, starred, trashed")
                    .execute()

                DriveResult.Success(file.toDriveFile())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override suspend fun uploadFile(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig
    ): DriveResult<DriveFile> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val fileMetadata = GoogleFile().apply {
                    name = fileName
                    this.mimeType = config.mimeType ?: mimeType
                    config.description?.let { description = it }
                    config.parentFolderId?.let { parents = listOf(it) }
                    starred = config.starred
                }

                val mediaContent = ByteArrayContent(mimeType, content)

                val file = service.files().create(fileMetadata, mediaContent)
                    .setFields("id, name, mimeType, size, createdTime, modifiedTime, " +
                            "webViewLink, webContentLink, thumbnailLink, parents, description, starred, trashed")
                    .execute()

                DriveResult.Success(file.toDriveFile())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override fun uploadFileWithProgress(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig
    ): Flow<DriveResult<UploadProgress>> = flow {
        // For simplicity, emit progress updates
        // In production, you'd use resumable upload with progress callbacks

        val totalSize = content.size.toLong()
        var uploadedBytes = 0L
        val chunkSize = 256 * 1024 // 256KB chunks

        // Simulate progress for the simple upload
        emit(DriveResult.Success(
            UploadProgress(
                bytesUploaded = 0,
                totalBytes = totalSize,
                fileName = fileName
            )
        ))

        val result = uploadFile(fileName, mimeType, content, config)

        when (result) {
            is DriveResult.Success -> {
                emit(DriveResult.Success(
                    UploadProgress(
                        bytesUploaded = totalSize,
                        totalBytes = totalSize,
                        fileName = fileName
                    )
                ))
            }
            is DriveResult.Failure -> {
                emit(result)
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun downloadFile(fileId: String): DriveResult<ByteArray> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val outputStream = ByteArrayOutputStream()
                service.files().get(fileId)
                    .executeMediaAndDownloadTo(outputStream)

                DriveResult.Success(outputStream.toByteArray())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override fun downloadFileWithProgress(fileId: String): Flow<DriveResult<DownloadProgress>> = flow {
        try {
            // First get file metadata for size
            val fileResult = getFile(fileId)
            if (fileResult is DriveResult.Failure) {
                emit(fileResult)
                return@flow
            }

            val file = (fileResult as DriveResult.Success).data
            val totalSize = file.size ?: 0L

            emit(DriveResult.Success(
                DownloadProgress(
                    bytesDownloaded = 0,
                    totalBytes = totalSize,
                    fileName = file.name
                )
            ))

            val result = downloadFile(fileId)

            when (result) {
                is DriveResult.Success -> {
                    emit(DriveResult.Success(
                        DownloadProgress(
                            bytesDownloaded = result.data.size.toLong(),
                            totalBytes = totalSize,
                            fileName = file.name
                        )
                    ))
                }
                is DriveResult.Failure -> {
                    emit(DriveError.DOWNLOAD_FAILED.toFailure(result.message, result.cause))
                }
            }
        } catch (e: Exception) {
            emit(DriveError.DOWNLOAD_FAILED.toFailure(e.message ?: "Download failed", e))
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun deleteFile(fileId: String, permanent: Boolean): DriveResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                if (permanent) {
                    service.files().delete(fileId).execute()
                } else {
                    // Move to trash
                    val file = GoogleFile().apply { trashed = true }
                    service.files().update(fileId, file).execute()
                }

                DriveResult.Success(Unit)
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override suspend fun updateFile(
        fileId: String,
        name: String?,
        description: String?,
        starred: Boolean?
    ): DriveResult<DriveFile> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val file = GoogleFile().apply {
                    name?.let { this.name = it }
                    description?.let { this.description = it }
                    starred?.let { this.starred = it }
                }

                val updated = service.files().update(fileId, file)
                    .setFields("id, name, mimeType, size, createdTime, modifiedTime, " +
                            "webViewLink, webContentLink, thumbnailLink, parents, description, starred, trashed")
                    .execute()

                DriveResult.Success(updated.toDriveFile())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override suspend fun moveFile(fileId: String, newParentId: String): DriveResult<DriveFile> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                // Get current parents
                val file = service.files().get(fileId)
                    .setFields("parents")
                    .execute()

                val previousParents = file.parents?.joinToString(",") ?: ""

                val updated = service.files().update(fileId, null)
                    .setAddParents(newParentId)
                    .setRemoveParents(previousParents)
                    .setFields("id, name, mimeType, size, createdTime, modifiedTime, " +
                            "webViewLink, webContentLink, thumbnailLink, parents, description, starred, trashed")
                    .execute()

                DriveResult.Success(updated.toDriveFile())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override suspend fun copyFile(
        fileId: String,
        newName: String,
        parentFolderId: String?
    ): DriveResult<DriveFile> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val copyMetadata = GoogleFile().apply {
                    name = newName
                    parentFolderId?.let { parents = listOf(it) }
                }

                val copied = service.files().copy(fileId, copyMetadata)
                    .setFields("id, name, mimeType, size, createdTime, modifiedTime, " +
                            "webViewLink, webContentLink, thumbnailLink, parents, description, starred, trashed")
                    .execute()

                DriveResult.Success(copied.toDriveFile())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    // ============================================================
    // Folder Operations
    // ============================================================

    override suspend fun createFolder(name: String, parentFolderId: String?): DriveResult<DriveFolder> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val folderMetadata = GoogleFile().apply {
                    this.name = name
                    mimeType = DriveMimeTypes.FOLDER
                    parentFolderId?.let { parents = listOf(it) }
                }

                val folder = service.files().create(folderMetadata)
                    .setFields("id, name, createdTime, modifiedTime, parents")
                    .execute()

                DriveResult.Success(folder.toDriveFolder())
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    override suspend fun getOrCreateAppFolder(folderName: String): DriveResult<DriveFolder> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                // Search for existing folder
                val query = "mimeType='${DriveMimeTypes.FOLDER}' and name='$folderName' and trashed=false"
                val result = service.files().list()
                    .setQ(query)
                    .setFields("files(id, name, createdTime, modifiedTime, parents)")
                    .execute()

                val existingFolder = result.files?.firstOrNull()

                if (existingFolder != null) {
                    DriveResult.Success(existingFolder.toDriveFolder())
                } else {
                    // Create new folder
                    createFolder(folderName)
                }
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    // ============================================================
    // Storage Information
    // ============================================================

    override suspend fun getStorageQuota(): DriveResult<DriveQuota> {
        return withContext(Dispatchers.IO) {
            try {
                val service = getOrCreateDriveService()
                    ?: return@withContext DriveError.NOT_AUTHENTICATED.toFailure("Not authenticated")

                val about = service.about().get()
                    .setFields("storageQuota")
                    .execute()

                val quota = about.storageQuota

                DriveResult.Success(
                    DriveQuota(
                        limit = quota?.limit,
                        usage = quota?.usage ?: 0L,
                        usageInDrive = quota?.usageInDrive ?: 0L,
                        usageInTrash = quota?.usageInDriveTrash ?: 0L,
                    )
                )
            } catch (e: Exception) {
                handleException(e)
            }
        }
    }

    // ============================================================
    // Search Operations
    // ============================================================

    override suspend fun searchFiles(
        searchTerm: String,
        mimeTypes: List<String>
    ): DriveResult<List<DriveFile>> {
        val query = DriveFileQuery(
            searchTerm = searchTerm,
            mimeTypes = mimeTypes,
        )

        return listFiles(query).map { it.files }
    }

    // ============================================================
    // Helper Methods
    // ============================================================

    /**
     * Initialize Drive service with credentials.
     * Uses access token directly with HttpRequestInitializer instead of GoogleAccountCredential.
     * This is required because AuthorizationClient returns access tokens, not account credentials.
     */
    private suspend fun initializeDriveService(scopes: List<String>) {
        withContext(Dispatchers.IO) {
            try {
                val tokens = tokenStorage.getTokens()
                    ?: return@withContext

                // Create a request initializer that adds the access token to each request
                val requestInitializer = com.google.api.client.http.HttpRequestInitializer { request ->
                    request.headers.authorization = "Bearer ${tokens.accessToken}"
                }

                // Build Drive service using access token authentication
                driveService = Drive.Builder(
                    NetHttpTransport(),
                    GsonFactory.getDefaultInstance(),
                    requestInitializer
                )
                    .setApplicationName(applicationName)
                    .build()
            } catch (e: Exception) {
                // Log error but don't crash
                e.printStackTrace()
            }
        }
    }

    private suspend fun getOrCreateDriveService(): Drive? {
        if (driveService != null) return driveService

        val tokens = tokenStorage.getTokens() ?: return null
        initializeDriveService(tokens.scope.split(" "))

        return driveService
    }

    private fun <T> handleException(e: Exception): DriveResult<T> {
        return when {
            e.message?.contains("401") == true ->
                DriveError.NOT_AUTHENTICATED.toFailure("Session expired", e)
            e.message?.contains("403") == true ->
                DriveError.PERMISSION_DENIED.toFailure("Permission denied", e)
            e.message?.contains("404") == true ->
                DriveError.FILE_NOT_FOUND.toFailure("File not found", e)
            e.message?.contains("429") == true ->
                DriveError.RATE_LIMITED.toFailure("Rate limit exceeded", e)
            else ->
                DriveError.UNKNOWN.toFailure(e.message ?: "Unknown error", e)
        }
    }

    /**
     * Extension function to convert Google Drive File to domain DriveFile.
     */
    private fun GoogleFile.toDriveFile(): DriveFile = DriveFile(
        id = id,
        name = name ?: "",
        mimeType = mimeType ?: "",
        size = getSize(),
        createdTime = createdTime?.let {
            try { Instant.fromEpochMilliseconds(it.value) } catch (e: Exception) { null }
        },
        modifiedTime = modifiedTime?.let {
            try { Instant.fromEpochMilliseconds(it.value) } catch (e: Exception) { null }
        },
        webViewLink = webViewLink,
        webContentLink = webContentLink,
        thumbnailLink = thumbnailLink,
        parents = parents ?: emptyList(),
        description = description,
        starred = starred ?: false,
        trashed = trashed ?: false,
    )

    /**
     * Extension function to convert Google Drive File to domain DriveFolder.
     */
    private fun GoogleFile.toDriveFolder(): DriveFolder = DriveFolder(
        id = id,
        name = name ?: "",
        createdTime = createdTime?.let {
            try { Instant.fromEpochMilliseconds(it.value) } catch (e: Exception) { null }
        },
        modifiedTime = modifiedTime?.let {
            try { Instant.fromEpochMilliseconds(it.value) } catch (e: Exception) { null }
        },
        parents = parents ?: emptyList(),
    )
}