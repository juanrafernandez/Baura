package com.jrlabs.baura.ui.screens.perfume

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.CommunitySimilarity
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.remote.SimilarityOpinionService
import com.jrlabs.baura.data.repository.PerfumeRepository
import com.jrlabs.baura.domain.SimilarityCalculator
import com.jrlabs.baura.domain.SimilarityResult
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for SimilarCompositionScreen
 * Calculates similar perfumes based on composition and applies filters
 */
@HiltViewModel
class SimilarCompositionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val perfumeRepository: PerfumeRepository,
    private val similarityCalculator: SimilarityCalculator,
    private val similarityOpinionService: SimilarityOpinionService,
    private val metadataIndexManager: MetadataIndexManager
) : ViewModel() {

    private val perfumeId: String = savedStateHandle.get<String>("perfumeId") ?: ""

    private val _uiState = MutableStateFlow(SimilarCompositionUiState())
    val uiState: StateFlow<SimilarCompositionUiState> = _uiState.asStateFlow()

    init {
        loadSimilarPerfumes()
        loadCommunitySimilarities()
    }

    private fun loadSimilarPerfumes() {
        if (perfumeId.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = "ID de perfume no válido"
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                // Load reference perfume
                val referencePerfume = perfumeRepository.getPerfumeById(perfumeId)
                if (referencePerfume == null) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Perfume no encontrado"
                    )
                    return@launch
                }

                // Load all perfumes for comparison
                val allPerfumes = perfumeRepository.getPerfumes()
                AppLogger.info("SimilarCompositionVM", "Total perfumes loaded: ${allPerfumes.size}")

                // Calculate similarities
                val similarities = similarityCalculator.calculateSimilarities(
                    reference = referencePerfume,
                    candidates = allPerfumes,
                    excludeSameBrand = _uiState.value.filters.excludeSameBrand
                )
                AppLogger.info("SimilarCompositionVM", "Similarities above threshold: ${similarities.size}")

                // Set default gender filter based on reference perfume's gender
                val referenceGender = GenderFilter.fromPerfumeGender(referencePerfume.gender)
                AppLogger.info("SimilarCompositionVM", "Reference gender: ${referencePerfume.gender} -> GenderFilter: $referenceGender")
                val currentFilters = _uiState.value.filters
                val updatedFilters = if (currentFilters.originalGender == null && referenceGender != null) {
                    // First load: set default gender filter
                    currentFilters.copy(
                        originalGender = referenceGender,
                        genders = setOf(referenceGender)
                    )
                } else {
                    currentFilters
                }

                val filteredResults = applyFilters(similarities, updatedFilters)
                AppLogger.info("SimilarCompositionVM", "After gender filter: ${filteredResults.size} (genders: ${updatedFilters.genders})")

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    referencePerfume = referencePerfume,
                    allResults = similarities,
                    filters = updatedFilters,
                    filteredResults = filteredResults
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Error al calcular similitudes"
                )
            }
        }
    }

    /**
     * Load community-voted similar perfumes
     */
    private fun loadCommunitySimilarities() {
        if (perfumeId.isEmpty()) return

        viewModelScope.launch {
            try {
                val communitySimilarities = similarityOpinionService.fetchCommunitySimilarities(perfumeId)

                if (communitySimilarities.isEmpty()) {
                    AppLogger.info("SimilarCompositionVM", "No community similarities found for $perfumeId")
                    return@launch
                }

                // Enrich with perfume data
                val enrichedResults = communitySimilarities.mapNotNull { similarity ->
                    val otherPerfumeKey = similarity.getOtherPerfumeKey(perfumeId)
                    val metadata = metadataIndexManager.getByIdOrKey(otherPerfumeKey)

                    if (metadata != null) {
                        CommunitySimilarityResult(
                            perfume = metadata.toPerfume(),
                            similarity = similarity
                        )
                    } else {
                        AppLogger.warning("SimilarCompositionVM", "Could not find perfume: $otherPerfumeKey")
                        null
                    }
                }

                _uiState.value = _uiState.value.copy(
                    communitySimilarities = enrichedResults
                )

                AppLogger.info("SimilarCompositionVM", "Loaded ${enrichedResults.size} community similarities")

            } catch (e: Exception) {
                AppLogger.error("SimilarCompositionVM", "Error loading community similarities", e)
            }
        }
    }

    /**
     * Toggle showing community suggestions
     */
    fun toggleShowCommunitySuggestions() {
        _uiState.value = _uiState.value.copy(
            showCommunitySuggestions = !_uiState.value.showCommunitySuggestions
        )
    }

    fun updateFilters(filters: SimilarCompositionFilters) {
        val currentState = _uiState.value

        // If excludeSameBrand changed, recalculate from scratch
        if (filters.excludeSameBrand != currentState.filters.excludeSameBrand) {
            _uiState.value = currentState.copy(filters = filters)
            loadSimilarPerfumes()
            return
        }

        // Otherwise just apply filters to existing results
        _uiState.value = currentState.copy(
            filters = filters,
            filteredResults = applyFilters(currentState.allResults, filters)
        )
    }

    fun toggleExcludeSameBrand() {
        val currentFilters = _uiState.value.filters
        updateFilters(currentFilters.copy(excludeSameBrand = !currentFilters.excludeSameBrand))
    }

    fun togglePriceFilter(price: PriceFilter) {
        val currentFilters = _uiState.value.filters
        val newPrices = if (price in currentFilters.prices) {
            currentFilters.prices - price
        } else {
            currentFilters.prices + price
        }
        updateFilters(currentFilters.copy(prices = newPrices))
    }

    fun toggleOriginFilter(origin: OriginFilter) {
        val currentFilters = _uiState.value.filters
        val newOrigins = if (origin in currentFilters.origins) {
            currentFilters.origins - origin
        } else {
            currentFilters.origins + origin
        }
        updateFilters(currentFilters.copy(origins = newOrigins))
    }

    fun toggleSegmentFilter(segment: SegmentFilter) {
        val currentFilters = _uiState.value.filters
        val newSegments = if (segment in currentFilters.segments) {
            currentFilters.segments - segment
        } else {
            currentFilters.segments + segment
        }
        updateFilters(currentFilters.copy(segments = newSegments))
    }

    fun toggleEraFilter(era: EraFilter) {
        val currentFilters = _uiState.value.filters
        val newEras = if (era in currentFilters.eras) {
            currentFilters.eras - era
        } else {
            currentFilters.eras + era
        }
        updateFilters(currentFilters.copy(eras = newEras))
    }

    fun toggleGenderFilter(gender: GenderFilter) {
        val currentFilters = _uiState.value.filters
        val newGenders = if (gender in currentFilters.genders) {
            currentFilters.genders - gender
        } else {
            currentFilters.genders + gender
        }
        updateFilters(currentFilters.copy(genders = newGenders))
    }

    fun clearAllFilters() {
        // Keep the original gender but reset to default (reference perfume's gender)
        val originalGender = _uiState.value.filters.originalGender
        val defaultGenders = if (originalGender != null) setOf(originalGender) else emptySet()
        updateFilters(SimilarCompositionFilters(
            originalGender = originalGender,
            genders = defaultGenders
        ))
    }

    fun retry() {
        loadSimilarPerfumes()
    }

    private fun applyFilters(
        results: List<SimilarityResult>,
        filters: SimilarCompositionFilters
    ): List<SimilarityResult> {
        var filtered = results

        // Apply gender filter (iOS parity: always include unisex)
        if (filters.genders.isNotEmpty()) {
            filtered = filtered.filter { result ->
                val perfumeGender = result.perfume.gender.lowercase()
                // iOS logic: genders.contains(perfume.gender) || perfume.gender == "unisex" || genders.contains("unisex")
                val matchesSelectedGender = filters.genders.any { genderFilter ->
                    genderFilter.values.any { it == perfumeGender }
                }
                val isUnisexPerfume = GenderFilter.UNISEX.values.any { it == perfumeGender }
                val hasUnisexSelected = filters.genders.contains(GenderFilter.UNISEX)

                matchesSelectedGender || isUnisexPerfume || hasUnisexSelected
            }
        }

        // Apply price filter
        if (filters.prices.isNotEmpty()) {
            filtered = filtered.filter { result ->
                val perfumePrice = result.perfume.price?.lowercase()
                filters.prices.any { priceFilter ->
                    when (priceFilter) {
                        PriceFilter.BUDGET -> perfumePrice in listOf("ultrabudget", "budget")
                        PriceFilter.ACCESSIBLE -> perfumePrice == "accessible"
                        PriceFilter.PREMIUM -> perfumePrice == "premium"
                        PriceFilter.LUXURY -> perfumePrice == "luxury"
                    }
                }
            }
        }

        // Apply origin filter
        if (filters.origins.isNotEmpty()) {
            filtered = filtered.filter { result ->
                val perfumeRegion = result.perfume.region?.lowercase()
                filters.origins.any { originFilter ->
                    when (originFilter) {
                        OriginFilter.FRANCE -> perfumeRegion in listOf("france", "francia", "european")
                        OriginFilter.ITALY -> perfumeRegion in listOf("italy", "italia")
                        OriginFilter.USA -> perfumeRegion in listOf("usa", "united states", "american")
                        OriginFilter.ARABIA -> perfumeRegion in listOf("arabia", "middle east", "arabian")
                        OriginFilter.OTHER -> perfumeRegion !in listOf(
                            "france", "francia", "european", "italy", "italia",
                            "usa", "united states", "american", "arabia", "middle east", "arabian"
                        )
                    }
                }
            }
        }

        // Apply segment filter
        if (filters.segments.isNotEmpty()) {
            filtered = filtered.filter { result ->
                val perfumeSegment = result.perfume.marketSegment?.lowercase()
                filters.segments.any { segmentFilter ->
                    when (segmentFilter) {
                        SegmentFilter.DESIGNER -> perfumeSegment in listOf("designer", "mainstream")
                        SegmentFilter.NICHE -> perfumeSegment == "niche"
                        SegmentFilter.INDIE -> perfumeSegment == "indie"
                    }
                }
            }
        }

        // Apply era filter
        if (filters.eras.isNotEmpty()) {
            filtered = filtered.filter { result ->
                val year = result.perfume.year
                if (year == null) {
                    false
                } else {
                    filters.eras.any { eraFilter ->
                        when (eraFilter) {
                            EraFilter.CLASSIC -> year < 2000
                            EraFilter.MODERN -> year in 2000..2015
                            EraFilter.CONTEMPORARY -> year > 2015
                        }
                    }
                }
            }
        }

        return filtered
    }
}

