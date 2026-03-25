package com.mmk.ecotrackplus.core.settings

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

/**
 * DataStore instance for app settings.
 */
val Context.settingsDataStore by preferencesDataStore(
    name = "ecotrack_settings"
)