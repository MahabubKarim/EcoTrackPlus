package com.mmk.googledrive.presentation

import com.mmk.googledrive.domain.model.*
import com.mmk.googledrive.domain.usecase.*
import com.mmk.googledrive.presentation.mvi.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/**
 * ViewModel for Google Drive operations following MVI architecture.
 * 
 * This ViewModel:
 * - Holds the single source of truth for UI state
 * - Processes user intents and updates state accordingly
 * - Emits one-time effects for navigation/toasts/etc.
 * - Is platform-agnostic and can be used across all KMP targets
 */
class GoogleDriveViewModel(
    private val signInUseCase: SignInUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val restorePreviousSignInUseCase: RestorePreviousSignInUseCase,
    private val listFilesUseCase: ListFilesUseCase,
    private val getFileUseCase: GetFileUseCase,
    private val uploadFileUseCase: UploadFileUseCase,
    private val uploadFileWithProgressUseCase: UploadFileWithProgressUseCase,
    private val downloadFileUseCase: DownloadFileUseCase,
    private val downloadFileWithProgressUseCase: DownloadFileWithProgressUseCase,
    private val deleteFileUseCase: DeleteFileUseCase,
    private val updateFileUseCase: UpdateFileUseCase,
    private val moveFileUseCase: MoveFileUseCase,
    private val copyFileUseCase: CopyFileUseCase,
    private val createFolderUseCase: CreateFolderUseCase,
    private val getStorageQuotaUseCase: GetStorageQuotaUseCase,
    private val searchFilesUseCase: SearchFilesUseCase,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    // State management
    private val _state = MutableStateFlow(DriveState())
    val state: StateFlow<DriveState> = _state.asStateFlow()
    
    // Effect channel for one-time events
    private val _effects = MutableSharedFlow<DriveEffect>(extraBufferCapacity = 64)
    val effects: SharedFlow<DriveEffect> = _effects.asSharedFlow()
    
    // Current operation job for cancellation
    private var currentOperationJob: Job? = null
    
    // Folder navigation stack
    private val folderStack = mutableListOf<DriveFolder?>()
    
    // Current query for pagination
    private var currentQuery: DriveFileQuery = DriveFileQuery()
    
    init {
        // Observe authentication state changes
        observeAuthState()
    }
    
    /**
     * Process a user intent.
     * This is the main entry point for all user actions.
     */
    fun handleIntent(intent: DriveIntent) {
        when (intent) {
            // Authentication
            is DriveIntent.SignIn -> handleSignIn(intent.config)
            is DriveIntent.SignOut -> handleSignOut()
            is DriveIntent.RestorePreviousSignIn -> handleRestorePreviousSignIn()
            
            // File operations
            is DriveIntent.LoadFiles -> handleLoadFiles(intent.query)
            is DriveIntent.LoadMoreFiles -> handleLoadMoreFiles()
            is DriveIntent.NavigateToFolder -> handleNavigateToFolder(intent.folder)
            is DriveIntent.NavigateUp -> handleNavigateUp()
            is DriveIntent.RefreshFiles -> handleRefreshFiles()
            is DriveIntent.UploadFile -> handleUploadFile(intent)
            is DriveIntent.DownloadFile -> handleDownloadFile(intent.fileId)
            is DriveIntent.DeleteFile -> handleDeleteFile(intent.fileId, intent.permanent)
            is DriveIntent.DeleteSelectedFiles -> handleDeleteSelectedFiles(intent.permanent)
            is DriveIntent.UpdateFile -> handleUpdateFile(intent)
            is DriveIntent.MoveFile -> handleMoveFile(intent.fileId, intent.newParentId)
            is DriveIntent.CopyFile -> handleCopyFile(intent)
            
            // Folder operations
            is DriveIntent.CreateFolder -> handleCreateFolder(intent.name, intent.parentFolderId)
            
            // Selection
            is DriveIntent.ToggleFileSelection -> handleToggleFileSelection(intent.fileId)
            is DriveIntent.SelectAllFiles -> handleSelectAllFiles()
            is DriveIntent.ClearSelection -> handleClearSelection()
            
            // Search
            is DriveIntent.SearchFiles -> handleSearchFiles(intent.searchTerm, intent.mimeTypes)
            
            // Storage
            is DriveIntent.LoadStorageQuota -> handleLoadStorageQuota()
            
            // Error handling
            is DriveIntent.ClearError -> handleClearError()
            is DriveIntent.CancelOperation -> handleCancelOperation()
        }
    }
    
    // ============================================================
    // Authentication Handlers
    // ============================================================
    
    private fun observeAuthState() {
        coroutineScope.launch {
            observeAuthStateUseCase().collect { authState ->
                updateState { copy(authState = authState) }
                
                when (authState) {
                    is AuthState.Authenticated -> {
                        updateState { copy(user = authState.user) }
                    }
                    is AuthState.NotAuthenticated -> {
                        updateState { copy(user = null, files = emptyList()) }
                    }
                    is AuthState.Error -> {
                        updateState { 
                            copy(
                                error = DriveError.AUTHENTICATION_FAILED,
                                errorMessage = authState.message
                            ) 
                        }
                    }
                    else -> { /* Authenticating state, no action needed */ }
                }
            }
        }
    }
    
    private fun handleSignIn(config: DriveAuthConfig) {
        coroutineScope.launch {
            updateState { copy(isLoading = true, authState = AuthState.Authenticating) }
            
            signInUseCase(config)
                .onSuccess { user ->
                    updateState { 
                        copy(
                            isLoading = false,
                            user = user,
                            authState = AuthState.Authenticated(
                                user = user,
                                tokens = DriveAuthTokens(
                                    accessToken = "",
                                    refreshToken = null,
                                    expiresInSeconds = null,
                                    scope = config.scopes.joinToString(" ")
                                )
                            )
                        ) 
                    }
                    // Auto-load files after sign in
                    handleIntent(DriveIntent.LoadFiles())
                    handleIntent(DriveIntent.LoadStorageQuota)
                    emitEffect(DriveEffect.SignInSuccess(user))
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            authState = AuthState.Error(message),
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleSignOut() {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            signOutUseCase()
                .onSuccess {
                    updateState { 
                        DriveState() // Reset to initial state
                    }
                    folderStack.clear()
                    emitEffect(DriveEffect.SignOutSuccess)
                    emitEffect(DriveEffect.NavigateAfterSignOut)
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleRestorePreviousSignIn() {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            restorePreviousSignInUseCase()
                .onSuccess { user ->
                    updateState { copy(isLoading = false, user = user) }
                    // Auto-load files after restore
                    handleIntent(DriveIntent.LoadFiles())
                    handleIntent(DriveIntent.LoadStorageQuota)
                }
                .onFailure { _, _, _ ->
                    // Silent failure - user just needs to sign in
                    updateState { copy(isLoading = false) }
                }
        }
    }
    
    // ============================================================
    // File Operation Handlers
    // ============================================================
    
    private fun handleLoadFiles(query: DriveFileQuery) {
        currentQuery = query
        
        coroutineScope.launch {
            updateState { copy(isLoadingFiles = true, files = emptyList()) }
            
            listFilesUseCase(query)
                .onSuccess { result ->
                    updateState { 
                        copy(
                            isLoadingFiles = false,
                            files = result.files,
                            hasMoreFiles = result.hasMorePages,
                            nextPageToken = result.nextPageToken
                        ) 
                    }
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoadingFiles = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleLoadMoreFiles() {
        val pageToken = _state.value.nextPageToken ?: return
        if (_state.value.isLoadingFiles) return
        
        coroutineScope.launch {
            updateState { copy(isLoadingFiles = true) }
            
            val query = currentQuery.copy(pageToken = pageToken)
            listFilesUseCase(query)
                .onSuccess { result ->
                    updateState { 
                        copy(
                            isLoadingFiles = false,
                            files = files + result.files,
                            hasMoreFiles = result.hasMorePages,
                            nextPageToken = result.nextPageToken
                        ) 
                    }
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoadingFiles = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                }
        }
    }
    
    private fun handleNavigateToFolder(folder: DriveFolder) {
        folderStack.add(_state.value.currentFolder)
        updateState { copy(currentFolder = folder) }
        
        handleIntent(
            DriveIntent.LoadFiles(
                DriveFileQuery(parentFolderId = folder.id)
            )
        )
    }
    
    private fun handleNavigateUp() {
        if (folderStack.isEmpty()) return
        
        val parentFolder = folderStack.removeAt(folderStack.lastIndex)
        updateState { copy(currentFolder = parentFolder) }
        
        handleIntent(
            DriveIntent.LoadFiles(
                DriveFileQuery(parentFolderId = parentFolder?.id)
            )
        )
    }
    
    private fun handleRefreshFiles() {
        handleIntent(DriveIntent.LoadFiles(currentQuery.copy(pageToken = null)))
    }
    
    private fun handleUploadFile(intent: DriveIntent.UploadFile) {
        currentOperationJob = coroutineScope.launch {
            updateState { copy(isUploading = true, uploadProgress = null) }
            
            // Use progress tracking for files > 1MB
            if (intent.content.size > 1_000_000) {
                uploadFileWithProgressUseCase(
                    intent.fileName,
                    intent.mimeType,
                    intent.content,
                    intent.config
                ).collect { result ->
                    result
                        .onSuccess { progress ->
                            updateState { copy(uploadProgress = progress) }
                            
                            if (progress.isComplete) {
                                // Fetch the uploaded file details
                                handleUploadComplete(intent)
                            }
                        }
                        .onFailure { error, message, _ ->
                            updateState { 
                                copy(
                                    isUploading = false,
                                    uploadProgress = null,
                                    error = error,
                                    errorMessage = message
                                ) 
                            }
                            emitEffect(DriveEffect.ShowError(error, message))
                        }
                }
            } else {
                // Simple upload for small files
                uploadFileUseCase(intent.fileName, intent.mimeType, intent.content, intent.config)
                    .onSuccess { file ->
                        updateState { 
                            copy(
                                isUploading = false,
                                uploadProgress = null,
                                lastUploadedFile = file,
                                files = listOf(file) + files
                            ) 
                        }
                        emitEffect(DriveEffect.FileUploaded(file))
                        emitEffect(DriveEffect.ShowToast("File uploaded: ${file.name}"))
                    }
                    .onFailure { error, message, _ ->
                        updateState { 
                            copy(
                                isUploading = false,
                                uploadProgress = null,
                                error = error,
                                errorMessage = message
                            ) 
                        }
                        emitEffect(DriveEffect.ShowError(error, message))
                    }
            }
        }
    }
    
    private suspend fun handleUploadComplete(intent: DriveIntent.UploadFile) {
        // Re-fetch file list to get the uploaded file
        listFilesUseCase(currentQuery.copy(pageToken = null))
            .onSuccess { result ->
                val uploadedFile = result.files.firstOrNull { it.name == intent.fileName }
                updateState { 
                    copy(
                        isUploading = false,
                        uploadProgress = null,
                        lastUploadedFile = uploadedFile,
                        files = result.files
                    ) 
                }
                uploadedFile?.let { 
                    emitEffect(DriveEffect.FileUploaded(it))
                    emitEffect(DriveEffect.ShowToast("File uploaded: ${it.name}"))
                }
            }
    }
    
    private fun handleDownloadFile(fileId: String) {
        currentOperationJob = coroutineScope.launch {
            updateState { copy(isDownloading = true, downloadProgress = null) }
            
            downloadFileUseCase(fileId)
                .onSuccess { content ->
                    updateState { 
                        copy(
                            isDownloading = false,
                            downloadProgress = null,
                            lastDownloadedContent = content
                        ) 
                    }
                    emitEffect(DriveEffect.FileDownloaded(fileId, content))
                    emitEffect(DriveEffect.ShowToast("File downloaded successfully"))
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isDownloading = false,
                            downloadProgress = null,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleDeleteFile(fileId: String, permanent: Boolean) {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            deleteFileUseCase(fileId, permanent)
                .onSuccess {
                    updateState { 
                        copy(
                            isLoading = false,
                            files = files.filterNot { it.id == fileId },
                            selectedFiles = selectedFiles - fileId
                        ) 
                    }
                    emitEffect(DriveEffect.FileDeleted(fileId))
                    emitEffect(DriveEffect.ShowToast("File deleted"))
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleDeleteSelectedFiles(permanent: Boolean) {
        val selectedIds = _state.value.selectedFiles.toList()
        if (selectedIds.isEmpty()) return
        
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            var successCount = 0
            var failCount = 0
            
            selectedIds.forEach { fileId ->
                deleteFileUseCase(fileId, permanent)
                    .onSuccess { successCount++ }
                    .onFailure { _, _, _ -> failCount++ }
            }
            
            updateState { 
                copy(
                    isLoading = false,
                    files = files.filterNot { it.id in selectedIds },
                    selectedFiles = emptySet()
                ) 
            }
            
            if (successCount > 0) {
                emitEffect(DriveEffect.FilesDeleted(selectedIds))
                emitEffect(DriveEffect.ShowToast("$successCount file(s) deleted"))
            }
            
            if (failCount > 0) {
                emitEffect(DriveEffect.ShowToast("Failed to delete $failCount file(s)"))
            }
        }
    }
    
    private fun handleUpdateFile(intent: DriveIntent.UpdateFile) {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            updateFileUseCase(intent.fileId, intent.name, intent.description, intent.starred)
                .onSuccess { file ->
                    updateState { 
                        copy(
                            isLoading = false,
                            files = files.map { if (it.id == file.id) file else it }
                        ) 
                    }
                    emitEffect(DriveEffect.FileUpdated(file))
                    emitEffect(DriveEffect.ShowToast("File updated"))
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleMoveFile(fileId: String, newParentId: String) {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            moveFileUseCase(fileId, newParentId)
                .onSuccess { file ->
                    updateState { 
                        copy(
                            isLoading = false,
                            files = files.filterNot { it.id == fileId }
                        ) 
                    }
                    emitEffect(DriveEffect.FileUpdated(file))
                    emitEffect(DriveEffect.ShowToast("File moved"))
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    private fun handleCopyFile(intent: DriveIntent.CopyFile) {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            copyFileUseCase(intent.fileId, intent.newName, intent.parentFolderId)
                .onSuccess { file ->
                    updateState { 
                        copy(
                            isLoading = false,
                            files = listOf(file) + files
                        ) 
                    }
                    emitEffect(DriveEffect.FileUploaded(file))
                    emitEffect(DriveEffect.ShowToast("File copied"))
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    // ============================================================
    // Folder Operation Handlers
    // ============================================================
    
    private fun handleCreateFolder(name: String, parentFolderId: String?) {
        coroutineScope.launch {
            updateState { copy(isLoading = true) }
            
            createFolderUseCase(name, parentFolderId)
                .onSuccess { folder ->
                    updateState { copy(isLoading = false) }
                    emitEffect(DriveEffect.FolderCreated(folder))
                    emitEffect(DriveEffect.ShowToast("Folder created: ${folder.name}"))
                    // Refresh file list
                    handleIntent(DriveIntent.RefreshFiles)
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoading = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    // ============================================================
    // Selection Handlers
    // ============================================================
    
    private fun handleToggleFileSelection(fileId: String) {
        updateState {
            copy(
                selectedFiles = if (fileId in selectedFiles) {
                    selectedFiles - fileId
                } else {
                    selectedFiles + fileId
                }
            )
        }
    }
    
    private fun handleSelectAllFiles() {
        updateState {
            copy(selectedFiles = files.map { it.id }.toSet())
        }
    }
    
    private fun handleClearSelection() {
        updateState { copy(selectedFiles = emptySet()) }
    }
    
    // ============================================================
    // Search Handler
    // ============================================================
    
    private fun handleSearchFiles(searchTerm: String, mimeTypes: List<String>) {
        coroutineScope.launch {
            updateState { copy(isLoadingFiles = true) }
            
            searchFilesUseCase(searchTerm, mimeTypes)
                .onSuccess { files ->
                    updateState { 
                        copy(
                            isLoadingFiles = false,
                            files = files,
                            hasMoreFiles = false,
                            nextPageToken = null
                        ) 
                    }
                }
                .onFailure { error, message, _ ->
                    updateState { 
                        copy(
                            isLoadingFiles = false,
                            error = error,
                            errorMessage = message
                        ) 
                    }
                    emitEffect(DriveEffect.ShowError(error, message))
                }
        }
    }
    
    // ============================================================
    // Storage Handler
    // ============================================================
    
    private fun handleLoadStorageQuota() {
        coroutineScope.launch {
            getStorageQuotaUseCase()
                .onSuccess { quota ->
                    updateState { copy(storageQuota = quota) }
                }
        }
    }
    
    // ============================================================
    // Error Handlers
    // ============================================================
    
    private fun handleClearError() {
        updateState { copy(error = null, errorMessage = null) }
    }
    
    private fun handleCancelOperation() {
        currentOperationJob?.cancel()
        updateState { 
            copy(
                isUploading = false,
                isDownloading = false,
                uploadProgress = null,
                downloadProgress = null
            ) 
        }
    }
    
    // ============================================================
    // Utility Methods
    // ============================================================
    
    private inline fun updateState(update: DriveState.() -> DriveState) {
        _state.update { it.update() }
    }
    
    private fun emitEffect(effect: DriveEffect) {
        coroutineScope.launch {
            _effects.emit(effect)
        }
    }
    
    /**
     * Clean up resources when ViewModel is no longer needed.
     */
    fun onCleared() {
        coroutineScope.cancel()
    }
}
