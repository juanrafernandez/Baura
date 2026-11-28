package com.jrlabs.baura.ui.screens.test

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.UnifiedProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for ProfileResultsScreen
 * Loads perfume data for recommendations
 */
@HiltViewModel
class ProfileResultsViewModel @Inject constructor(
    private val metadataIndexManager: MetadataIndexManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileResultsUiState())
    val uiState: StateFlow<ProfileResultsUiState> = _uiState.asStateFlow()

    /**
     * Load perfume data for the given profile's recommendations
     */
    fun loadPerfumesForProfile(profile: UnifiedProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            val perfumeIds = profile.recommendedPerfumes
                ?.map { it.perfumeId }
                ?.distinct()
                ?: emptyList()

            if (perfumeIds.isNotEmpty()) {
                val metadataMap = metadataIndexManager.getByIdsOrKeys(perfumeIds)
                val perfumesCache = metadataMap.mapValues { (_, metadata) ->
                    metadata.toPerfume()
                }
                _uiState.update { it.copy(
                    perfumesCache = perfumesCache,
                    isLoading = false
                ) }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    /**
     * Get perfume by ID from cache
     */
    fun getPerfume(perfumeId: String): Perfume? {
        return _uiState.value.perfumesCache[perfumeId]
    }
}

data class ProfileResultsUiState(
    val perfumesCache: Map<String, Perfume> = emptyMap(),
    val isLoading: Boolean = false
)
