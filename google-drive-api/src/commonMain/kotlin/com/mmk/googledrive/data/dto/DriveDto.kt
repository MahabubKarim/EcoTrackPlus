package com.mmk.googledrive.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs for Google Drive REST API v3 responses.
 * These are used by platform implementations that use Ktor for REST calls.
 */

/**
 * Response from files.list endpoint.
 */
@Serializable
data class DriveFileListDto(
    @SerialName("kind") val kind: String? = null,
    @SerialName("nextPageToken") val nextPageToken: String? = null,
    @SerialName("incompleteSearch") val incompleteSearch: Boolean? = null,
    @SerialName("files") val files: List<DriveFileDto> = emptyList(),
)

/**
 * File resource from Google Drive API.
 */
@Serializable
data class DriveFileDto(
    @SerialName("kind") val kind: String? = null,
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("mimeType") val mimeType: String,
    @SerialName("description") val description: String? = null,
    @SerialName("starred") val starred: Boolean? = null,
    @SerialName("trashed") val trashed: Boolean? = null,
    @SerialName("explicitlyTrashed") val explicitlyTrashed: Boolean? = null,
    @SerialName("parents") val parents: List<String>? = null,
    @SerialName("webContentLink") val webContentLink: String? = null,
    @SerialName("webViewLink") val webViewLink: String? = null,
    @SerialName("iconLink") val iconLink: String? = null,
    @SerialName("hasThumbnail") val hasThumbnail: Boolean? = null,
    @SerialName("thumbnailLink") val thumbnailLink: String? = null,
    @SerialName("thumbnailVersion") val thumbnailVersion: String? = null,
    @SerialName("viewedByMe") val viewedByMe: Boolean? = null,
    @SerialName("viewedByMeTime") val viewedByMeTime: String? = null,
    @SerialName("createdTime") val createdTime: String? = null,
    @SerialName("modifiedTime") val modifiedTime: String? = null,
    @SerialName("modifiedByMeTime") val modifiedByMeTime: String? = null,
    @SerialName("modifiedByMe") val modifiedByMe: Boolean? = null,
    @SerialName("sharedWithMeTime") val sharedWithMeTime: String? = null,
    @SerialName("owners") val owners: List<DriveUserDto>? = null,
    @SerialName("lastModifyingUser") val lastModifyingUser: DriveUserDto? = null,
    @SerialName("shared") val shared: Boolean? = null,
    @SerialName("ownedByMe") val ownedByMe: Boolean? = null,
    @SerialName("size") val size: String? = null,
    @SerialName("quotaBytesUsed") val quotaBytesUsed: String? = null,
    @SerialName("md5Checksum") val md5Checksum: String? = null,
    @SerialName("originalFilename") val originalFilename: String? = null,
    @SerialName("fullFileExtension") val fullFileExtension: String? = null,
    @SerialName("fileExtension") val fileExtension: String? = null,
    @SerialName("imageMediaMetadata") val imageMediaMetadata: ImageMediaMetadataDto? = null,
    @SerialName("videoMediaMetadata") val videoMediaMetadata: VideoMediaMetadataDto? = null,
    @SerialName("capabilities") val capabilities: CapabilitiesDto? = null,
    @SerialName("folderColorRgb") val folderColorRgb: String? = null,
    @SerialName("copyRequiresWriterPermission") val copyRequiresWriterPermission: Boolean? = null,
    @SerialName("writersCanShare") val writersCanShare: Boolean? = null,
)

/**
 * User resource from Google Drive API.
 */
@Serializable
data class DriveUserDto(
    @SerialName("kind") val kind: String? = null,
    @SerialName("displayName") val displayName: String? = null,
    @SerialName("photoLink") val photoLink: String? = null,
    @SerialName("me") val me: Boolean? = null,
    @SerialName("permissionId") val permissionId: String? = null,
    @SerialName("emailAddress") val emailAddress: String? = null,
)

/**
 * Image media metadata.
 */
@Serializable
data class ImageMediaMetadataDto(
    @SerialName("width") val width: Int? = null,
    @SerialName("height") val height: Int? = null,
    @SerialName("rotation") val rotation: Int? = null,
    @SerialName("time") val time: String? = null,
    @SerialName("cameraMake") val cameraMake: String? = null,
    @SerialName("cameraModel") val cameraModel: String? = null,
    @SerialName("exposureTime") val exposureTime: Float? = null,
    @SerialName("aperture") val aperture: Float? = null,
    @SerialName("flashUsed") val flashUsed: Boolean? = null,
    @SerialName("focalLength") val focalLength: Float? = null,
    @SerialName("isoSpeed") val isoSpeed: Int? = null,
    @SerialName("location") val location: LocationDto? = null,
)

/**
 * Video media metadata.
 */
