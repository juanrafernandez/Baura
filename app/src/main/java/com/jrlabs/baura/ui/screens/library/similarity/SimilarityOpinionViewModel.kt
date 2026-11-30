package com.jrlabs.baura.ui.screens.library.similarity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.remote.SimilarityOpinionService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.ui.screens.library.EnrichedTriedPerfume
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SimilarityOpinionUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val error: String? = null,
    val addedPerfume: PerfumeMetadata? = null,
    val userCollection: List<EnrichedTriedPerfume> = emptyList(),
    val shouldShowSheet: Boolean = false
)

@HiltViewModel
class SimilarityOpinionViewModel @Inject constructor(
    private val similarityOpinionService: SimilarityOpinionService,
    private val triedPerfumeService: TriedPerfumeService,
    private val metadataIndexManager: MetadataIndexManager,
    private val searchIndex: com.jrlabs.baura.domain.search.PerfumeSearchIndex
) : ViewModel() {

    private var matcher: com.jrlabs.baura.domain.search.PerfumeSearchMatcher? = null

    /** Buscador del selector: cualquier perfume del catálogo, por palabras (como iOS) */
    fun search(query: String): List<EnrichedTriedPerfume> =
        matcher?.search(query, limit = 30)?.map { metadata ->
            EnrichedTriedPerfume(
                perfumeId = metadata.key,
                perfumeName = metadata.name,
                perfumeBrand = metadata.toPerfume().brandName,
                perfumeImageURL = metadata.imageURL,
                family = metadata.family,
                perfumeGender = metadata.gender,
                personalRating = 0.0,
                globalRating = metadata.currentRating
            )
        }.orEmpty()

    private val _uiState = MutableStateFlow(SimilarityOpinionUiState())
    val uiState: StateFlow<SimilarityOpinionUiState> = _uiState.asStateFlow()

    /**
     * Initialize the sheet with the perfume that was just added
     *
     * @param perfumeKey The key of the perfume that was just added
     */
    fun initialize(perfumeKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                // Get the added perfume metadata
                val addedPerfume = metadataIndexManager.getByIdOrKey(perfumeKey)
                if (addedPerfume == null) {
                    AppLogger.warning("SimilarityVM", "Could not find perfume: $perfumeKey")
                    _uiState.update { it.copy(isLoading = false, shouldShowSheet = false) }
                    return@launch
                }

                // Get user's tried perfumes collection
                val triedPerfumes = triedPerfumeService.getTriedPerfumes()

                // Only show sheet if user has at least 1 other perfume (excluding the one just added)
                val otherPerfumes = triedPerfumes.filter { it.perfumeId != perfumeKey }
                if (otherPerfumes.isEmpty()) {
                    AppLogger.info("SimilarityVM", "User has no other perfumes, not showing sheet")
                    _uiState.update { it.copy(isLoading = false, shouldShowSheet = false) }
                    return@launch
                }

                // Enrich tried perfumes with metadata
                val enrichedCollection = enrichTriedPerfumes(otherPerfumes)
                matcher = searchIndex.matcher()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        addedPerfume = addedPerfume,
                        userCollection = enrichedCollection,
                        shouldShowSheet = true
                    )
                }

                AppLogger.info("SimilarityVM", "Initialized with ${enrichedCollection.size} collection items")

            } catch (e: Exception) {
                AppLogger.error("SimilarityVM", "Error initializing", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        shouldShowSheet = false,
                        error = e.message
                    )
                }
            }
        }
    }

    /**
     * Save the similarity opinion
     */
    fun saveSimilarityOpinion(similarTo: String, similarityPercent: Int) {
        val addedPerfume = _uiState.value.addedPerfume ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }

            val result = similarityOpinionService.saveSimilarityOpinion(
                perfumeAdded = addedPerfume.key,
                similarTo = similarTo,
                similarityPercent = similarityPercent
            )

            result.onSuccess {
                AppLogger.info("SimilarityVM", "Saved similarity: ${addedPerfume.key} -> $similarTo ($similarityPercent%)")
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveSuccess = true
                    )
                }
            }.onFailure { e ->
                AppLogger.error("SimilarityVM", "Failed to save similarity", e)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = e.message
                    )
                }
            }
        }
    }

    /**
     * Dismiss the sheet
     */
    fun dismiss() {
        _uiState.update { it.copy(shouldShowSheet = false) }
    }

    /**
     * Clear error
     */
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * Enrich tried perfumes with metadata from the index
     */
    private suspend fun enrichTriedPerfumes(items: List<TriedPerfume>): List<EnrichedTriedPerfume> {
        if (items.isEmpty()) return emptyList()

        val perfumeIds = items.map { it.perfumeId }
        val metadataMap = metadataIndexManager.getByIdsOrKeys(perfumeIds)

        return items.map { item ->
            val metadata = metadataMap[item.perfumeId]
            EnrichedTriedPerfume(
                perfumeId = item.perfumeId,
                perfumeName = metadata?.name ?: item.perfumeId.replace("_", " "),
                perfumeBrand = metadata?.brandName?.ifBlank { formatBrandKey(metadata.brand) }
                    ?: formatBrandKey(item.perfumeId.substringBefore("_")),
                perfumeImageURL = metadata?.imageURL,
                family = metadata?.family,
                perfumeGender = metadata?.gender,
                personalRating = item.rating,
                globalRating = metadata?.currentRating
            )
        }
    }

    private fun formatBrandKey(key: String): String {
        return key.replace("_", " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
    }
}