/**
 * UI State for SimilarCompositionScreen
 */
data class SimilarCompositionUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val referencePerfume: Perfume? = null,
    val allResults: List<SimilarityResult> = emptyList(),
    val filteredResults: List<SimilarityResult> = emptyList(),
    val filters: SimilarCompositionFilters = SimilarCompositionFilters(),
    val isFiltersExpanded: Boolean = false,
    // Community similarities
    val communitySimilarities: List<CommunitySimilarityResult> = emptyList(),
    val showCommunitySuggestions: Boolean = true
) {
    val hasCommunitySuggestions: Boolean
        get() = communitySimilarities.isNotEmpty()
}

/**
 * Community similarity result with enriched perfume data
 */
data class CommunitySimilarityResult(
    val perfume: Perfume,
    val similarity: CommunitySimilarity
)

/**
 * Filters for similar composition results
 */
data class SimilarCompositionFilters(
    val excludeSameBrand: Boolean = false,
    val genders: Set<GenderFilter> = emptySet(),
    val prices: Set<PriceFilter> = emptySet(),
    val origins: Set<OriginFilter> = emptySet(),
    val segments: Set<SegmentFilter> = emptySet(),
    val eras: Set<EraFilter> = emptySet(),
    val originalGender: GenderFilter? = null  // The reference perfume's gender (for display)
) {
    val hasActiveFilters: Boolean
        get() = excludeSameBrand || genders.isNotEmpty() || prices.isNotEmpty() ||
                origins.isNotEmpty() || segments.isNotEmpty() || eras.isNotEmpty()

    val activeFilterCount: Int
        get() = (if (excludeSameBrand) 1 else 0) + genders.size + prices.size +
                origins.size + segments.size + eras.size
}

