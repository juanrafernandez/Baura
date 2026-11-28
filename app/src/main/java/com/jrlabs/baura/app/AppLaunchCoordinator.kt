package com.jrlabs.baura.app

import com.jrlabs.baura.data.local.OnboardingManager
import com.jrlabs.baura.data.local.OnboardingType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Launch Phase - equivalent to LaunchPhase enum in iOS
 * Fases del flujo de inicio de la app
 */
sealed class LaunchPhase {
    /** Splash animado en pantalla */
    data object Splash : LaunchPhase()

    /** Onboarding (primera vez o novedades) */
    data class Onboarding(val type: OnboardingType) : LaunchPhase()

    /** Pantalla de carga de datos (solo si splash ya terminó y datos no están listos) */
    data object Loading : LaunchPhase()

    /** App lista para usar */
    data object Ready : LaunchPhase()

    val debugDescription: String
        get() = when (this) {
            is Splash -> "splash"
            is Onboarding -> "onboarding(${type.name})"
            is Loading -> "loading"
            is Ready -> "ready"
        }
}

/**
 * Startup Progress - equivalent to StartupProgress in iOS
 */
enum class StartupProgress {
    INITIAL,
    LOADING_PERFUMES,
    LOADING_PROFILE,
    COMPLETE
}

/**
 * AppLaunchCoordinator - equivalent to AppLaunchCoordinator.swift
 * Coordina el flujo de inicio: Splash → Onboarding? → Loading? → Ready
 * Gestiona la carga de datos en paralelo con el splash
 */
@Singleton
class AppLaunchCoordinator @Inject constructor(
    private val onboardingManager: OnboardingManager
) {
    // Published State
    private val _currentPhase = MutableStateFlow<LaunchPhase>(LaunchPhase.Splash)
    val currentPhase: StateFlow<LaunchPhase> = _currentPhase.asStateFlow()

    private val _isDataLoaded = MutableStateFlow(false)
    val isDataLoaded: StateFlow<Boolean> = _isDataLoaded.asStateFlow()

    private val _loadingProgress = MutableStateFlow(StartupProgress.INITIAL)
    val loadingProgress: StateFlow<StartupProgress> = _loadingProgress.asStateFlow()

    // Private State
    private var splashAnimationComplete = false
    private var onboardingRequired: OnboardingType? = null
    private var hasStartedDataLoad = false

    /**
     * Initialize and check if onboarding is required
     */
    suspend fun initialize() {
        checkOnboardingRequirement()
    }

    /**
     * Llamar cuando el splash completa su animación
     */
    suspend fun splashAnimationDidComplete() {
        splashAnimationComplete = true
        evaluateNextPhase()
    }

    /**
     * Llamar cuando la carga de datos inicial completa
     */
    suspend fun dataLoadDidComplete() {
        _isDataLoaded.value = true
        evaluateNextPhase()
    }

    /**
     * Actualiza el progreso de carga
     */
    fun updateLoadingProgress(progress: StartupProgress) {
        _loadingProgress.value = progress
    }

    /**
     * Llamar cuando el usuario completa el onboarding
     */
    suspend fun onboardingDidComplete() {
        onboardingManager.markCompleted()
        onboardingRequired = null
        evaluateNextPhase()
    }

    /**
     * Forzar mostrar onboarding (ej: desde Settings)
     */
    fun showOnboarding(type: OnboardingType = OnboardingType.WHATS_NEW) {
        _currentPhase.value = LaunchPhase.Onboarding(type)
    }

    /**
     * Resetear el estado (útil para testing o logout)
     */
    suspend fun reset() {
        splashAnimationComplete = false
        _isDataLoaded.value = false
        hasStartedDataLoad = false
        _loadingProgress.value = StartupProgress.INITIAL
        checkOnboardingRequirement()
        _currentPhase.value = LaunchPhase.Splash
    }

    /**
     * Verifica si se necesita mostrar onboarding
     */
    private suspend fun checkOnboardingRequirement() {
        onboardingRequired = if (onboardingManager.shouldShowOnboarding()) {
            onboardingManager.getType()
        } else {
            null
        }
    }

    /**
     * Evalúa y transiciona a la siguiente fase según el estado actual
     *
     * Flujo de decisión:
     * 1. Si splash no ha terminado → quedarse en splash
     * 2. Si splash terminó y hay onboarding → mostrar onboarding
     * 3. Si splash terminó, no hay onboarding, pero datos no están listos → loading
     * 4. Si todo listo → ready
     */
    private fun evaluateNextPhase() {
        // Splash todavía en progreso
        if (!splashAnimationComplete) {
            return
        }

        // Splash completó, ¿necesitamos onboarding?
        onboardingRequired?.let { type ->
            transition(LaunchPhase.Onboarding(type))
            return
        }

        // No onboarding, ¿datos listos?
        if (_isDataLoaded.value) {
            transition(LaunchPhase.Ready)
        } else {
            transition(LaunchPhase.Loading)
        }
    }

    /**
     * Transiciona a una nueva fase
     */
    private fun transition(newPhase: LaunchPhase) {
        if (newPhase == _currentPhase.value) return
        _currentPhase.value = newPhase
    }
}
