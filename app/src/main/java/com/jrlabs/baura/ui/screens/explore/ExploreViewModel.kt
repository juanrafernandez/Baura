package com.jrlabs.baura.ui.screens.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ExploreViewModel - Manages explore/search screen state
 * Equivalent to ExploreTabView.swift behavior
 *
 * Key behavior: No perfumes loaded until user searches or applies filters
 */
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val metadataIndexManager: MetadataIndexManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    // All perfume metadata (cached)
    private var allPerfumes: List<PerfumeMetadata> = emptyList()

    init {
        // Pre-load metadata index but don't show results
        viewModelScope.launch {
            allPerfumes = metadataIndexManager.getAllMetadata()
        }
    }

    private var searchJob: Job? = null

    /** Se filtra cuando se deja de escribir un momento, no en cada letra (como iOS) */
    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(ExploreFilterRules.SEARCH_DEBOUNCE_MS)
            filterResults()
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update { it.copy(searchQuery = "") }
        filterResults()
    }

    /**
     * Deslizar hacia abajo: trae lo cambiado en Firestore (perfumes nuevos o corregidos, borrados y notas
     * del día) aunque la app lleve tiempo abierta, y vuelve a filtrar (como iOS)
     */
    fun refresh() {
        if (_uiState.value.isRefreshing) return
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            try {
                val changed = metadataIndexManager.syncIncrementalChanges()
                AppLogger.info("ExploreVM", "Pull to refresh: ${changed.size} perfumes changed")
            } catch (e: Exception) {
                AppLogger.error("ExploreVM", "Pull to refresh failed", e)
            }
            allPerfumes = metadataIndexManager.getAllMetadata()
            _uiState.update { it.copy(isRefreshing = false) }
            filterResults()
        }
    }

    // Filter toggles
    fun toggleFilter(category: String, option: String) {
        _uiState.update { state ->
            val currentFilters = state.selectedFilters.toMutableMap()
            val categoryFilters = currentFilters[category]?.toMutableList() ?: mutableListOf()

            if (option in categoryFilters) {
                categoryFilters.remove(option)
            } else {
                categoryFilters.add(option)
            }

            if (categoryFilters.isEmpty()) {
                currentFilters.remove(category)
            } else {
                currentFilters[category] = categoryFilters
            }

            state.copy(selectedFilters = currentFilters)
        }
        filterResults()
    }

    fun toggleFilterExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isFilterExpanded = expanded) }
    }

    fun toggleAccordion(accordion: FilterAccordion, expanded: Boolean) {
        _uiState.update { state ->
            val newExpanded = state.expandedAccordions.toMutableSet()
            if (expanded) {
                newExpanded.add(accordion)
            } else {
                newExpanded.remove(accordion)
            }
            state.copy(expandedAccordions = newExpanded)
        }
    }

    fun updateSortOrder(order: SortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
        filterResults()
    }

    // Popularity range slider (like iOS)
    fun updatePopularityRange(range: ClosedFloatingPointRange<Float>) {
        _uiState.update { it.copy(popularityRange = range) }
        filterResults()
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedFilters = emptyMap(),
                popularityRange = ExploreUiState.DEFAULT_POPULARITY_RANGE,
                perfumes = emptyList()
            )
        }
    }

    private fun filterResults() {
        val state = _uiState.value

        // Don't filter if no search or filters active
        if (!state.hasActiveFilters && state.searchQuery.isBlank()) {
            _uiState.update { it.copy(perfumes = emptyList(), isLoading = false) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            // Ensure metadata is loaded
            if (allPerfumes.isEmpty()) {
                allPerfumes = metadataIndexManager.getAllMetadata()
            }

            AppLogger.info("ExploreVM", "Total perfumes loaded: ${allPerfumes.size}, active filters: ${state.selectedFilters}")


            val searchLower = state.searchQuery.lowercase().trim()
            // Split search into tokens for multi-word search
            val searchTokens = searchLower.split(Regex("\\s+")).filter { it.isNotBlank() }

            val filtered = allPerfumes.filter { perfume ->
                // 1. Search text match - ALL tokens must match somewhere
                val matchesSearch = if (searchTokens.isEmpty()) true else {
                    // Build searchable text from all relevant fields
                    val searchableText = buildString {
                        append(perfume.name.lowercase())
                        append(" ")
                        append(perfume.brand.lowercase())
                        append(" ")
                        // Also include brandName for display names like "Abercrombie & Fitch"
                        append(perfume.brandName.lowercase())
                        append(" ")
                        append(perfume.family.lowercase())
                        append(" ")
                        perfume.subfamilies?.forEach { append(it.lowercase()); append(" ") }
                    }

                    // All tokens must be found (AND logic)
                    searchTokens.all { token ->
                        searchableText.contains(token)
                    }
                }

                // 2. Gender filter
                val matchesGender = state.selectedFilters["Género"]?.let { genders ->
                    if (genders.isEmpty()) true
                    else genders.any { it.equals(perfume.gender, ignoreCase = true) }
                } ?: true

                // 3. Family filter (OR logic)
                val matchesFamily = state.selectedFilters["Familia Olfativa"]?.let { families ->
                    if (families.isEmpty()) true
                    else {
                        val perfumeFamilies = listOf(perfume.family) + (perfume.subfamilies ?: emptyList())
                        families.any { family ->
                            perfumeFamilies.any { it.equals(family, ignoreCase = true) }
                        }
                    }
                } ?: true

                // 4. Season filter (los de todo el año encajan con cualquier estación)
                val matchesSeason = ExploreFilterRules.matchesSeason(
                    perfume.recommendedSeason, state.selectedFilters["Temporada"].orEmpty()
                )

                // 5. Presencia (Presence/Sillage) filter - iOS uses "Presencia" as key
                val matchesPresence = state.selectedFilters["Presencia"]?.let { presences ->
                    if (presences.isEmpty()) true
                    else !perfume.presence.isNullOrEmpty() && presences.any { it.equals(perfume.presence, ignoreCase = true) }
                } ?: true

                // 6. Duration filter
                val matchesDuration = state.selectedFilters["Duración"]?.let { durations ->
                    if (durations.isEmpty()) true
                    else !perfume.duration.isNullOrEmpty() && durations.any { it.equals(perfume.duration, ignoreCase = true) }
                } ?: true

                // 7. Price filter - matches iOS: €, €€, €€€, €€€€
                val matchesPrice = state.selectedFilters["Precio"]?.let { prices ->
                    if (prices.isEmpty()) true
                    else prices.any { it.equals(perfume.price, ignoreCase = true) }
                } ?: true

                // 7b. Origin filter - matches iOS: european, american, arabian, asian
                val matchesOrigin = state.selectedFilters["Origen"]?.let { origins ->
                    if (origins.isEmpty()) true
                    else !perfume.region.isNullOrEmpty() && origins.any { it.equals(perfume.region, ignoreCase = true) }
                } ?: true

                // 8. Market Segment filter
                val matchesSegment = state.selectedFilters["Segmento"]?.let { segments ->
                    if (segments.isEmpty()) true
                    else segments.any { it.equals(perfume.marketSegment, ignoreCase = true) }
                } ?: true

                // 9. Popularity filter (range slider like iOS)
                val matchesPopularity = run {
                    val pop = perfume.currentRating ?: 0.0
                    pop >= state.popularityRange.start && pop <= state.popularityRange.endInclusive
                }

                // AND logic: must match all active filters
                matchesSearch && matchesGender && matchesFamily && matchesSeason &&
                matchesPresence && matchesDuration && matchesPrice && matchesOrigin && matchesSegment && matchesPopularity
            }

            // Apply sorting - default to relevance when searching, popularity otherwise
            // Relevance: name match > brand match > other matches
            val sorted = when (state.sortOrder) {
                SortOrder.NONE -> {
                    if (searchTokens.isNotEmpty()) {
                        // When searching, sort by relevance
                        filtered.sortedWith(
                            compareByDescending<PerfumeMetadata> { perfume ->
                                // Calculate relevance score
                                val nameLower = perfume.name.lowercase()
                                val brandLower = (perfume.brandName.ifBlank { perfume.brand }).lowercase()

                                var score = 0
                                searchTokens.forEach { token ->
                                    when {
                                        // Exact name match = highest
                                        nameLower == token -> score += 100
                                        // Name starts with token
                                        nameLower.startsWith(token) -> score += 50
                                        // Name contains token
                                        nameLower.contains(token) -> score += 30
                                        // Brand starts with token
                                        brandLower.startsWith(token) -> score += 20
                                        // Brand contains token
                                        brandLower.contains(token) -> score += 10
                                    }
                                }
                                score
                            }
                            .thenByDescending { it.imageURL != null }
                            .thenByDescending { it.currentRating ?: 0.0 }
                        )
                    } else {
                        // No search, sort by popularity with images first
                        filtered.sortedWith(
                            compareByDescending<PerfumeMetadata> { it.imageURL != null }
                                .thenByDescending { it.currentRating ?: 0.0 }
                        )
                    }
                }
                SortOrder.POPULARITY_DESC -> filtered.sortedByDescending { it.currentRating ?: 0.0 }
                SortOrder.POPULARITY_ASC -> filtered.sortedBy { it.currentRating ?: 0.0 }
                SortOrder.NAME_ASC -> filtered.sortedBy { it.name }
                SortOrder.NAME_DESC -> filtered.sortedByDescending { it.name }
            }

            // Todos los resultados, como iOS: la cuadrícula solo dibuja los visibles y el contador es real
            // (antes se cortaba en 100 y ponía "100 perfumes encontrados" aunque hubiera más)
            AppLogger.debug("ExploreVM", "Filtered results: ${sorted.size}")

            _uiState.update {
                it.copy(
                    isLoading = false,
                    perfumes = sorted
                )
            }
        }
    }
}