/**
 * Price filter options
 */
enum class PriceFilter(val displayNameEs: String, val displayNameEn: String) {
    BUDGET("Económico", "Budget"),
    ACCESSIBLE("Accesible", "Accessible"),
    PREMIUM("Premium", "Premium"),
    LUXURY("Lujo", "Luxury");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }
}

/**
 * Origin filter options
 */
enum class OriginFilter(val displayNameEs: String, val displayNameEn: String) {
    FRANCE("Francia", "France"),
    ITALY("Italia", "Italy"),
    USA("EE.UU.", "USA"),
    ARABIA("Arabia", "Arabia"),
    OTHER("Otro", "Other");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }
}

/**
 * Market segment filter options
 */
enum class SegmentFilter(val displayNameEs: String, val displayNameEn: String) {
    DESIGNER("Designer", "Designer"),
    NICHE("Nicho", "Niche"),
    INDIE("Indie", "Indie");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }
}

/**
 * Era filter options
 */
enum class EraFilter(val displayNameEs: String, val displayNameEn: String, val description: String) {
    CLASSIC("Clásico", "Classic", "<2000"),
    MODERN("Moderno", "Modern", "2000-2015"),
    CONTEMPORARY("Contemporáneo", "Contemporary", ">2015");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }
}

/**
 * Gender filter options
 */
enum class GenderFilter(val displayNameEs: String, val displayNameEn: String, val values: List<String>) {
    MASCULINE("Masculino", "Masculine", listOf("masculine", "male", "man", "men", "hombre")),
    FEMININE("Femenino", "Feminine", listOf("feminine", "female", "woman", "women", "mujer")),
    UNISEX("Unisex", "Unisex", listOf("unisex", "universal"));

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        /**
         * Get gender filter from perfume gender string
         */
        fun fromPerfumeGender(gender: String?): GenderFilter? {
            if (gender.isNullOrBlank()) return null
            val genderLower = gender.lowercase()
            return entries.find { filter ->
                filter.values.any { it == genderLower }
            }
        }
    }
}
