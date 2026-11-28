package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.model.User
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AuthService - Handles authentication operations
 * Equivalent to AuthService.swift
 */
@Singleton
class AuthService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    /**
     * Current Firebase user
     */
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Check if user is authenticated
     */
    val isAuthenticated: Boolean
        get() = currentUser != null

    /**
     * Current user ID
     */
    val currentUserId: String?
        get() = currentUser?.uid

    /**
     * Auth state changes as Flow
     */
    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    // MARK: - Email/Password Authentication

    /**
     * Sign in with email and password
     */
    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            AppLogger.Auth.loginAttempt("email")
            val result = auth.signInWithEmailAndPassword(email, password).await()
            result.user?.let {
                AppLogger.Auth.loginSuccess(it.uid)
                Result.success(it)
            } ?: Result.failure(Exception("No user returned"))
        } catch (e: Exception) {
            AppLogger.Auth.loginFailed(e.message ?: "Unknown error")
            Result.failure(e)
        }
    }

    /**
     * Create new user with email and password
     */
    suspend fun createUserWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<FirebaseUser> {
        return try {
            AppLogger.Auth.loginAttempt("email-register")
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            result.user?.let { firebaseUser ->
                // Create user document in Firestore
                createUserDocument(firebaseUser.uid, email, displayName)
                AppLogger.Auth.loginSuccess(firebaseUser.uid)
                Result.success(firebaseUser)
            } ?: Result.failure(Exception("No user returned"))
        } catch (e: Exception) {
            AppLogger.Auth.loginFailed(e.message ?: "Unknown error")
            Result.failure(e)
        }
    }

    /**
     * Send password reset email
     */
    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // MARK: - Google Sign-In

    /**
     * Sign in with Google credential
     */
    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return try {
            AppLogger.Auth.loginAttempt("google")
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            result.user?.let { firebaseUser ->
                // Create user document if new user
                if (result.additionalUserInfo?.isNewUser == true) {
                    createUserDocument(
                        firebaseUser.uid,
                        firebaseUser.email ?: "",
                        firebaseUser.displayName ?: "",
                        firebaseUser.photoUrl?.toString()
                    )
                }
                AppLogger.Auth.loginSuccess(firebaseUser.uid)
                Result.success(firebaseUser)
            } ?: Result.failure(Exception("No user returned"))
        } catch (e: Exception) {
            AppLogger.Auth.loginFailed(e.message ?: "Unknown error")
            Result.failure(e)
        }
    }

    // MARK: - Sign Out

    /**
     * Sign out current user
     */
    fun signOut() {
        AppLogger.Auth.logout()
        auth.signOut()
    }

    // MARK: - Account Management

    /**
     * Delete current user account
     */
    suspend fun deleteAccount(): Result<Unit> {
        return try {
            val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

            // Delete user data from Firestore
            deleteUserData(userId)

            // Delete Firebase Auth user
            currentUser?.delete()?.await()

            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Auth.error("Delete account failed", e)
            Result.failure(e)
        }
    }

    // MARK: - Private Methods

    private suspend fun createUserDocument(
        userId: String,
        email: String,
        displayName: String,
        photoUrl: String? = null
    ) {
        val user = User(
            id = userId,
            email = email,
            displayName = displayName,
            photoURL = photoUrl,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        firestore.collection(COLLECTION_USERS)
            .document(userId)
            .set(user)
            .await()
    }

    private suspend fun deleteUserData(userId: String) {
        val userRef = firestore.collection(COLLECTION_USERS).document(userId)

        // Delete subcollections
        val subcollections = listOf("profiles", "wishlist", "tried_perfumes")
        subcollections.forEach { subcollection ->
            val docs = userRef.collection(subcollection).get().await()
            docs.documents.forEach { it.reference.delete().await() }
        }

        // Delete user document
        userRef.delete().await()
    }

    companion object {
        private const val COLLECTION_USERS = "users"
    }
}