// Filter accordion types
enum class FilterAccordion {
    GENDER, FAMILY, SEASON, PRESENCE, DURATION, PRICE, ORIGIN, SEGMENT, POPULARITY
}

// Sort order options
enum class SortOrder {
    NONE, POPULARITY_DESC, POPULARITY_ASC, NAME_ASC, NAME_DESC
}

data class ExploreUiState(
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val perfumes: List<PerfumeMetadata> = emptyList(),
    val selectedFilters: Map<String, List<String>> = emptyMap(),
    val isFilterExpanded: Boolean = true,  // Filters expanded by default (like iOS)
    val expandedAccordions: Set<FilterAccordion> = emptySet(),  // All accordions collapsed by default
    val sortOrder: SortOrder = SortOrder.NONE,
    val error: String? = null,
    // Popularity range slider (0-10, like iOS)
    val popularityRange: ClosedFloatingPointRange<Float> = 0f..10f,
    val isRefreshing: Boolean = false
) {
    companion object {
        val DEFAULT_POPULARITY_RANGE = 0f..10f
    }

    val hasActiveFilters: Boolean
        get() = selectedFilters.values.any { it.isNotEmpty() } || popularityRange != DEFAULT_POPULARITY_RANGE

    val activeFilterCount: Int
        get() = selectedFilters.values.sumOf { it.size } + if (popularityRange != DEFAULT_POPULARITY_RANGE) 1 else 0

    val hasActiveSearchOrFilters: Boolean
        get() = searchQuery.isNotBlank() || hasActiveFilters
}
