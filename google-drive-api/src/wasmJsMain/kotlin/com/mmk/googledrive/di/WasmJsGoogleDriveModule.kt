package com.mmk.googledrive.di

import com.mmk.googledrive.core.DriveAuthProvider
import com.mmk.googledrive.core.PlatformContext
import com.mmk.googledrive.core.WasmJsDriveAuthProvider
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.data.local.WasmJsTokenStorage
import com.mmk.googledrive.data.repository.WasmJsGoogleDriveRepository
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import org.koin.dsl.module

/**
 * WasmJS/Web-specific Koin module for Google Drive.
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
 *         googleDriveWasmJsModule
 *     )
 * }
 * ```
 */
val googleDriveWasmJsModule = module {
    // Platform context - Web doesn't need special context
    single<PlatformContext> { 
        PlatformContext() 
    }
    
    // Token storage using browser localStorage
    single<TokenStorage> { 
        WasmJsTokenStorage() 
    }
    
    // Auth provider using OAuth redirect flow
    single<DriveAuthProvider> { 
        WasmJsDriveAuthProvider(
            tokenStorage = get()
        ) 
    }
    
    // Repository implementation using Ktor
    single<GoogleDriveRepository> { 
        WasmJsGoogleDriveRepository(
            authProvider = get(),
            tokenStorage = get(),
            driveApiService = get(),
        ) 
    }
}

/**
 * Complete WasmJS Google Drive module setup.
 * Combines common modules with WasmJS-specific implementations.
 */
val googleDriveWasmJsModules = googleDriveModules + googleDriveWasmJsModule
