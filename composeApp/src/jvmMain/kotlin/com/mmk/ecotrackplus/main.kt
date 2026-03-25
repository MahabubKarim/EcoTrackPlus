package com.mmk.ecotrackplus

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.mmk.ecotrackplus.core.NetworkMonitor
import com.mmk.ecotrackplus.core.settings.ThemePreferenceManager
import com.mmk.ecotrackplus.data.local.DriverFactory
import com.mmk.ecotrackplus.di.sharedModules
import com.mmk.googledrive.di.googleDriveDesktopModules
import org.koin.core.context.startKoin
import org.koin.dsl.module
import java.io.File

fun main() {
    // Initialise Koin for JVM/Desktop environment
    startKoin {
        modules(sharedModules + jvmPlatformModule + googleDriveDesktopModules)
    }

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "EcoTrackPlus",
        ) {
            App(
                userId = "default_user"
            )
        }
    }
}

/**
 * Desktop-specific Koin bindings.
 * Provides platform-specific implementations of DriverFactory, NetworkMonitor,
 * and manages the DataStore file location on the host filesystem.
 */
private val jvmPlatformModule = module {
    single { DriverFactory() }
    single { NetworkMonitor() }
    single<DataStore<Preferences>> {
        val dataStoreFile = File(System.getProperty("user.home"), ".ecotrack/settings.preferences_pb")
        PreferenceDataStoreFactory.create(
            produceFile = { dataStoreFile }
        )
    }
    single { ThemePreferenceManager(get()) }
}
