package com.jrlabs.baura.ui.screens.perfume

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.repository.PerfumeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for PerfumeDetailScreen
 * Loads perfume details by ID from navigation arguments
 * Also loads user's tried perfume data if exists
 */
@HiltViewModel
class PerfumeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val perfumeRepository: PerfumeRepository,
    private val triedPerfumeService: TriedPerfumeService
) : ViewModel() {

    private val perfumeId: String = savedStateHandle.get<String>("perfumeId") ?: ""

    private val _uiState = MutableStateFlow<PerfumeDetailUiState>(PerfumeDetailUiState.Loading)
    val uiState: StateFlow<PerfumeDetailUiState> = _uiState.asStateFlow()

    init {
        loadPerfume()
    }

    private fun loadPerfume() {
        if (perfumeId.isEmpty()) {
            _uiState.value = PerfumeDetailUiState.Error("ID de perfume no válido")
            return
        }

        viewModelScope.launch {
            _uiState.value = PerfumeDetailUiState.Loading
            try {
                val perfume = perfumeRepository.getPerfumeById(perfumeId)
                if (perfume != null) {
                    // Also try to load tried perfume data
                    val triedPerfume = triedPerfumeService.getTriedPerfume(perfumeId)
                    _uiState.value = PerfumeDetailUiState.Success(
                        perfume = perfume,
                        triedPerfume = triedPerfume
                    )
                } else {
                    _uiState.value = PerfumeDetailUiState.Error("Perfume no encontrado")
                }
            } catch (e: Exception) {
                _uiState.value = PerfumeDetailUiState.Error(e.message ?: "Error al cargar el perfume")
            }
        }
    }

    fun retry() {
        loadPerfume()
    }

    /**
     * Refresh tried perfume data after editing
     */
    fun refreshTriedPerfume() {
        val currentState = _uiState.value
        if (currentState is PerfumeDetailUiState.Success) {
            viewModelScope.launch {
                val triedPerfume = triedPerfumeService.getTriedPerfume(perfumeId)
                _uiState.value = currentState.copy(triedPerfume = triedPerfume)
            }
        }
    }
}

/**
 * UI State for PerfumeDetailScreen
 */
sealed class PerfumeDetailUiState {
    data object Loading : PerfumeDetailUiState()
    data class Success(
        val perfume: Perfume,
        val matchPercentage: Double? = null,
        val triedPerfume: TriedPerfume? = null
    ) : PerfumeDetailUiState()
    data class Error(val message: String) : PerfumeDetailUiState()
}
