package com.mmk.ecotrackplus

import android.app.Application
import android.content.Context
import android.preference.PreferenceManager
import com.mmk.ecotrackplus.core.NetworkMonitor
import com.mmk.ecotrackplus.core.settings.ThemePreferenceManager
import com.mmk.ecotrackplus.core.settings.settingsDataStore
import com.mmk.ecotrackplus.data.carbon.CarbonRemoteDataSource
import com.mmk.ecotrackplus.data.firebase.AuthSessionManager
import com.mmk.ecotrackplus.data.firebase.FirestoreCarbonDataSource
import com.mmk.ecotrackplus.data.local.DriverFactory
import com.mmk.ecotrackplus.di.sharedModules
import com.mmk.googledrive.core.GoogleDriveConnectionManager
import com.mmk.googledrive.di.googleDriveAndroidModules
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.osmdroid.config.Configuration

class EcoTrackApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // OSMDroid configuration
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this))
        Configuration.getInstance().userAgentValue = "com.mmk.ecotrackplus"

        startKoin {
            androidContext(this@EcoTrackApplication)
            modules(sharedModules + androidPlatformModule() + googleDriveAndroidModules)
        }

        // Silent check - no UI, just restores session if tokens exist
        get<GoogleDriveConnectionManager>().initialize()
    }

    /**
     * Android-specific Koin bindings.
     * DriverFactory and NetworkMonitor need a Context, so they live here.
     * CarbonRemoteDataSource is overridden with the real Firestore implementation.
     *
     * NOTE: CarbonTrackerViewModel is NOT registered here — it is created in
     * MainActivity after auth resolves, so the userId is always stable.
     */
    private fun androidPlatformModule() = module {
        single { DriverFactory(get()) }
        single { NetworkMonitor(get()) }
        single { AuthSessionManager() }
        // Override the mock remote source with real Firestore
        single<CarbonRemoteDataSource>{ FirestoreCarbonDataSource() }

        single { ThemePreferenceManager(get<Context>().settingsDataStore) }
    }
}
