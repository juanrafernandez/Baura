package com.jrlabs.baura.ui.screens.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.remote.GoogleSignInHelper
import com.jrlabs.baura.data.repository.AuthRepository
import com.jrlabs.baura.utils.LoginRateLimiter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * AuthViewModel - Handles authentication state and operations
 * Equivalent to AuthViewModel.swift
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val authRepository: AuthRepository,
    private val googleSignInHelper: GoogleSignInHelper,
    private val loginRateLimiter: LoginRateLimiter,
    private val dailyPerfumeStore: com.jrlabs.baura.domain.home.DailyPerfumeStore,
    private val recentPerfumesStore: com.jrlabs.baura.domain.search.RecentPerfumesStore
) : ViewModel() {

    // Initialize with SYNCHRONOUS check of current auth state (instant, no async wait)
    private val _authState = MutableStateFlow(
        AuthState(
            isAuthenticated = authRepository.isAuthenticated,
            userId = authRepository.currentUserId,
            userEmail = authRepository.currentUser?.email,
            isLoading = false  // Start with false - we already know the auth state!
        )
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    /** Rate limiter state exposed for UI */
    val isRateLimited: StateFlow<Boolean> = loginRateLimiter.isLocked
    val remainingLockTime: StateFlow<Long> = loginRateLimiter.remainingLockTime

    init {
        observeAuthState()
    }

    /** Get formatted remaining time for UI display */
    fun getFormattedLockTime(): String = loginRateLimiter.formatRemainingTime(remainingLockTime.value)

    /** Get rate limit status message */
    fun getRateLimitMessage(): String = loginRateLimiter.getStatusMessage()

    private fun observeAuthState() {
        viewModelScope.launch {
            authRepository.authStateFlow.collect { user ->
                _authState.update { state ->
                    state.copy(
                        isAuthenticated = user != null,
                        userId = user?.uid,
                        userEmail = user?.email,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            // Check rate limit before attempting login
            val (canAttempt, waitSeconds) = loginRateLimiter.canAttemptLogin(email)
            if (!canAttempt) {
                _authState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = "Demasiados intentos. Espera ${loginRateLimiter.formatRemainingTime(waitSeconds)} antes de volver a intentar."
                    )
                }
                return@launch
            }

            _authState.update { it.copy(isLoading = true, error = null) }

            authRepository.signInWithEmail(email, password)
                .onSuccess {
                    // Record successful login - resets the counter
                    loginRateLimiter.recordSuccessfulLogin(email)
                    _authState.update { state ->
                        state.copy(isLoading = false, error = null)
                    }
                }
                .onFailure { exception ->
                    // Record failed attempt - may trigger rate limiting
                    val delaySeconds = loginRateLimiter.recordFailedAttempt(email)
                    val errorMessage = if (delaySeconds > 0) {
                        "Credenciales incorrectas. Espera ${loginRateLimiter.formatRemainingTime(delaySeconds)} antes de volver a intentar."
                    } else {
                        exception.message ?: "Login failed"
                    }
                    _authState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = errorMessage
                        )
                    }
                }
        }
    }

    fun createAccount(email: String, password: String, displayName: String) {
        // Mismos requisitos que la lista del registro (el botón ya no se activa sin ellos)
        if (!com.jrlabs.baura.utils.PasswordRules.isValid(password)) {
            _authState.update { it.copy(error = passwordError(password)) }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }

            authRepository.createUserWithEmail(email, password, displayName)
                .onSuccess {
                    _authState.update { state ->
                        state.copy(isLoading = false, error = null)
                    }
                }
                .onFailure { exception ->
                    _authState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = exception.message ?: "Registration failed"
                        )
                    }
                }
        }
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }

            authRepository.signInWithGoogle(idToken)
                .onSuccess {
                    _authState.update { state ->
                        state.copy(isLoading = false, error = null)
                    }
                }
                .onFailure { exception ->
                    _authState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = exception.message ?: "Google sign in failed"
                        )
                    }
                }
        }
    }

    /**
     * Initiates Google Sign-In flow using Credential Manager
     * This needs to be called with an Activity context
     */
    fun initiateGoogleSignIn(activityContext: Context) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }

            googleSignInHelper.signIn(activityContext)
                .onSuccess { idToken ->
                    // Now sign in to Firebase with the obtained token
                    authRepository.signInWithGoogle(idToken)
                        .onSuccess {
                            _authState.update { state ->
                                state.copy(isLoading = false, error = null)
                            }
                        }
                        .onFailure { exception ->
                            _authState.update { state ->
                                state.copy(
                                    isLoading = false,
                                    error = exception.message ?: "Error al iniciar sesion con Google"
                                )
                            }
                        }
                }
                .onFailure { exception ->
                    _authState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = exception.message ?: "Error al iniciar sesion con Google"
                        )
                    }
                }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }

            authRepository.sendPasswordResetEmail(email)
                .onSuccess {
                    _authState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = null,
                            passwordResetSent = true
                        )
                    }
                }
                .onFailure { exception ->
                    _authState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = exception.message ?: "Failed to send reset email"
                        )
                    }
                }
        }
    }

    /** El mensaje del primer requisito que no cumple (CredentialsValidator.validatePassword en iOS) */
    private fun passwordError(password: String): String {
        val rules = com.jrlabs.baura.utils.PasswordRules
        return when {
            password.length > rules.MAX_LENGTH -> context.getString(com.jrlabs.baura.R.string.password_err_too_long)
            else -> when (rules.firstUnmet(password)) {
                com.jrlabs.baura.utils.PasswordRules.Requirement.UPPERCASE -> context.getString(com.jrlabs.baura.R.string.password_err_uppercase)
                com.jrlabs.baura.utils.PasswordRules.Requirement.LOWERCASE -> context.getString(com.jrlabs.baura.R.string.password_err_lowercase)
                com.jrlabs.baura.utils.PasswordRules.Requirement.NUMBER -> context.getString(com.jrlabs.baura.R.string.password_err_number)
                else -> context.getString(com.jrlabs.baura.R.string.password_err_length, rules.MIN_LENGTH)
            }
        }
    }

    fun signOut() {
        authRepository.signOut()
        // El perfume del día fijado y las reacciones de hoy no pasan a la siguiente cuenta (como iOS)
        dailyPerfumeStore.clearAll()
        recentPerfumesStore.clearAll()
    }

    fun clearError() {
        _authState.update { it.copy(error = null) }
    }

    fun clearPasswordResetSent() {
        _authState.update { it.copy(passwordResetSent = false) }
    }
}

/**
 * Authentication state
 */
data class AuthState(
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = true,
    val userId: String? = null,
    val userEmail: String? = null,
    val error: String? = null,
    val passwordResetSent: Boolean = false
)
