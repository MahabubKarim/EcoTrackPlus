package com.mmk.googledrive.core

import com.mmk.googledrive.domain.model.*
import com.mmk.googledrive.domain.repository.GoogleDriveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages Google Drive connection state across the app.
 *
 * This class:
 * 1. Checks if user was previously signed in on app startup
 * 2. Restores the session silently (no UI prompt)
 * 3. Exposes connection state for other parts of the app
 *
 * Usage:
 * ```kotlin
 * // In Application.onCreate()
 * val driveConnectionManager: GoogleDriveConnectionManager = get()
 * driveConnectionManager.initialize()
 *
 * // In Composable
 * val connectionState by driveConnectionManager.connectionState.collectAsState()
 * when (connectionState) {
 *     is DriveConnectionState.Connected -> // show connected UI
 *     is DriveConnectionState.NotConnected -> // show connect button
 * }
 * ```
 */
class GoogleDriveConnectionManager(
    private val repository: GoogleDriveRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _connectionState = MutableStateFlow<DriveConnectionState>(DriveConnectionState.Unknown)
    val connectionState: StateFlow<DriveConnectionState> = _connectionState.asStateFlow()

    /**
     * Current user email if connected, null otherwise.
     */
    val currentUserEmail: String?
        get() = (_connectionState.value as? DriveConnectionState.Connected)?.email

    /**
     * Quick check if connected.
     */
    val isConnected: Boolean
        get() = _connectionState.value is DriveConnectionState.Connected

    /**
     * Check if previously signed in and restore session.
     * Call this once during app startup.
     *
     * This is a silent operation - no UI will be shown.
     * If tokens exist and are valid, user will be automatically signed in.
     */
    fun initialize() {
        scope.launch {
            _connectionState.value = DriveConnectionState.Checking

            try {
                // First check if we have stored tokens
                val isAuthenticated = repository.isAuthenticated()

                if (isAuthenticated) {
                    // Try to restore the previous sign-in session
                    val result = repository.restorePreviousSignIn()
                    if (result.isSuccess) {
                        val user = result.getOrNull()
                        if (user != null) {
                            _connectionState.value = DriveConnectionState.Connected(
                                email = user.email,
                                displayName = user.displayName
                            )
                        } else {
                            _connectionState.value = DriveConnectionState.NotConnected
                        }
                    } else {
                        _connectionState.value = DriveConnectionState.NotConnected
                    }
                } else {
                    _connectionState.value = DriveConnectionState.NotConnected
                }
            } catch (e: Exception) {
                _connectionState.value = DriveConnectionState.Error(e.message ?: "Unknown error")
            }
        }
    }

    /**
     * Force refresh connection state.
     * Call this after sign-in or sign-out.
     */
    fun refresh() {
        initialize()
    }

    /**
     * Update state to connected.
     * Call this after successful sign-in.
     */
    fun setConnected(email: String, displayName: String? = null) {
        _connectionState.value = DriveConnectionState.Connected(email, displayName)
    }

    /**
     * Update state to not connected.
     * Call this after sign-out.
     */
    fun setDisconnected() {
        _connectionState.value = DriveConnectionState.NotConnected
    }
}

/**
 * Represents the Google Drive connection state.
 */
sealed interface DriveConnectionState {
    /** Initial state, not yet checked */
    data object Unknown : DriveConnectionState

    /** Currently checking connection */
    data object Checking : DriveConnectionState

    /** Connected with user email */
    data class Connected(
        val email: String,
        val displayName: String? = null
    ) : DriveConnectionState

    /** Not connected, user needs to sign in */
    data object NotConnected : DriveConnectionState

    /** Error occurred during connection check */
    data class Error(val message: String) : DriveConnectionState
}
