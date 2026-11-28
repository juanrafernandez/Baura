package com.jrlabs.baura.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.remote.TriedPerfumeService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * AddTriedPerfumeViewModel - Manages search and add tried perfume flow
 * Equivalent to AddPerfumeStep1View.swift behavior
 */
@HiltViewModel
class AddTriedPerfumeViewModel @Inject constructor(
    private val metadataIndexManager: MetadataIndexManager,
    private val triedPerfumeService: TriedPerfumeService
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddTriedPerfumeUiState())
    val uiState: StateFlow<AddTriedPerfumeUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var allPerfumes: List<PerfumeMetadata> = emptyList()
    private var triedPerfumeIds: Set<String> = emptySet()

    private val maxResults = 50
    private val debounceDelay = 300L

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            // Load all perfume metadata
            allPerfumes = metadataIndexManager.getAllMetadata()

            // Load tried perfume IDs to mark them
            triedPerfumeService.getTriedPerfumesFlow().collect { triedList ->
                triedPerfumeIds = triedList.map { it.perfumeId }.toSet()
                // Re-filter if we have active search
                if (_uiState.value.searchQuery.isNotBlank()) {
                    performSearch(_uiState.value.searchQuery)
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }

        // Cancel previous search
        searchJob?.cancel()

        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }

        // Debounce search
        searchJob = viewModelScope.launch {
            delay(debounceDelay)
            performSearch(query)
        }
    }

    fun clearSearch() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false
            )
        }
    }

    private fun performSearch(query: String) {
        val trimmedQuery = query.trim().lowercase()

        if (trimmedQuery.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }

        _uiState.update { it.copy(isSearching = true) }

        // Tokenize search query for multi-word search (like ExploreViewModel)
        val searchTokens = trimmedQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

        viewModelScope.launch {
            val results = allPerfumes
                .filter { perfume ->
                    // Build searchable text from name and brand
                    val searchableText = buildString {
                        append(perfume.name.lowercase())
                        append(" ")
                        append(perfume.brand.lowercase())
                        append(" ")
                        append(perfume.brandName.lowercase())
                    }
                    // ALL tokens must be present somewhere in the searchable text
                    searchTokens.all { token -> searchableText.contains(token) }
                }
                .take(maxResults)
                .map { metadata ->
                    PerfumeSearchResult(
                        perfumeId = metadata.key,
                        name = metadata.name,
                        brand = formatBrandName(metadata.brand),
                        imageUrl = metadata.imageURL,
                        isAlreadyTried = triedPerfumeIds.contains(metadata.key)
                    )
                }

            _uiState.update {
                it.copy(
                    searchResults = results,
                    isSearching = false
                )
            }
        }
    }

    fun selectPerfume(perfumeId: String) {
        _uiState.update { it.copy(selectedPerfumeId = perfumeId) }
    }

    private fun formatBrandName(brand: String): String {
        return brand.replace("_", " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
    }
}

data class PerfumeSearchResult(
    val perfumeId: String,
    val name: String,
    val brand: String,
    val imageUrl: String?,
    val isAlreadyTried: Boolean
)

data class AddTriedPerfumeUiState(
    val searchQuery: String = "",
    val searchResults: List<PerfumeSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val selectedPerfumeId: String? = null,
    val error: String? = null
) {
    val hasResults: Boolean
        get() = searchResults.isNotEmpty()

    val showEmptySearch: Boolean
        get() = searchQuery.isBlank() && !isSearching

    val showNoResults: Boolean
        get() = searchQuery.isNotBlank() && !isSearching && searchResults.isEmpty()
}
