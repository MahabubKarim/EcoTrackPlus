package com.mmk.googledrive.di

import com.mmk.googledrive.core.DesktopDriveAuthProvider
import com.mmk.googledrive.core.DriveAuthProvider
import com.mmk.googledrive.core.PlatformContext
import com.mmk.googledrive.data.local.DesktopTokenStorage
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.data.repository.DesktopGoogleDriveRepository
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import org.koin.dsl.module

/**
 * Desktop-specific Koin module for Google Drive.
 * Provides platform implementations for:
 * - PlatformContext
 * - TokenStorage
 * - DriveAuthProvider
 * - GoogleDriveRepository
 * 
 * Usage:
 * ```kotlin
 * startKoin {
 *     modules(
 *         googleDriveModules +
 *         googleDriveDesktopModule
 *     )
 * }
 * ```
 */
val googleDriveDesktopModule = module {
    // Platform context - Desktop doesn't need special context
    single<PlatformContext> { 
        PlatformContext() 
    }
    
    // Token storage using Java Preferences
    single<TokenStorage> { 
        DesktopTokenStorage() 
    }
    
    // Auth provider using OAuth browser flow
    single<DriveAuthProvider> { 
        DesktopDriveAuthProvider(
            tokenStorage = get()
        ) 
    }
    
    // Repository implementation using Ktor
    single<GoogleDriveRepository> { 
        DesktopGoogleDriveRepository(
            authProvider = get(),
            tokenStorage = get(),
            driveApiService = get(),
        ) 
    }
}

/**
 * Complete Desktop Google Drive module setup.
 * Combines common modules with Desktop-specific implementations.
 */
val googleDriveDesktopModules = googleDriveModules + googleDriveDesktopModule
