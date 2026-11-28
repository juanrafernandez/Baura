package com.jrlabs.baura.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.ListenerRegistration
import com.jrlabs.baura.data.model.Family
import com.jrlabs.baura.data.remote.FamilyService
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * FamilyViewModel - Manages olfactory family data for the UI
 * Equivalent to FamilyViewModel.swift in iOS
 *
 * Features:
 * - Load and cache families
 * - Real-time updates via listener
 * - Helper methods for family lookup
 */
@HiltViewModel
class FamilyViewModel @Inject constructor(
    private val familyService: FamilyService
) : ViewModel() {

    companion object {
        private const val TAG = "FamilyViewModel"
    }

    private val _families = MutableStateFlow<List<Family>>(emptyList())
    val families: StateFlow<List<Family>> = _families.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    /**
     * Load initial family data
     */
    fun loadInitialData() {
        viewModelScope.launch {
            AppLogger.debug(TAG, "loadInitialData() called")
            _isLoading.value = true
            try {
                val loadedFamilies = familyService.fetchFamilies()
                _families.value = loadedFamilies
                AppLogger.info(TAG, "Families loaded successfully. Total: ${loadedFamilies.size}")

                // Log each family for debugging
                loadedFamilies.forEach { family ->
                    AppLogger.debug(TAG, "   - ${family.key}: ${family.name}")
                }

                // Start real-time listener
                startListeningToFamilies()
            } catch (e: Exception) {
                handleError("Error loading families: ${e.message}")
                AppLogger.error(TAG, "Failed to load families", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Start listening to family changes in real-time
     */
    private fun startListeningToFamilies() {
        // Remove previous listener if exists
        listenerRegistration?.remove()

        listenerRegistration = familyService.listenToFamiliesChanges { result ->
            viewModelScope.launch {
                result.fold(
                    onSuccess = { updatedFamilies ->
                        _families.value = updatedFamilies
                    },
                    onFailure = { error ->
                        handleError("Error listening to family changes: ${error.message}")
                    }
                )
            }
        }
    }

    /**
     * Handle error messages
     */
    private fun handleError(message: String) {
        _errorMessage.value = message
    }

    /**
     * Get family by key
     */
    fun getFamilyByKey(key: String): Family? {
        return _families.value.find { it.key == key }
    }

    /**
     * Get family by ID
     */
    fun getFamilyById(id: String): Family? {
        return _families.value.find { it.id == id }
    }

    /**
     * Get recommended seasons for a family by ID
     */
    fun getRecommendedSeason(id: String): List<String>? {
        return getFamilyById(id)?.recommendedSeason
    }

    /**
     * Get occasions for a family by ID
     */
    fun getOccasion(id: String): List<String>? {
        return getFamilyById(id)?.occasion
    }

    /**
     * Get family name for a given key
     * Returns the localized name or a capitalized fallback
     */
    fun getFamilyName(familyKey: String): String {
        val family = _families.value.find { it.key == familyKey }
        return family?.name ?: familyKey.replaceFirstChar { it.uppercase() }
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        listenerRegistration?.remove()
        AppLogger.debug(TAG, "FamilyViewModel cleared - listener removed")
    }
}
