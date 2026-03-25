package com.mmk.ecotrackplus.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.mmk.ecotrackplus.domain.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Firebase Authentication session manager.
 * Handles user authentication state and provides reactive user updates.
 *
 * Supports:
 * - Anonymous authentication (for guest mode)
 * - Email/password authentication
 * - Auth state observation via Flow
 */
class AuthSessionManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
    /**
     * Returns the currently authenticated user, or null if not signed in.
     */
    val currentUser: User?
        get() = auth.currentUser?.toDomainUser()

    /**
     * Returns the current user ID, or null if not signed in.
     */
    val currentUserId: String?
        get() = auth.currentUser?.uid

    /**
     * Returns true if a user is currently signed in.
     */
    val isSignedIn: Boolean
        get() = auth.currentUser != null

    /**
     * Returns true if the current user is anonymous (guest mode).
     */
    val isAnonymous: Boolean
        get() = auth.currentUser?.isAnonymous == true

    /**
     * Observes authentication state changes as a [Flow].
     * Emits the current user whenever auth state changes.
     */
    fun observeAuthState(): Flow<User?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toDomainUser())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Signs in anonymously for guest mode.
     * Creates a temporary account that can be upgraded later.
     */
    suspend fun signInAnonymously(): Result<User> = runCatching {
        val result = auth.signInAnonymously().await()
        result.user?.toDomainUser() ?: error("Sign in failed: no user returned")
    }

    /**
     * Signs in with email and password.
     */
    suspend fun signInWithEmail(email: String, password: String): Result<User> = runCatching {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        result.user?.toDomainUser() ?: error("Sign in failed: no user returned")
    }

    /**
     * Creates a new account with email and password.
     */
    suspend fun createAccount(email: String, password: String): Result<User> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        result.user?.toDomainUser() ?: error("Account creation failed: no user returned")
    }

    /**
     * Sends a password reset email to the specified address.
     */
    suspend fun sendPasswordResetEmail(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email).await()
    }

    /**
     * Signs out the current user.
     */
    fun signOut() {
        auth.signOut()
    }

    /**
     * Links an anonymous account to an email/password credential.
     * Preserves the user's data when upgrading from guest mode.
     */
    suspend fun linkAnonymousToEmail(email: String, password: String): Result<User> = runCatching {
        val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, password)
        val result = auth.currentUser?.linkWithCredential(credential)?.await()
        result?.user?.toDomainUser() ?: error("Account linking failed")
    }

    /**
     * Deletes the current user account.
     * Use with caution - this is irreversible.
     */
    suspend fun deleteAccount(): Result<Unit> = runCatching {
        auth.currentUser?.delete()?.await() ?: error("No user to delete")
    }

    /**
     * Refreshes the user's ID token.
     * Useful for ensuring fresh authentication before sensitive operations.
     */
    suspend fun refreshToken(): Result<String> = runCatching {
        val result = auth.currentUser?.getIdToken(true)?.await()
        result?.token ?: error("Failed to refresh token")
    }

    /**
     * Converts a Firebase user to our domain User model.
     */
    private fun FirebaseUser.toDomainUser(): User = User(
        id = uid,
        displayName = displayName ?: email?.substringBefore("@") ?: "User",
        email = email,
        photoUrl = photoUrl?.toString(),
        isAnonymous = isAnonymous,
        joinedAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
    )
}

/**
 * Sealed class representing authentication states for UI.
 */
sealed class AuthState {
    /** User is signed in and authenticated */
    data class Authenticated(val user: User) : AuthState()
    
    /** User is signed in anonymously (guest mode) */
    data class Guest(val user: User) : AuthState()
    
    /** No user is signed in */
    data object Unauthenticated : AuthState()
    
    /** Authentication state is being determined */
    data object Loading : AuthState()
    
    /** Authentication error occurred */
    data class Error(val message: String) : AuthState()
}
