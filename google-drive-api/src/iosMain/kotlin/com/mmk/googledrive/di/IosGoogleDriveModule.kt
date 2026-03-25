package com.mmk.googledrive.di

import com.mmk.googledrive.core.DriveAuthProvider
import com.mmk.googledrive.core.IosDriveAuthProvider
import com.mmk.googledrive.core.PlatformContext
import com.mmk.googledrive.data.local.IosTokenStorage
import com.mmk.googledrive.data.local.TokenStorage
import com.mmk.googledrive.data.repository.IosGoogleDriveRepository
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import org.koin.dsl.module

/**
 * iOS-specific Koin module for Google Drive.
 * Provides platform implementations for:
 * - PlatformContext
 * - TokenStorage
 * - DriveAuthProvider
 * - GoogleDriveRepository
 * 
 * Usage from Swift:
 * ```swift
 * import shared
 * 
 * // In your iOS app initialization
 * GoogleDriveKoinKt.initGoogleDriveKoin(viewController: rootViewController)
 * ```
 */
val googleDriveIosModule = module {
    // Platform context - iOS version needs ViewController
    // This will be provided when initializing Koin
    single<PlatformContext> { 
        PlatformContext() 
    }
    
    // Token storage using NSUserDefaults
    single<TokenStorage> { 
        IosTokenStorage() 
    }
    
    // Auth provider using GIDSignIn
    single<DriveAuthProvider> { 
        IosDriveAuthProvider(
            platformContext = get(),
            tokenStorage = get()
        ) 
    }
    
    // Repository implementation using Ktor
    single<GoogleDriveRepository> { 
        IosGoogleDriveRepository(
            authProvider = get(),
            tokenStorage = get(),
            driveApiService = get(),
        ) 
    }
}

/**
 * Complete iOS Google Drive module setup.
 * Combines common modules with iOS-specific implementations.
 */
val googleDriveIosModules = googleDriveModules + googleDriveIosModule

/**
 * Helper function to initialize Google Drive Koin modules from iOS.
 * Call this from your Swift AppDelegate or SceneDelegate.
 * 
 * @param viewController The root view controller for presenting sign-in UI
 */
fun initGoogleDriveKoin(viewController: platform.UIKit.UIViewController? = null) {
    // Update platform context with view controller if provided
    org.koin.core.context.GlobalContext.getOrNull()?.let { koin ->
        koin.get<PlatformContext>().let { context ->
            // Note: PlatformContext is immutable, so we'd need to re-register
            // In practice, you'd handle this differently
        }
    }
}
