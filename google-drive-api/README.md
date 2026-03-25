# Google Drive KMP Module

A reusable Kotlin Multiplatform (KMP) module for Google Drive integration with MVI architecture and Clean Architecture patterns.

## Features

- ✅ **Multiplatform Support**: Android, iOS, Desktop (JVM), Web (WasmJS)
- ✅ **Modern Authentication**: Credential Manager on Android (replaces deprecated `GoogleSignInAccount`)
- ✅ **MVI Architecture**: Unidirectional data flow with State, Intent, Effect
- ✅ **Clean Architecture**: Domain, Data, and Presentation layers
- ✅ **Koin DI**: Modular dependency injection
- ✅ **Progress Tracking**: Upload/download progress with Flow
- ✅ **Type-safe API**: Sealed classes for results and errors

## Architecture

```
googledrive/
├── src/
│   ├── commonMain/              # Shared code (all platforms)
│   │   └── kotlin/com/mmk/googledrive/
│   │       ├── core/            # Auth provider interface
│   │       ├── data/            # DTOs, Mappers, API Service
│   │       ├── di/              # Koin modules
│   │       ├── domain/          # Models, Repository, Use Cases
│   │       └── presentation/    # ViewModel, MVI Contract
│   │
│   ├── androidMain/             # Android implementation
│   │   └── kotlin/com/mmk/googledrive/
│   │       ├── core/            # Credential Manager auth
│   │       ├── data/            # DataStore storage, SDK repository
│   │       └── di/              # Android Koin module
│   │
│   ├── iosMain/                 # iOS implementation
│   │   └── kotlin/com/mmk/googledrive/
│   │       ├── core/            # GIDSignIn stub
│   │       ├── data/            # NSUserDefaults storage
│   │       └── di/              # iOS Koin module
│   │
│   ├── desktopMain/             # Desktop (JVM) implementation
│   │   └── kotlin/com/mmk/googledrive/
│   │       ├── core/            # OAuth browser flow
│   │       ├── data/            # Java Preferences storage
│   │       └── di/              # Desktop Koin module
│   │
│   └── wasmJsMain/              # Web implementation
│       └── kotlin/com/mmk/googledrive/
│           ├── core/            # OAuth redirect stub
│           ├── data/            # localStorage storage
│           └── di/              # WasmJS Koin module
```

## Setup

### 1. Add Module Dependency

In your app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation(project(":google-drive-api"))
}
```

### 2. Configure Google Cloud Console

1. Go to [Google Cloud Console](https://console.cloud.google.com/)
2. Create or select a project
3. Enable the **Google Drive API**
4. Create OAuth 2.0 credentials:
   - **Android**: Create OAuth client ID for Android
   - **iOS**: Create OAuth client ID for iOS
   - **Desktop**: Create OAuth client ID for Desktop app
   - **Web**: Create OAuth client ID for Web application

### 3. Platform-Specific Setup

#### Android

Add to `AndroidManifest.xml`:
```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Initialize Koin in your Application class:
```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MyApp)
            modules(googleDriveAndroidModules)
        }
    }
}
```

#### iOS

1. Add GoogleSignIn pod to your Podfile:
```ruby
pod 'GoogleSignIn', '~> 7.0'
```

2. Add `GoogleService-Info.plist` to your iOS project

3. Configure URL schemes in `Info.plist`:
```xml
<key>CFBundleURLTypes</key>
<array>
    <dict>
        <key>CFBundleURLSchemes</key>
        <array>
            <string>com.googleusercontent.apps.YOUR_CLIENT_ID</string>
        </array>
    </dict>
</array>
```

4. Initialize in AppDelegate:
```swift
import GoogleSignIn

func application(_ app: UIApplication, open url: URL, options: [UIApplication.OpenURLOptionsKey: Any]) -> Bool {
    return GIDSignIn.sharedInstance.handle(url)
}
```

#### Desktop

No special setup required. OAuth will open a browser window for authentication.

#### Web

Configure your OAuth client's authorized redirect URIs to include your web app's URL.

## Usage

### Basic Usage with ViewModel

```kotlin
class MyScreen : Screen {
    @Composable
    override fun Content() {
        val viewModel: GoogleDriveViewModel = koinInject()
        val state by viewModel.state.collectAsState()

        LaunchedEffect(Unit) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is DriveEffect.SignInSuccess -> { /* Handle success */ }
                    is DriveEffect.ShowError -> { /* Handle error */ }
                    // ... other effects
                }
            }
        }

        // UI based on state
        when {
            state.isLoading -> LoadingIndicator()
            state.isAuthenticated -> FileList(state.files)
            else -> SignInButton(onClick = { 
                viewModel.handleIntent(DriveIntent.SignIn(config))
            })
        }
    }
}
```

### Use Cases

