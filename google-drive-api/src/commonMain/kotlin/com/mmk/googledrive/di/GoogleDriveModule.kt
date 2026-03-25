package com.mmk.googledrive.di

import com.mmk.googledrive.core.GoogleDriveConnectionManager
import com.mmk.googledrive.data.remote.DriveApiService
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import com.mmk.googledrive.domain.usecase.*
import com.mmk.googledrive.presentation.GoogleDriveViewModel
import io.ktor.client.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.koin.core.qualifier.Qualifier
import org.koin.dsl.module

/**
 * Koin module for Google Drive dependencies.
 * 
 * Platform-specific implementations must provide:
 * - TokenStorage
 * - DriveAuthProvider
 * - GoogleDriveRepository
 * - PlatformContext
 */
val googleDriveNetworkModule = module {
    // JSON configuration for API responses
    single<Json> {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = true
        }
    }
    
    // Dedicated HTTP client for Google Drive API
    single<HttpClient>(qualifier = GoogleDriveHttpClient) {
        HttpClient {
            install(ContentNegotiation) {
                json(get())
            }
            
            install(Logging) {
                logger = Logger.DEFAULT
                level = LogLevel.INFO
            }
            
            install(HttpTimeout) {
                requestTimeoutMillis = 60_000  // 60 seconds for large uploads
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 60_000
            }
            
            install(HttpRequestRetry) {
                retryOnServerErrors(maxRetries = 3)
                exponentialDelay()
            }
        }
    }
    
    // Drive API Service
    single { DriveApiService(get(qualifier = GoogleDriveHttpClient)) }
}

/**
 * Koin module for Google Drive use cases.
 */
val googleDriveUseCaseModule = module {
    // Authentication use cases
    factory { SignInUseCase(get()) }
    factory { SignOutUseCase(get()) }
    factory { ObserveAuthStateUseCase(get()) }
    factory { RestorePreviousSignInUseCase(get()) }
    factory { IsAuthenticatedUseCase(get()) }
    
    // File operation use cases
    factory { ListFilesUseCase(get()) }
    factory { GetFileUseCase(get()) }
    factory { UploadFileUseCase(get()) }
    factory { UploadFileWithProgressUseCase(get()) }
    factory { DownloadFileUseCase(get()) }
    factory { DownloadFileWithProgressUseCase(get()) }
    factory { DeleteFileUseCase(get()) }
    factory { UpdateFileUseCase(get()) }
    factory { MoveFileUseCase(get()) }
    factory { CopyFileUseCase(get()) }
    
    // Folder operation use cases
    factory { CreateFolderUseCase(get()) }
    factory { GetOrCreateAppFolderUseCase(get()) }
    
    // Storage and search use cases
    factory { GetStorageQuotaUseCase(get()) }
    factory { SearchFilesUseCase(get()) }
    
    // Composite use cases
    factory { UploadImageUseCase(get()) }
    factory { UploadVideoUseCase(get()) }
    factory { ListImagesUseCase(get()) }
    factory { ListVideosUseCase(get()) }
}

/**
 * Koin module for core Google Drive components.
 */
val googleDriveCoreModule = module {
    single { GoogleDriveConnectionManager(get()) }
}

/**
 * Koin module for Google Drive ViewModels.
 */
val googleDriveViewModelModule = module {
    factory {
        GoogleDriveViewModel(
            signInUseCase = get(),
            signOutUseCase = get(),
            observeAuthStateUseCase = get(),
            restorePreviousSignInUseCase = get(),
            listFilesUseCase = get(),
            getFileUseCase = get(),
            uploadFileUseCase = get(),
            uploadFileWithProgressUseCase = get(),
            downloadFileUseCase = get(),
            downloadFileWithProgressUseCase = get(),
            deleteFileUseCase = get(),
            updateFileUseCase = get(),
            moveFileUseCase = get(),
            copyFileUseCase = get(),
            createFolderUseCase = get(),
            getStorageQuotaUseCase = get(),
            searchFilesUseCase = get(),
        )
    }
}

/**
 * Qualifier for Google Drive HTTP client.
 */
object GoogleDriveHttpClient : Qualifier {
    override val value: String = "GoogleDriveHttpClient"
}

/**
 * All Google Drive modules combined.
 * Use this in your app's Koin configuration.
 * 
 * Example:
 * ```
 * startKoin {
 *     modules(
 *         googleDriveModules +
 *         googleDrivePlatformModule  // Platform-specific module
 *     )
 * }
 * ```
 */
val googleDriveModules = listOf(
    googleDriveNetworkModule,
    googleDriveCoreModule,
    googleDriveUseCaseModule,
    googleDriveViewModelModule,
)
