package com.jrlabs.baura.ui.screens.test

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.remote.ProfileService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for ProfileManagementScreen
 * Manages personal olfactory profiles
 */
@HiltViewModel
class ProfileManagementViewModel @Inject constructor(
    private val profileService: ProfileService,
    private val authService: AuthService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileManagementUiState())
    val uiState: StateFlow<ProfileManagementUiState> = _uiState.asStateFlow()

    init {
        loadProfiles()
    }

    private fun loadProfiles() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                // Wait for auth to be ready before loading profiles
                authService.authStateFlow.filterNotNull().first()

                val profiles = profileService.getProfiles()
                    .filter { it.profileType == "personal" }
                    .sortedBy { it.order }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    profiles = profiles
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            try {
                profileService.deleteProfile(profileId)
                _uiState.value = _uiState.value.copy(
                    profiles = _uiState.value.profiles.filter { it.id != profileId }
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error al eliminar: ${e.message}"
                )
            }
        }
    }

    fun updateOrder(newOrderedProfiles: List<UnifiedProfile>) {
        viewModelScope.launch {
            try {
                // Update order in Firestore
                newOrderedProfiles.forEachIndexed { index, profile ->
                    profile.id?.let { id ->
                        profileService.updateProfileOrder(id, index)
                    }
                }
                _uiState.value = _uiState.value.copy(profiles = newOrderedProfiles)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error al reordenar: ${e.message}"
                )
            }
        }
    }

    fun refresh() {
        loadProfiles()
    }
}

data class ProfileManagementUiState(
    val isLoading: Boolean = false,
    val profiles: List<UnifiedProfile> = emptyList(),
    val error: String? = null
)
