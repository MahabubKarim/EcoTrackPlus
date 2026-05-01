package com.mmk.ecotrackplus.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.tab.*
import com.mmk.ecotrackplus.config.BuildKonfig
import com.mmk.ecotrackplus.core.settings.ThemeMode
import com.mmk.ecotrackplus.core.settings.ThemePreferenceManager
import com.mmk.ecotrackplus.ui.carbon.CarbonTrackerScreen
import com.mmk.ecotrackplus.ui.habit.HabitScreen
import com.mmk.ecotrackplus.ui.education.EducationScreen
import com.mmk.ecotrackplus.ui.community.CommunityMapScreen
import com.mmk.googledrive.core.DriveConnectionState
import com.mmk.googledrive.core.GoogleDriveConnectionManager
import com.mmk.googledrive.presentation.ui.GoogleDriveSettingsScreen
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

// Callback holder for FAB — screens register their handler on composition
internal object FabCallbackHolder {
    var onFabClick: (() -> Unit)? = null
}

// ─── CompositionLocal so any tab can read the stable userId ───────────────────
val LocalUserId = compositionLocalOf<String> { error("No userId provided") }

// ─── Tab definitions ──────────────────────────────────────────────────────────
object CarbonTab : Tab {
    override val options: TabOptions
        @Composable get() = TabOptions(index = 0u, title = "Carbon", icon = null)

    @Composable
    override fun Content() { CarbonTrackerScreen.Content() }
}

object HabitsTab : Tab {
    override val options: TabOptions
        @Composable get() = TabOptions(index = 1u, title = "Habits", icon = null)

    @Composable
    override fun Content() { HabitScreen.Content() }
}

object MapTab : Tab {
    override val options: TabOptions
        @Composable get() = TabOptions(index = 2u, title = "Map", icon = null)

    @Composable
    override fun Content() { CommunityMapScreen.Content() }
}

object LearnTab : Tab {
    override val options: TabOptions
        @Composable get() = TabOptions(index = 3u, title = "Learn", icon = null)

    @Composable
    override fun Content() { EducationScreen.Content() }
}

object ProfileTab : Tab {
    override val options: TabOptions
        @Composable get() = TabOptions(index = 4u, title = "Profile", icon = null)

    @Composable
    override fun Content() { ProfileScreen() }
}

private val allTabs: List<Tab> = listOf(CarbonTab, HabitsTab, MapTab, LearnTab, ProfileTab)

// ─── App shell ────────────────────────────────────────────────────────────────
@Composable
fun EcoTrackApp(userId: String) {
    CompositionLocalProvider(LocalUserId provides userId) {
        TabNavigator(tab = CarbonTab) {
            val tabNavigator = LocalTabNavigator.current
            val showFab = tabNavigator.current == CarbonTab

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = { EcoBottomNavigation() },
                floatingActionButton = {
                    if (showFab) {
                        FloatingActionButton(
                            onClick        = { FabCallbackHolder.onFabClick?.invoke() },
                            containerColor = MaterialTheme.colorScheme.primary,
                            shape          = CircleShape,
                        ) {
                            Text("+", fontSize = 28.sp, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    CurrentTab()
                }
            }
        }
    }
}

// ─── Bottom navigation bar ────────────────────────────────────────────────────
private val tabEmojis = mapOf(
    "Carbon"  to "🌍",
    "Habits"  to "🌿",
    "Map"     to "🗺️",
    "Learn"   to "📚",
    "Profile" to "👤",
)

@Composable
fun EcoBottomNavigation() {
    val tabNavigator = LocalTabNavigator.current
    NavigationBar {
        allTabs.forEach { tab ->
            NavigationBarItem(
                selected        = tabNavigator.current == tab,
                onClick         = { tabNavigator.current = tab },
                icon            = { Text(tabEmojis[tab.options.title] ?: "●", fontSize = 20.sp) },
                label           = { Text(tab.options.title) },
                alwaysShowLabel = false,
            )
        }
    }
}

// ─── Profile / Settings Screen ───────────────────────────────────────────────
@Composable
fun ProfileScreen() {
    val userId = LocalUserId.current
    val scope = rememberCoroutineScope()

    // Google Drive
    val connectionManager: GoogleDriveConnectionManager = koinInject()
    val driveState by connectionManager.connectionState.collectAsState()

    // Theme
    val themeManager: ThemePreferenceManager = koinInject()
    val currentTheme by themeManager.themeMode.collectAsState(initial = ThemeMode.SYSTEM)

    var showGoogleDriveSettings by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    if (showGoogleDriveSettings) {
        GoogleDriveSettingsScreen(
            clientId = BuildKonfig.GOOGLE_DRIVE_CLIENT_ID,
            onBackClick = { showGoogleDriveSettings = false },
            appFolderName = "EcoTrackPlus"
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("👤", fontSize = 64.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "EcoTrack+ User",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ID: ${userId.take(8)}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Settings Section
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Google Drive Backup
            SettingsItem(
                emoji = "☁️",
                title = "Google Drive Backup",
                subtitle = when (driveState) {
                    is DriveConnectionState.Connected ->
                        "Connected: ${(driveState as DriveConnectionState.Connected).email}"
                    is DriveConnectionState.Checking -> "Checking..."
                    is DriveConnectionState.Error -> "Error"
                    else -> "Not connected"
                },
                onClick = { showGoogleDriveSettings = true }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Theme Setting
            SettingsItem(
                emoji = "🎨",
                title = "Theme",
                subtitle = when (currentTheme) {
                    ThemeMode.SYSTEM -> "System default"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                },
                onClick = { showThemeDialog = true }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Notifications
            SettingsItem(
                emoji = "🔔",
                title = "Notifications",
                subtitle = "Manage reminders",
                onClick = { /* TODO */ }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Theme Selection Dialog
    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = currentTheme,
            onThemeSelected = { mode ->
                scope.launch {
                    themeManager.setThemeMode(mode)
                }
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }
}

@Composable
private fun ThemeSelectionDialog(
    currentTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Theme") },
        text = {
            Column {
                ThemeOption(
                    emoji = "📱",
                    title = "System default",
                    description = "Follow your device setting",
                    isSelected = currentTheme == ThemeMode.SYSTEM,
                    onClick = { onThemeSelected(ThemeMode.SYSTEM) }
                )
                ThemeOption(
                    emoji = "☀️",
                    title = "Light",
                    description = "Always use light theme",
                    isSelected = currentTheme == ThemeMode.LIGHT,
                    onClick = { onThemeSelected(ThemeMode.LIGHT) }
                )
                ThemeOption(
                    emoji = "🌙",
                    title = "Dark",
                    description = "Always use dark theme",
                    isSelected = currentTheme == ThemeMode.DARK,
                    onClick = { onThemeSelected(ThemeMode.DARK) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ThemeOption(
    emoji: String,
    title: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RadioButton(
            selected = isSelected,
            onClick = onClick
        )
    }
}

@Composable
private fun SettingsItem(
    emoji: String,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ─── Placeholder for unbuilt screens ─────────────────────────────────────────
@Composable
fun PlaceholderScreen(emoji: String, label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(emoji, fontSize = 56.sp)
            Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text("Coming in Phase 3", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}