```kotlin
// Inject use cases
val signInUseCase: SignInUseCase by inject()
val uploadFileUseCase: UploadFileUseCase by inject()
val downloadFileUseCase: DownloadFileUseCase by inject()

// Sign in
val config = DriveAuthConfig(
    clientId = "YOUR_CLIENT_ID",
    scopes = DriveScopes.fullAccess
)
val result = signInUseCase(config)

// Upload file
val uploadResult = uploadFileUseCase(
    fileName = "photo.jpg",
    mimeType = "image/jpeg",
    content = imageBytes,
    config = UploadConfig(parentFolderId = "folder_id")
)

// Download file
val bytes = downloadFileUseCase("file_id")
```

### Progress Tracking

```kotlin
// Upload with progress
uploadFileWithProgressUseCase(fileName, mimeType, content, config)
    .collect { result ->
        when (result) {
            is DriveResult.Success -> {
                val progress = result.data
                updateProgressBar(progress.percentComplete)
            }
            is DriveResult.Failure -> showError(result.message)
        }
    }

// Download with progress
downloadFileWithProgressUseCase(fileId)
    .collect { result ->
        when (result) {
            is DriveResult.Success -> {
                val progress = result.data
                if (progress.isComplete) {
                    saveFile(progress.data!!)
                } else {
                    updateProgressBar(progress.percentComplete)
                }
            }
            is DriveResult.Failure -> showError(result.message)
        }
    }
```

### File Operations

```kotlin
val repository: GoogleDriveRepository by inject()

// List files
val files = repository.listFiles(DriveFileQuery(
    parentFolderId = "root",
    mimeTypes = listOf(DriveMimeTypes.IMAGE_JPEG, DriveMimeTypes.IMAGE_PNG),
    pageSize = 50
))

// Search files
val searchResults = repository.searchFiles("vacation photos")

// Create folder
val folder = repository.createFolder("My App Data")

// Get or create app folder
val appFolder = repository.getOrCreateAppFolder("EcoTrackPlus")

// Move file
repository.moveFile(fileId = "file_123", newParentId = "folder_456")

// Copy file
repository.copyFile(fileId = "file_123", newName = "Copy of Document")

// Delete file (to trash)
repository.deleteFile(fileId = "file_123", permanent = false)

// Get storage quota
val quota = repository.getStorageQuota()
println("Used: ${quota.usage} / ${quota.limit}")
```

## MVI Contract

### State
```kotlin
data class DriveState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val user: DriveUser? = null,
    val files: List<DriveFile> = emptyList(),
    val currentFolder: DriveFolder? = null,
    val uploadProgress: UploadProgress? = null,
    val downloadProgress: DownloadProgress? = null,
    val storageQuota: DriveQuota? = null,
    val error: String? = null,
)
```

### Intents
```kotlin
sealed interface DriveIntent {
    data class SignIn(val config: DriveAuthConfig) : DriveIntent
    data object SignOut : DriveIntent
    data class ListFiles(val query: DriveFileQuery) : DriveIntent
    data class UploadFile(val fileName: String, val mimeType: String, val content: ByteArray, val config: UploadConfig) : DriveIntent
    data class DownloadFile(val fileId: String) : DriveIntent
    data class DeleteFile(val fileId: String, val permanent: Boolean) : DriveIntent
    // ... more intents
}
```

### Effects
```kotlin
sealed interface DriveEffect {
    data class SignInSuccess(val user: DriveUser) : DriveEffect
    data object SignOutSuccess : DriveEffect
    data class FileUploaded(val file: DriveFile) : DriveEffect
    data class FileDownloaded(val fileId: String, val data: ByteArray) : DriveEffect
    data class ShowError(val message: String) : DriveEffect
    // ... more effects
}
```

## Dependencies

This module uses:
- **Ktor**: HTTP client for REST API calls
- **Kotlinx Serialization**: JSON parsing
- **Kotlinx Coroutines**: Async operations
- **Koin**: Dependency injection
- **DataStore** (Android): Secure token storage
- **Credential Manager** (Android): Modern authentication
- **Google Drive SDK** (Android): Native Drive operations

## Migration from GoogleSignInAccount

This module replaces the deprecated `GoogleSignInAccount` API with:

| Old (Deprecated) | New (This Module) |
|------------------|-------------------|
| `GoogleSignInAccount` | `DriveAuthProvider` + `DriveUser` |
| `GoogleSignInClient.signIn()` | `DriveAuthProvider.signIn(config)` |
| `GoogleSignIn.getLastSignedInAccount()` | `DriveAuthProvider.restorePreviousSignIn()` |
| `AndroidHttp.newCompatibleTransport()` | `NetHttpTransport()` |

## Error Handling

All operations return `DriveResult<T>`:

```kotlin
sealed interface DriveResult<out T> {
    data class Success<T>(val data: T) : DriveResult<T>
    data class Failure(
        val error: DriveError,
        val message: String,
        val cause: Throwable? = null
    ) : DriveResult<Nothing>
}

enum class DriveError {
    NOT_AUTHENTICATED,
    AUTHENTICATION_FAILED,
    NETWORK_ERROR,
    FILE_NOT_FOUND,
    PERMISSION_DENIED,
    QUOTA_EXCEEDED,
    UPLOAD_FAILED,
    DOWNLOAD_FAILED,
    INVALID_REQUEST,
    RATE_LIMITED,
    UNKNOWN
}
```

## License

Apache License 2.0
