package com.mmk.ecotrackplus

import androidx.compose.runtime.*
import com.mmk.ecotrackplus.core.settings.ThemeMode
import com.mmk.ecotrackplus.core.settings.ThemePreferenceManager
import com.mmk.ecotrackplus.design.theme.EcoTheme
import com.mmk.ecotrackplus.navigation.EcoTrackApp
import org.koin.compose.koinInject

@Composable
fun App(userId: String) {
    val themeManager: ThemePreferenceManager = koinInject()
    val themeMode by themeManager.themeMode.collectAsState(initial = ThemeMode.SYSTEM)

    EcoTheme(themeMode = themeMode) {
        EcoTrackApp(userId = userId)
    }
}