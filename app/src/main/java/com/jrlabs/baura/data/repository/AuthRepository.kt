package com.jrlabs.baura.data.repository

import com.google.firebase.auth.FirebaseUser
import com.jrlabs.baura.data.remote.AuthService
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AuthRepository - Authentication repository
 * Abstracts auth operations for ViewModels
 */
@Singleton
class AuthRepository @Inject constructor(
    private val authService: AuthService
) {
    val currentUser: FirebaseUser?
        get() = authService.currentUser

    val isAuthenticated: Boolean
        get() = authService.isAuthenticated

    val currentUserId: String?
        get() = authService.currentUserId

    val authStateFlow: Flow<FirebaseUser?>
        get() = authService.authStateFlow

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return authService.signInWithEmail(email, password)
    }

    suspend fun createUserWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<FirebaseUser> {
        return authService.createUserWithEmail(email, password, displayName)
    }

    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return authService.signInWithGoogle(idToken)
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return authService.sendPasswordResetEmail(email)
    }

    fun signOut() {
        authService.signOut()
    }

    suspend fun deleteAccount(): Result<Unit> {
        return authService.deleteAccount()
    }
}
