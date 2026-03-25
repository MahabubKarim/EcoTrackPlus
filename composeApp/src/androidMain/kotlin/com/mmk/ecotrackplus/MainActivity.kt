package com.mmk.ecotrackplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.google.firebase.FirebaseApp
import com.mmk.ecotrackplus.core.settings.ThemeMode
import com.mmk.ecotrackplus.core.settings.ThemePreferenceManager
import com.mmk.ecotrackplus.data.firebase.AuthSessionManager
import com.mmk.ecotrackplus.design.theme.EcoTheme
import com.mmk.ecotrackplus.navigation.EcoTrackApp
import com.mmk.googledrive.core.PlatformContext
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import kotlin.getValue

class MainActivity : ComponentActivity() {

    // AuthSessionManager is provided by EcoTrackApplication's Koin module
    private val authManager: AuthSessionManager by inject()
    private val platformContext: PlatformContext by inject()
    private val themeManager: ThemePreferenceManager by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Firebase must be initialised before we access auth state.
        // EcoTrackApplication starts Koin; we init Firebase here so the
        // AuthSessionManager can restore a cached session synchronously.
        FirebaseApp.initializeApp(this)

        platformContext.setActivity(this)

        setContent {
            val themeMode by themeManager.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            EcoTheme(themeMode = themeMode) {
                // ── Auth gate ──────────────────────────────────────────────
                // We must know the stable userId BEFORE showing the app so
                // that the ViewModel always queries the same SQLDelight key.
                //
                // Firebase restores an anonymous session from disk synchronously
                // after initializeApp(), so on all subsequent launches
                // stableUserId is ready immediately (no loading flash).
                // Only the very first cold-start needs the async path.
                var stableUserId by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    // Happy path: Firebase already has a cached user (2nd+ launch)
                    val cached = authManager.currentUserId
                    if (cached != null) {
                        stableUserId = cached
                        return@LaunchedEffect
                    }

                    // First launch: sign in anonymously, then capture the UID
                    launch {
                        authManager.signInAnonymously()
                            .onSuccess { user -> stableUserId = user.id }
                            .onFailure {
                                // Extreme fallback — should not happen in practice.
                                // Using a fixed string so at least the current session
                                // has consistent data.
                                stableUserId = "local_user"
                            }
                    }
                }

                if (stableUserId == null) {
                    // Show a brief spinner only on the very first launch
                    // while Firebase completes anonymous sign-in.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    // Pass the stable userId into the app so the ViewModel
                    // always uses the same key for SQLDelight queries.
                    EcoTrackApp(userId = stableUserId!!)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        platformContext.clearActivity()
    }
}
