package com.mmk.googledrive.data.mapper

import com.mmk.googledrive.data.dto.*
import com.mmk.googledrive.domain.model.*
import kotlinx.datetime.Instant
import kotlin.time.ExperimentalTime

/**
 * Mappers for converting DTOs to domain models.
 * Follows the Single Responsibility Principle - mapping logic is isolated here.
 */

/**
 * Convert DriveFileDto to domain DriveFile.
 */
fun DriveFileDto.toDomain(): DriveFile = DriveFile(
    id = id,
    name = name,
    mimeType = mimeType,
    size = size?.toLongOrNull(),
    createdTime = createdTime?.toInstantOrNull(),
    modifiedTime = modifiedTime?.toInstantOrNull(),
    webViewLink = webViewLink,
    webContentLink = webContentLink,
    thumbnailLink = thumbnailLink,
    parents = parents ?: emptyList(),
    description = description,
    starred = starred ?: false,
    trashed = trashed ?: false,
)

/**
 * Convert DriveFileDto to domain DriveFolder (for folder MIME type).
 */
fun DriveFileDto.toDriveFolder(): DriveFolder = DriveFolder(
    id = id,
    name = name,
    createdTime = createdTime?.toInstantOrNull(),
    modifiedTime = modifiedTime?.toInstantOrNull(),
    parents = parents ?: emptyList(),
)

/**
 * Convert DriveFileListDto to domain DriveFileListResult.
 */
fun DriveFileListDto.toDomain(): DriveFileListResult = DriveFileListResult(
    files = files.map { it.toDomain() },
    nextPageToken = nextPageToken,
)

/**
 * Convert DriveUserDto to domain DriveUser.
 */
fun DriveUserDto.toDomain(): DriveUser = DriveUser(
    id = permissionId ?: "",
    email = emailAddress ?: "",
    displayName = displayName,
    photoUrl = photoLink,
)

/**
 * Convert StorageQuotaDto to domain DriveQuota.
 */
fun StorageQuotaDto.toDomain(): DriveQuota = DriveQuota(
    limit = limit?.toLongOrNull(),
    usage = usage?.toLongOrNull() ?: 0L,
    usageInDrive = usageInDrive?.toLongOrNull() ?: 0L,
    usageInTrash = usageInDriveTrash?.toLongOrNull() ?: 0L,
)

/**
 * Convert OAuthTokenResponseDto to domain DriveAuthTokens.
 */
fun OAuthTokenResponseDto.toDomain(): DriveAuthTokens = DriveAuthTokens(
    accessToken = accessToken,
    refreshToken = refreshToken,
    expiresInSeconds = expiresIn,
    tokenType = tokenType ?: "Bearer",
    scope = scope ?: "",
)

/**
 * Convert domain UploadConfig to DriveFileMetadataDto.
 */
fun UploadConfig.toMetadataDto(fileName: String, mimeType: String): DriveFileMetadataDto =
    DriveFileMetadataDto(
        name = fileName,
        mimeType = mimeType,
        description = description,
        parents = parentFolderId?.let { listOf(it) },
        starred = starred,
    )

/**
 * Convert domain DriveFileQuery to Google Drive API query string.
 */
fun DriveFileQuery.toQueryString(): String {
    val conditions = mutableListOf<String>()
    
    // Parent folder filter
    parentFolderId?.let {
        conditions.add("'$it' in parents")
    }
    
    // MIME type filter
    if (mimeTypes.isNotEmpty()) {
        val mimeConditions = mimeTypes.joinToString(" or ") { "mimeType='$it'" }
        conditions.add("($mimeConditions)")
    }
    
    // Trash filter
    if (!includeTrash) {
        conditions.add("trashed=false")
    }
    
    // Search term filter
    searchTerm?.let {
        conditions.add("name contains '$it'")
    }
    
    return conditions.joinToString(" and ")
}

/**
 * Parse ISO 8601 date string to Instant.
 */
@OptIn(ExperimentalTime::class)
private fun String.toInstantOrNull(): Instant? = try {
    Instant.parse(this)
} catch (e: Exception) {
    null
}

/**
 * Map Google API error code to domain DriveError.
 */
fun ErrorDetailDto.toDriveError(): DriveError = when (code) {
    401 -> DriveError.NOT_AUTHENTICATED
    403 -> {
        when (errors?.firstOrNull()?.reason) {
            "userRateLimitExceeded", "rateLimitExceeded" -> DriveError.RATE_LIMITED
            "quotaExceeded" -> DriveError.QUOTA_EXCEEDED
            "insufficientFilePermissions" -> DriveError.INSUFFICIENT_PERMISSIONS
            else -> DriveError.PERMISSION_DENIED
        }
    }
    404 -> DriveError.FILE_NOT_FOUND
    408 -> DriveError.TIMEOUT
    429 -> DriveError.RATE_LIMITED
    500, 502, 503, 504 -> DriveError.NETWORK_ERROR
    else -> DriveError.UNKNOWN
}

/**
 * Map HTTP status code to domain DriveError.
 */
fun Int.toHttpDriveError(): DriveError = when (this) {
    401 -> DriveError.NOT_AUTHENTICATED
    403 -> DriveError.PERMISSION_DENIED
    404 -> DriveError.FILE_NOT_FOUND
    408 -> DriveError.TIMEOUT
    429 -> DriveError.RATE_LIMITED
    in 500..599 -> DriveError.NETWORK_ERROR
    else -> DriveError.UNKNOWN
}

/**
 * Extension to check if a file is a folder.
 */
val DriveFileDto.isFolder: Boolean
    get() = mimeType == DriveMimeTypes.FOLDER

/**
 * Extension to check if a file is an image.
 */
val DriveFileDto.isImage: Boolean
    get() = DriveMimeTypes.isImage(mimeType)

/**
 * Extension to check if a file is a video.
 */
val DriveFileDto.isVideo: Boolean
    get() = DriveMimeTypes.isVideo(mimeType)
