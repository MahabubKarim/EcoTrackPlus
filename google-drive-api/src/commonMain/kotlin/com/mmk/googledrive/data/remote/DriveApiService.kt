package com.mmk.googledrive.data.remote

import com.mmk.googledrive.data.dto.*
import com.mmk.googledrive.data.mapper.*
import com.mmk.googledrive.domain.model.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Ktor-based implementation of Google Drive API service.
 * Uses REST API v3 for all file operations.
 * 
 * This service is platform-agnostic and can be used on all KMP targets
 * where Ktor client is available.
 */
class DriveApiService(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val BASE_URL = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3"
        private const val OAUTH_URL = "https://oauth2.googleapis.com"
        
        // Default fields to request for file metadata
        private const val FILE_FIELDS = "id,name,mimeType,size,createdTime,modifiedTime," +
            "webViewLink,webContentLink,thumbnailLink,parents,description,starred,trashed"
        
        private const val LIST_FIELDS = "nextPageToken,files($FILE_FIELDS)"
    }
    
    /**
     * List files with optional query parameters.
     */
    suspend fun listFiles(
        accessToken: String,
        query: String? = null,
        pageToken: String? = null,
        pageSize: Int = 100,
        orderBy: String? = null,
    ): DriveResult<DriveFileListDto> = safeApiCall {
        httpClient.get("$BASE_URL/files") {
            bearerAuth(accessToken)
            parameter("fields", LIST_FIELDS)
            parameter("pageSize", pageSize)
            query?.let { parameter("q", it) }
            pageToken?.let { parameter("pageToken", it) }
            orderBy?.let { parameter("orderBy", it) }
        }
    }
    
    /**
     * Get metadata for a specific file.
     */
    suspend fun getFile(
        accessToken: String,
        fileId: String,
    ): DriveResult<DriveFileDto> = safeApiCall {
        httpClient.get("$BASE_URL/files/$fileId") {
            bearerAuth(accessToken)
            parameter("fields", FILE_FIELDS)
        }
    }
    
    /**
     * Create file metadata (first step of resumable upload).
     */
    suspend fun createFileMetadata(
        accessToken: String,
        metadata: DriveFileMetadataDto,
    ): DriveResult<DriveFileDto> = safeApiCall {
        httpClient.post("$BASE_URL/files") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            parameter("fields", FILE_FIELDS)
            setBody(metadata)
        }
    }
    
    /**
     * Simple upload for small files (< 5MB).
     */
    suspend fun uploadSimple(
        accessToken: String,
        fileName: String,
        mimeType: String,
        content: ByteArray,
        parentFolderId: String? = null,
        description: String? = null,
    ): DriveResult<DriveFileDto> = safeApiCall {
        val metadata = DriveFileMetadataDto(
            name = fileName,
            mimeType = mimeType,
            parents = parentFolderId?.let { listOf(it) },
            description = description,
        )
        
        httpClient.post("$UPLOAD_URL/files") {
            bearerAuth(accessToken)
            parameter("uploadType", "multipart")
            parameter("fields", FILE_FIELDS)
            
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            "metadata",
                            kotlinx.serialization.json.Json.encodeToString(
                                DriveFileMetadataDto.serializer(),
                                metadata
                            ),
                            Headers.build {
                                append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                            }
                        )
                        append(
                            "file",
                            content,
                            Headers.build {
                                append(HttpHeaders.ContentType, mimeType)
                                append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                            }
                        )
                    }
                )
            )
        }
    }
    
    /**
     * Initiate resumable upload for large files.
     * Returns the upload URI.
     */
    suspend fun initiateResumableUpload(
        accessToken: String,
        metadata: DriveFileMetadataDto,
        contentLength: Long,
        mimeType: String,
    ): DriveResult<String> = try {
        val response = httpClient.post("$UPLOAD_URL/files") {
            bearerAuth(accessToken)
            parameter("uploadType", "resumable")
            contentType(ContentType.Application.Json)
            header("X-Upload-Content-Type", mimeType)
            header("X-Upload-Content-Length", contentLength)
            setBody(metadata)
        }
        
        if (response.status.isSuccess()) {
            val uploadUri = response.headers["Location"]
            if (uploadUri != null) {
                DriveResult.Success(uploadUri)
            } else {
                DriveError.UPLOAD_FAILED.toFailure("No upload URI returned")
            }
        } else {
            handleErrorResponse(response)
        }
    } catch (e: Exception) {
        DriveError.NETWORK_ERROR.toFailure(e.message ?: "Network error", e)
    }
    
    /**
     * Upload a chunk for resumable upload.
     */
    suspend fun uploadChunk(
        uploadUri: String,
        content: ByteArray,
        offset: Long,
        totalSize: Long,
        mimeType: String,
    ): DriveResult<DriveFileDto?> = try {
        val endByte = offset + content.size - 1
        
        val response = httpClient.put(uploadUri) {
            contentType(ContentType.parse(mimeType))
            header("Content-Range", "bytes $offset-$endByte/$totalSize")
            setBody(content)
        }
        
        when (response.status.value) {
            200, 201 -> DriveResult.Success(response.body<DriveFileDto>())
            308 -> DriveResult.Success(null) // More chunks needed
            else -> handleErrorResponse(response)
        }
    } catch (e: Exception) {
        DriveError.UPLOAD_FAILED.toFailure(e.message ?: "Upload error", e)
    }
    
    /**
     * Download file content.
     */
    suspend fun downloadFile(
        accessToken: String,
        fileId: String,
    ): DriveResult<ByteArray> = try {
        val response = httpClient.get("$BASE_URL/files/$fileId") {
            bearerAuth(accessToken)
            parameter("alt", "media")
        }
        
        if (response.status.isSuccess()) {
            DriveResult.Success(response.body<ByteArray>())
        } else {
            handleErrorResponse(response)
        }
    } catch (e: Exception) {
        DriveError.DOWNLOAD_FAILED.toFailure(e.message ?: "Download error", e)
    }
    
    /**
     * Download file with progress tracking.
     */
    fun downloadFileWithProgress(
        accessToken: String,
        fileId: String,
    ): Flow<DriveResult<DownloadProgress>> = flow {
        try {
            // First get file size
            val fileResult = getFile(accessToken, fileId)
            val file = when (fileResult) {
                is DriveResult.Success -> fileResult.data
                is DriveResult.Failure -> {
                    emit(fileResult)
                    return@flow
                }
            }
            
            val totalSize = file.size?.toLongOrNull() ?: 0L
            
            httpClient.prepareGet("$BASE_URL/files/$fileId") {
                bearerAuth(accessToken)
                parameter("alt", "media")
            }.execute { response ->
                if (!response.status.isSuccess()) {
                    emit(handleErrorResponse<DownloadProgress>(response))
                    return@execute
                }
                
                val channel = response.bodyAsChannel()
                var downloaded = 0L
                val buffer = ByteArray(8192)
                
                while (!channel.isClosedForRead) {
                    val bytes = channel.readAvailable(buffer)
                    if (bytes > 0) {
                        downloaded += bytes
                        emit(
                            DriveResult.Success(
                                DownloadProgress(
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalSize,
                                    fileName = file.name
                                )
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            emit(DriveError.DOWNLOAD_FAILED.toFailure(e.message ?: "Download error", e))
        }
    }
    
    /**
     * Delete a file (move to trash).
     */
    suspend fun trashFile(
        accessToken: String,
        fileId: String,
    ): DriveResult<DriveFileDto> = safeApiCall {
        httpClient.patch("$BASE_URL/files/$fileId") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            parameter("fields", FILE_FIELDS)
            setBody(mapOf("trashed" to true))
        }
    }
    
    /**
     * Permanently delete a file.
     */
    suspend fun deleteFile(
        accessToken: String,
        fileId: String,
    ): DriveResult<Unit> = try {
        val response = httpClient.delete("$BASE_URL/files/$fileId") {
            bearerAuth(accessToken)
        }
        
        if (response.status.isSuccess() || response.status == HttpStatusCode.NoContent) {
            DriveResult.Success(Unit)
        } else {
            handleErrorResponse(response)
        }
    } catch (e: Exception) {
        DriveError.DELETE_FAILED.toFailure(e.message ?: "Delete error", e)
    }
    
    /**
     * Update file metadata.
     */
    suspend fun updateFile(
        accessToken: String,
        fileId: String,
        metadata: DriveFileMetadataDto,
    ): DriveResult<DriveFileDto> = safeApiCall {
        httpClient.patch("$BASE_URL/files/$fileId") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            parameter("fields", FILE_FIELDS)
            setBody(metadata)
        }
    }
    
    /**
     * Move a file to a different parent.
     */
    suspend fun moveFile(
        accessToken: String,
        fileId: String,
        currentParents: List<String>,
        newParentId: String,
    ): DriveResult<DriveFileDto> = safeApiCall {
        httpClient.patch("$BASE_URL/files/$fileId") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            parameter("fields", FILE_FIELDS)
            parameter("addParents", newParentId)
            if (currentParents.isNotEmpty()) {
                parameter("removeParents", currentParents.joinToString(","))
            }
        }
    }
    
    /**
     * Copy a file.
     */
    suspend fun copyFile(
        accessToken: String,
        fileId: String,
        copyRequest: DriveCopyRequestDto,
    ): DriveResult<DriveFileDto> = safeApiCall {
        httpClient.post("$BASE_URL/files/$fileId/copy") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            parameter("fields", FILE_FIELDS)
            setBody(copyRequest)
        }
    }
    
    /**
     * Create a folder.
     */
    suspend fun createFolder(
        accessToken: String,
        name: String,
        parentFolderId: String? = null,
    ): DriveResult<DriveFileDto> = safeApiCall {
        val metadata = DriveFileMetadataDto(
            name = name,
            mimeType = DriveMimeTypes.FOLDER,
            parents = parentFolderId?.let { listOf(it) },
        )
        
        httpClient.post("$BASE_URL/files") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            parameter("fields", FILE_FIELDS)
            setBody(metadata)
        }
    }
    
    /**
     * Get storage quota information.
     */
    suspend fun getAbout(
        accessToken: String,
    ): DriveResult<DriveAboutDto> = safeApiCall {
        httpClient.get("$BASE_URL/about") {
            bearerAuth(accessToken)
            parameter("fields", "user,storageQuota")
        }
    }
    
    /**
     * Refresh OAuth token.
     */
    suspend fun refreshToken(
        clientId: String,
        clientSecret: String?,
        refreshToken: String,
    ): DriveResult<OAuthTokenResponseDto> = safeApiCall {
        httpClient.post("$OAUTH_URL/token") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(
                FormDataContent(
                    Parameters.build {
                        append("client_id", clientId)
                        clientSecret?.let { append("client_secret", it) }
                        append("refresh_token", refreshToken)
                        append("grant_type", "refresh_token")
                    }
                )
            )
        }
    }
    
    // ============================================================
    // Helper Methods
    // ============================================================
    
    private suspend inline fun <reified T> safeApiCall(
        crossinline call: suspend () -> HttpResponse,
    ): DriveResult<T> = try {
        val response = call()
        if (response.status.isSuccess()) {
            DriveResult.Success(response.body<T>())
        } else {
            handleErrorResponse(response)
        }
    } catch (e: Exception) {
        DriveError.NETWORK_ERROR.toFailure(e.message ?: "Network error", e)
    }
    
    private suspend fun <T> handleErrorResponse(response: HttpResponse): DriveResult<T> {
        val errorBody = try {
            response.body<GoogleApiErrorDto>()
        } catch (e: Exception) {
            null
        }
        
        val error = errorBody?.error?.toDriveError() 
            ?: response.status.value.toHttpDriveError()
        val message = errorBody?.error?.message 
            ?: "HTTP ${response.status.value}: ${response.status.description}"
        
        return DriveResult.Failure(error, message, null)
    }
}
