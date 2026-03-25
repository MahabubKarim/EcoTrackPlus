package com.mmk.googledrive.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * Represents a file stored in Google Drive.
 * Platform-agnostic model used across all targets.
 */
@Serializable
data class DriveFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val size: Long? = null,
    val createdTime: Instant? = null,
    val modifiedTime: Instant? = null,
    val webViewLink: String? = null,
    val webContentLink: String? = null,
    val thumbnailLink: String? = null,
    val parents: List<String> = emptyList(),
    val description: String? = null,
    val starred: Boolean = false,
    val trashed: Boolean = false,
)

/**
 * Represents a folder in Google Drive.
 */
@Serializable
data class DriveFolder(
    val id: String,
    val name: String,
    val createdTime: Instant? = null,
    val modifiedTime: Instant? = null,
    val parents: List<String> = emptyList(),
)

/**
 * Represents the upload progress of a file.
 */
@Serializable
data class UploadProgress(
    val bytesUploaded: Long,
    val totalBytes: Long,
    val fileName: String,
) {
    val percentage: Float
        get() = if (totalBytes > 0) (bytesUploaded.toFloat() / totalBytes) * 100f else 0f
    
    val isComplete: Boolean
        get() = bytesUploaded >= totalBytes
}

/**
 * Represents the download progress of a file.
 */
@Serializable
data class DownloadProgress(
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val fileName: String,
) {
    val percentage: Float
        get() = if (totalBytes > 0) (bytesDownloaded.toFloat() / totalBytes) * 100f else 0f
    
    val isComplete: Boolean
        get() = bytesDownloaded >= totalBytes
}

/**
 * Represents user's Google Drive storage quota.
 */
@Serializable
data class DriveQuota(
    val limit: Long?,           // Total storage limit in bytes (null for unlimited)
    val usage: Long,            // Current usage in bytes
    val usageInDrive: Long,     // Usage specifically in Drive
    val usageInTrash: Long,     // Usage in Trash
) {
    val usagePercentage: Float
        get() = limit?.let { (usage.toFloat() / it) * 100f } ?: 0f
    
    val remainingBytes: Long?
        get() = limit?.minus(usage)
}

/**
 * Configuration for Google Drive upload operations.
 */
@Serializable
data class UploadConfig(
    val parentFolderId: String? = null,     // null means root folder
    val description: String? = null,
    val starred: Boolean = false,
    val mimeType: String? = null,           // Override MIME type detection
    val useResumableUpload: Boolean = true, // For large files > 5MB
)

/**
 * Supported MIME types for common file operations.
 */
object DriveMimeTypes {
    // Folders
    const val FOLDER = "application/vnd.google-apps.folder"
    
    // Images
    const val IMAGE_JPEG = "image/jpeg"
    const val IMAGE_PNG = "image/png"
    const val IMAGE_GIF = "image/gif"
    const val IMAGE_WEBP = "image/webp"
    const val IMAGE_BMP = "image/bmp"
    const val IMAGE_HEIC = "image/heic"
    
    // Videos
    const val VIDEO_MP4 = "video/mp4"
    const val VIDEO_QUICKTIME = "video/quicktime"
    const val VIDEO_AVI = "video/x-msvideo"
    const val VIDEO_WEBM = "video/webm"
    const val VIDEO_MKV = "video/x-matroska"
    const val VIDEO_3GP = "video/3gpp"
    
    // Documents
    const val PDF = "application/pdf"
    const val TEXT_PLAIN = "text/plain"
    const val JSON = "application/json"
    
    // Google Docs formats
    const val GOOGLE_DOC = "application/vnd.google-apps.document"
    const val GOOGLE_SHEET = "application/vnd.google-apps.spreadsheet"
    const val GOOGLE_SLIDES = "application/vnd.google-apps.presentation"
    
    /**
     * Determines if the MIME type represents an image.
     */
    fun isImage(mimeType: String): Boolean = mimeType.startsWith("image/")
    
    /**
     * Determines if the MIME type represents a video.
     */
    fun isVideo(mimeType: String): Boolean = mimeType.startsWith("video/")
    
    /**
     * Gets MIME type from file extension.
     */
    fun fromExtension(extension: String): String = when (extension.lowercase()) {
        "jpg", "jpeg" -> IMAGE_JPEG
        "png" -> IMAGE_PNG
        "gif" -> IMAGE_GIF
        "webp" -> IMAGE_WEBP
        "bmp" -> IMAGE_BMP
        "heic" -> IMAGE_HEIC
        "mp4", "m4v" -> VIDEO_MP4
        "mov" -> VIDEO_QUICKTIME
        "avi" -> VIDEO_AVI
        "webm" -> VIDEO_WEBM
        "mkv" -> VIDEO_MKV
        "3gp" -> VIDEO_3GP
        "pdf" -> PDF
        "txt" -> TEXT_PLAIN
        "json" -> JSON
        else -> "application/octet-stream"
    }
}

/**
 * Query parameters for listing files in Drive.
 */
@Serializable
data class DriveFileQuery(
    val parentFolderId: String? = null,
    val mimeTypes: List<String> = emptyList(),
    val searchTerm: String? = null,
    val includeTrash: Boolean = false,
    val pageSize: Int = 100,
    val pageToken: String? = null,
    val orderBy: OrderBy = OrderBy.MODIFIED_TIME_DESC,
) {
    enum class OrderBy(val value: String) {
        NAME("name"),
        NAME_DESC("name desc"),
        CREATED_TIME("createdTime"),
        CREATED_TIME_DESC("createdTime desc"),
        MODIFIED_TIME("modifiedTime"),
        MODIFIED_TIME_DESC("modifiedTime desc"),
        FOLDER_FIRST("folder,modifiedTime desc"),
    }
}

/**
 * Result of a paginated file list query.
 */
@Serializable
data class DriveFileListResult(
    val files: List<DriveFile>,
    val nextPageToken: String? = null,
    val hasMorePages: Boolean = nextPageToken != null,
)
