package com.jrlabs.baura.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.ListenerRegistration
import com.jrlabs.baura.data.model.Brand
import com.jrlabs.baura.data.remote.BrandService
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * BrandViewModel - Manages brand data for the UI
 * Equivalent to BrandViewModel.swift in iOS
 *
 * Features:
 * - Load and cache brands
 * - Real-time updates via listener
 * - Helper methods for brand lookup
 */
@HiltViewModel
class BrandViewModel @Inject constructor(
    private val brandService: BrandService
) : ViewModel() {

    companion object {
        private const val TAG = "BrandViewModel"
    }

    private val _brands = MutableStateFlow<List<Brand>>(emptyList())
    val brands: StateFlow<List<Brand>> = _brands.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    /**
     * Load initial brand data
     */
    fun loadInitialData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val loadedBrands = brandService.fetchBrands()
                _brands.value = loadedBrands
                AppLogger.info(TAG, "Brands loaded successfully. Total: ${loadedBrands.size}")

                // Start real-time listener
                startListeningToBrands()
            } catch (e: Exception) {
                _errorMessage.value = "Error loading brands: ${e.message}"
                AppLogger.error(TAG, "Failed to load brands", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Start listening to brand changes in real-time
     */
    private fun startListeningToBrands() {
        // Remove previous listener if exists
        listenerRegistration?.remove()

        listenerRegistration = brandService.listenToBrandsChanges { result ->
            viewModelScope.launch {
                result.fold(
                    onSuccess = { updatedBrands ->
                        _brands.value = updatedBrands
                    },
                    onFailure = { error ->
                        _errorMessage.value = "Error listening to brand changes: ${error.message}"
                    }
                )
            }
        }
    }

    /**
     * Get brand by key
     */
    fun getBrandByKey(key: String?): Brand? {
        if (key == null) return null
        return _brands.value.find { it.key == key }
    }

    /**
     * Get brand by ID
     */
    fun getBrandById(id: String): Brand? {
        return _brands.value.find { it.id == id }
    }

    /**
     * Get brand name for a given key
     * Returns the localized name or a capitalized fallback
     */
    fun getBrandName(brandKey: String): String {
        val brand = _brands.value.find { it.key == brandKey }
        return brand?.name ?: brandKey.replaceFirstChar { it.uppercase() }
    }

    /**
     * Get all brand keys
     */
    val brandKeys: List<String>
        get() = _brands.value.map { it.key }

    /**
     * Clear error message
     */
    fun clearError() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        listenerRegistration?.remove()
        AppLogger.debug(TAG, "BrandViewModel cleared - listener removed")
    }
}
