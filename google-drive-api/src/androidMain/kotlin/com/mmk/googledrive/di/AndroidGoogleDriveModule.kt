package com.mmk.googledrive.di

import android.content.Context
import com.mmk.googledrive.core.AndroidDriveAuthProvider
import com.mmk.googledrive.core.DriveAuthProvider
import com.mmk.googledrive.core.PlatformContext
import com.mmk.googledrive.data.local.AndroidTokenStorage
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.data.repository.AndroidGoogleDriveRepository
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import org.koin.dsl.module

/**
 * Android-specific Koin module for Google Drive.
 * Provides platform implementations for:
 * - PlatformContext
 * - TokenStorage
 * - DriveAuthProvider
 * - GoogleDriveRepository
 * 
 * Usage:
 * ```kotlin
 * startKoin {
 *     androidContext(applicationContext)
 *     modules(
 *         googleDriveModules +
 *         googleDriveAndroidModule
 *     )
 * }
 * ```
 */
val googleDriveAndroidModule = module {
    // Platform context from Android Context
    single<PlatformContext> {
        PlatformContext(get<Context>())
    }
    
    // Token storage using DataStore
    single<TokenStorage> { 
        AndroidTokenStorage(get<Context>())
    }
    
    // Auth provider using Credential Manager + AuthorizationClient
    single<DriveAuthProvider> { 
        AndroidDriveAuthProvider(
            platformContext = get(),
            tokenStorage = get()
        ) 
    }
    
    // Repository implementation
    single<GoogleDriveRepository> { 
        AndroidGoogleDriveRepository(
            context = get<Context>(),
            authProvider = get(),
            tokenStorage = get(),
            driveApiService = get(),
            applicationName = "EcoTrackPlus"
        ) 
    }
}

/**
 * Complete Android Google Drive module setup.
 * Combines common modules with Android-specific implementations.
 */
val googleDriveAndroidModules = googleDriveModules + googleDriveAndroidModule
