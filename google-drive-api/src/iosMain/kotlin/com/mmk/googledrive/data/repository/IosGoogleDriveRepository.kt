package com.mmk.googledrive.data.repository

import com.mmk.googledrive.core.DriveAuthProvider
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.data.mapper.*
import com.mmk.googledrive.data.remote.DriveApiService
import com.mmk.googledrive.domain.model.*
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import kotlinx.coroutines.flow.Flow

/**
 * iOS implementation of GoogleDriveRepository.
 * 
 * Uses Ktor-based DriveApiService for all REST API calls.
 * This provides a consistent API across iOS, Desktop, and Web platforms.
 */
class IosGoogleDriveRepository(
    private val authProvider: DriveAuthProvider,
    private val tokenStorage: TokenStorage,
    private val driveApiService: DriveApiService,
) : GoogleDriveRepository {
    
    override val authState: Flow<AuthState>
        get() = authProvider.authState
    
    // ============================================================
    // Authentication Operations
    // ============================================================
    
    override suspend fun signIn(config: DriveAuthConfig): DriveResult<DriveUser> {
        return authProvider.signIn(config)
    }
    
    override suspend fun signOut(): DriveResult<Unit> {
        return authProvider.signOut()
    }
    
    override suspend fun isAuthenticated(): Boolean {
        return authProvider.isAuthenticated()
    }
    
    override suspend fun restorePreviousSignIn(): DriveResult<DriveUser> {
        return authProvider.restorePreviousSignIn()
    }
    
    override suspend fun refreshToken(): DriveResult<DriveAuthTokens> {
        return authProvider.refreshToken()
    }
    
    // ============================================================
    // File Operations
    // ============================================================
    
    override suspend fun listFiles(query: DriveFileQuery): DriveResult<DriveFileListResult> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        val queryString = query.toQueryString()
        
        return driveApiService.listFiles(
            accessToken = accessToken,
            query = queryString.takeIf { it.isNotEmpty() },
            pageToken = query.pageToken,
            pageSize = query.pageSize,
            orderBy = query.orderBy.value,
        ).map { it.toDomain() }
    }
    
    override suspend fun getFile(fileId: String): DriveResult<DriveFile> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        return driveApiService.getFile(accessToken, fileId).map { it.toDomain() }
    }
    
    override suspend fun uploadFile(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig
    ): DriveResult<DriveFile> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        return driveApiService.uploadSimple(
            accessToken = accessToken,
            fileName = fileName,
            mimeType = mimeType,
            content = content,
            parentFolderId = config.parentFolderId,
            description = config.description,
        ).map { it.toDomain() }
    }
    
    override fun uploadFileWithProgress(
        fileName: String,
        mimeType: String,
        content: ByteArray,
        config: UploadConfig
    ): Flow<DriveResult<UploadProgress>> {
        // For iOS, we use a simpler approach since the full resumable upload
        // would require more complex handling
        return kotlinx.coroutines.flow.flow {
            val totalSize = content.size.toLong()
            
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
                    emit(DriveError.UPLOAD_FAILED.toFailure(result.message, result.cause))
                }
            }
        }
    }
    
    override suspend fun downloadFile(fileId: String): DriveResult<ByteArray> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        return driveApiService.downloadFile(accessToken, fileId)
    }
    
    override fun downloadFileWithProgress(fileId: String): Flow<DriveResult<DownloadProgress>> {
        return kotlinx.coroutines.flow.flow {
            val tokenResult = authProvider.getAccessToken()
            if (tokenResult is DriveResult.Failure) {
                emit(DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message))
                return@flow
            }
            
            val accessToken = (tokenResult as DriveResult.Success).data
            
            driveApiService.downloadFileWithProgress(accessToken, fileId).collect { result ->
                emit(result)
            }
        }
    }
    
    override suspend fun deleteFile(fileId: String, permanent: Boolean): DriveResult<Unit> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        return if (permanent) {
            driveApiService.deleteFile(accessToken, fileId)
        } else {
            driveApiService.trashFile(accessToken, fileId).map { }
        }
    }
    
    override suspend fun updateFile(
        fileId: String,
        name: String?,
        description: String?,
        starred: Boolean?
    ): DriveResult<DriveFile> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        val metadata = com.mmk.googledrive.data.dto.DriveFileMetadataDto(
            name = name,
            description = description,
            starred = starred,
        )
        
        return driveApiService.updateFile(accessToken, fileId, metadata).map { it.toDomain() }
    }
    
    override suspend fun moveFile(fileId: String, newParentId: String): DriveResult<DriveFile> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        // First get current parents
        val fileResult = getFile(fileId)
        if (fileResult is DriveResult.Failure) {
            return fileResult
        }
        
        val currentParents = (fileResult as DriveResult.Success).data.parents
        
        return driveApiService.moveFile(accessToken, fileId, currentParents, newParentId)
            .map { it.toDomain() }
    }
    
    override suspend fun copyFile(
        fileId: String,
        newName: String,
        parentFolderId: String?
    ): DriveResult<DriveFile> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        val copyRequest = com.mmk.googledrive.data.dto.DriveCopyRequestDto(
            name = newName,
            parents = parentFolderId?.let { listOf(it) },
        )
        
        return driveApiService.copyFile(accessToken, fileId, copyRequest).map { it.toDomain() }
    }
    
    // ============================================================
    // Folder Operations
    // ============================================================
    
    override suspend fun createFolder(name: String, parentFolderId: String?): DriveResult<DriveFolder> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        return driveApiService.createFolder(accessToken, name, parentFolderId)
            .map { it.toDriveFolder() }
    }
    
    override suspend fun getOrCreateAppFolder(folderName: String): DriveResult<DriveFolder> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        // Search for existing folder
        val query = "mimeType='${DriveMimeTypes.FOLDER}' and name='$folderName' and trashed=false"
        val listResult = driveApiService.listFiles(accessToken, query, pageSize = 1)
        
        return when (listResult) {
            is DriveResult.Success -> {
                val existingFolder = listResult.data.files.firstOrNull()
                if (existingFolder != null) {
                    DriveResult.Success(existingFolder.toDriveFolder())
                } else {
                    createFolder(folderName)
                }
            }
            is DriveResult.Failure -> {
                listResult
            }
        }
    }
    
    // ============================================================
    // Storage Information
    // ============================================================
    
    override suspend fun getStorageQuota(): DriveResult<DriveQuota> {
        val tokenResult = authProvider.getAccessToken()
        if (tokenResult is DriveResult.Failure) {
            return DriveError.NOT_AUTHENTICATED.toFailure(tokenResult.message)
        }
        
        val accessToken = (tokenResult as DriveResult.Success).data
        
        return driveApiService.getAbout(accessToken).map { about ->
            about.storageQuota?.toDomain() ?: DriveQuota(
                limit = null,
                usage = 0L,
                usageInDrive = 0L,
                usageInTrash = 0L,
            )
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
}