@Serializable
data class VideoMediaMetadataDto(
    @SerialName("width") val width: Int? = null,
    @SerialName("height") val height: Int? = null,
    @SerialName("durationMillis") val durationMillis: String? = null,
)

/**
 * Location metadata.
 */
@Serializable
data class LocationDto(
    @SerialName("latitude") val latitude: Double? = null,
    @SerialName("longitude") val longitude: Double? = null,
    @SerialName("altitude") val altitude: Double? = null,
)

/**
 * File capabilities.
 */
@Serializable
data class CapabilitiesDto(
    @SerialName("canAddChildren") val canAddChildren: Boolean? = null,
    @SerialName("canAddMyDriveParent") val canAddMyDriveParent: Boolean? = null,
    @SerialName("canChangeCopyRequiresWriterPermission") val canChangeCopyRequiresWriterPermission: Boolean? = null,
    @SerialName("canChangeViewersCanCopyContent") val canChangeViewersCanCopyContent: Boolean? = null,
    @SerialName("canComment") val canComment: Boolean? = null,
    @SerialName("canCopy") val canCopy: Boolean? = null,
    @SerialName("canDelete") val canDelete: Boolean? = null,
    @SerialName("canDownload") val canDownload: Boolean? = null,
    @SerialName("canEdit") val canEdit: Boolean? = null,
    @SerialName("canListChildren") val canListChildren: Boolean? = null,
    @SerialName("canModifyContent") val canModifyContent: Boolean? = null,
    @SerialName("canMoveChildrenWithinDrive") val canMoveChildrenWithinDrive: Boolean? = null,
    @SerialName("canMoveItemIntoTeamDrive") val canMoveItemIntoTeamDrive: Boolean? = null,
    @SerialName("canMoveItemOutOfDrive") val canMoveItemOutOfDrive: Boolean? = null,
    @SerialName("canMoveItemWithinDrive") val canMoveItemWithinDrive: Boolean? = null,
    @SerialName("canReadRevisions") val canReadRevisions: Boolean? = null,
    @SerialName("canRemoveChildren") val canRemoveChildren: Boolean? = null,
    @SerialName("canRemoveMyDriveParent") val canRemoveMyDriveParent: Boolean? = null,
    @SerialName("canRename") val canRename: Boolean? = null,
    @SerialName("canShare") val canShare: Boolean? = null,
    @SerialName("canTrash") val canTrash: Boolean? = null,
    @SerialName("canUntrash") val canUntrash: Boolean? = null,
)

/**
 * Response from about.get endpoint for quota info.
 */
@Serializable
data class DriveAboutDto(
    @SerialName("kind") val kind: String? = null,
    @SerialName("user") val user: DriveUserDto? = null,
    @SerialName("storageQuota") val storageQuota: StorageQuotaDto? = null,
    @SerialName("appInstalled") val appInstalled: Boolean? = null,
    @SerialName("folderColorPalette") val folderColorPalette: List<String>? = null,
)

/**
 * Storage quota information.
 */
@Serializable
data class StorageQuotaDto(
    @SerialName("limit") val limit: String? = null,
    @SerialName("usage") val usage: String? = null,
    @SerialName("usageInDrive") val usageInDrive: String? = null,
    @SerialName("usageInDriveTrash") val usageInDriveTrash: String? = null,
)

/**
 * Request body for creating/updating files.
 */
@Serializable
data class DriveFileMetadataDto(
    @SerialName("name") val name: String? = null,
    @SerialName("mimeType") val mimeType: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("parents") val parents: List<String>? = null,
    @SerialName("starred") val starred: Boolean? = null,
)

/**
 * Request for copying a file.
 */
@Serializable
data class DriveCopyRequestDto(
    @SerialName("name") val name: String,
    @SerialName("parents") val parents: List<String>? = null,
)

/**
 * OAuth token response.
 */
@Serializable
data class OAuthTokenResponseDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("scope") val scope: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("id_token") val idToken: String? = null,
)

/**
 * OAuth token refresh request.
 */
@Serializable
data class OAuthRefreshRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("client_secret") val clientSecret: String? = null,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("grant_type") val grantType: String = "refresh_token",
)

/**
 * Error response from Google API.
 */
@Serializable
data class GoogleApiErrorDto(
    @SerialName("error") val error: ErrorDetailDto? = null,
)

/**
 * Error detail.
 */
@Serializable
data class ErrorDetailDto(
    @SerialName("code") val code: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("errors") val errors: List<ErrorItemDto>? = null,
)

/**
 * Individual error item.
 */
@Serializable
data class ErrorItemDto(
    @SerialName("domain") val domain: String? = null,
    @SerialName("reason") val reason: String? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("locationType") val locationType: String? = null,
    @SerialName("location") val location: String? = null,
)
