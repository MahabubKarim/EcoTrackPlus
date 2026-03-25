package com.mmk.googledrive.presentation.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mmk.googledrive.core.GoogleDriveConnectionManager
import com.mmk.googledrive.core.DriveConnectionState
import com.mmk.googledrive.domain.model.DriveAuthConfig
import com.mmk.googledrive.domain.model.DriveScopes
import com.mmk.googledrive.domain.model.DriveUser
import com.mmk.googledrive.domain.model.DriveQuota
import com.mmk.googledrive.presentation.GoogleDriveViewModel
import com.mmk.googledrive.presentation.mvi.DriveEffect
import com.mmk.googledrive.presentation.mvi.DriveIntent
import kotlinx.coroutines.flow.collectLatest
import org.koin.compose.koinInject

/**
 * Google Drive connection settings screen.
 *
 * Shows:
 * - Connection status (connected/disconnected)
 * - User info when connected
 * - Storage quota
 * - Connect/Disconnect buttons
 *
 * Usage:
 * ```kotlin
 * // Navigate to this screen from your settings
 * GoogleDriveSettingsScreen(
 *     clientId = "YOUR_CLIENT_ID.apps.googleusercontent.com",
 *     onBackClick = { navigator.pop() }
 * )
 * ```
 *
 * @param clientId Your OAuth 2.0 Client ID from Google Cloud Console
 * @param onBackClick Callback when back button is pressed
 * @param appFolderName Optional app folder name in Google Drive (default: "MyApp")
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleDriveSettingsScreen(
    clientId: String,
    onBackClick: () -> Unit,
    appFolderName: String = "MyApp",
    modifier: Modifier = Modifier
) {
    val viewModel: GoogleDriveViewModel = koinInject()
    val connectionManager: GoogleDriveConnectionManager = koinInject()

    val state by viewModel.state.collectAsState()
    val connectionState by connectionManager.connectionState.collectAsState()

    var showDisconnectDialog by remember { mutableStateOf(false) }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Handle effects (one-time events)
    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is DriveEffect.SignInSuccess -> {
                    connectionManager.setConnected(effect.user.email, effect.user.displayName)
                    snackbarMessage = "Connected to Google Drive"
                }
                is DriveEffect.SignOutSuccess -> {
                    connectionManager.setDisconnected()
                    snackbarMessage = "Disconnected from Google Drive"
                }
                is DriveEffect.ShowError -> {
                    snackbarMessage = effect.message
                }
                else -> {}
            }
        }
    }

    // Show snackbar messages
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            snackbarMessage = null
        }
    }

    // Try to restore previous sign-in on first load
    LaunchedEffect(Unit) {
        viewModel.handleIntent(DriveIntent.RestorePreviousSignIn)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Drive Backup") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Text("←", style = MaterialTheme.typography.titleLarge)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Connection Status Card
            ConnectionStatusCard(
                connectionState = connectionState,
                user = state.user,
                quota = state.storageQuota,
                isLoading = state.isLoading
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button
            when (connectionState) {
                is DriveConnectionState.Connected -> {
                    // Disconnect Button
                    OutlinedButton(
                        onClick = { showDisconnectDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Disconnect Google Drive")
                    }
                }
                else -> {
                    // Connect Button
                    Button(
                        onClick = {
                            val config = DriveAuthConfig(
                                clientId = clientId,
                                scopes = DriveScopes.fullAccess
                            )
                            viewModel.handleIntent(DriveIntent.SignIn(config))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isLoading && connectionState !is DriveConnectionState.Checking
                    ) {
                        if (state.isLoading || connectionState is DriveConnectionState.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Connecting...")
                        } else {
                            Text("Connect Google Drive")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Info Text
            Text(
                text = when (connectionState) {
                    is DriveConnectionState.Connected ->
                        "Your data will be automatically backed up to Google Drive in the '$appFolderName' folder."
                    else ->
                        "Connect your Google Drive to backup photos, videos, and app data securely."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Error display
            state.error?.let { error ->
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = state.errorMessage ?: error.name,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }

    // Disconnect Confirmation Dialog
    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            title = { Text("Disconnect Google Drive?") },
            text = { Text("You can reconnect anytime. Your existing backups will remain in Google Drive.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.handleIntent(DriveIntent.SignOut)
                        showDisconnectDialog = false
                    }
                ) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: DriveConnectionState,
    user: DriveUser?,
    quota: DriveQuota?,
    isLoading: Boolean
) {
    val isConnected = connectionState is DriveConnectionState.Connected

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status Icon (using text as fallback since no icon imports)
            Text(
                text = if (isConnected) "✓" else "☁",
                style = MaterialTheme.typography.displayMedium,
                color = if (isConnected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Status Text
            Text(
                text = when (connectionState) {
                    is DriveConnectionState.Connected -> "Connected"
                    is DriveConnectionState.Checking -> "Checking..."
                    is DriveConnectionState.Error -> "Error"
                    else -> "Not Connected"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // User Info (when connected)
            if (connectionState is DriveConnectionState.Connected) {
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = connectionState.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                connectionState.displayName?.let { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }

                // Storage Quota
                quota?.let { q ->
                    Spacer(modifier = Modifier.height(16.dp))
                    StorageQuotaIndicator(quota = q)
                }
            }

            // Error message
            if (connectionState is DriveConnectionState.Error) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = connectionState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun StorageQuotaIndicator(quota: DriveQuota) {
    val usedGB = quota.usage / (1024.0 * 1024.0 * 1024.0)
    val limitGB = quota.limit?.let { it / (1024.0 * 1024.0 * 1024.0) }
    val progress = if (quota.limit != null && quota.limit > 0) {
        (quota.usage.toFloat() / quota.limit.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Storage Used",
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = if (limitGB != null) {
                    "${usedGB.formatToDecimal(1)} GB / ${limitGB.formatToDecimal(0)} GB"
                } else {
                    "${usedGB.formatToDecimal(1)} GB"
                },
                style = MaterialTheme.typography.labelSmall
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = when {
                progress > 0.9f -> MaterialTheme.colorScheme.error
                progress > 0.7f -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            },
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
        )
    }
}

/**
 * Basic decimal formatter for Kotlin Multiplatform.
 * Since String.format is not available in commonMain, we use this simple logic.
 */
private fun Double.formatToDecimal(decimals: Int): String {
    val factor = when (decimals) {
        0 -> 1.0
        1 -> 10.0
        2 -> 100.0
        else -> 1000.0
    }
    val rounded = (this * factor).toLong().toDouble() / factor
    val string = rounded.toString()
    
    if (decimals == 0) return string.substringBefore(".")
    
    val parts = string.split(".")
    if (parts.size < 2) return "$string." + "0".repeat(decimals)
    
    val decimalPart = parts[1].padEnd(decimals, '0').take(decimals)
    return "${parts[0]}.$decimalPart"
}
