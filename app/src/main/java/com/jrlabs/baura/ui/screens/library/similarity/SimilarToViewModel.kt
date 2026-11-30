package com.jrlabs.baura.ui.screens.library.similarity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.SimilarityOpinion
import com.jrlabs.baura.data.remote.SimilarityOpinionService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.domain.search.PerfumeSearchIndex
import com.jrlabs.baura.domain.search.PerfumeSearchMatcher
import com.jrlabs.baura.ui.screens.library.EnrichedTriedPerfume
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Un voto "se parece a" del usuario: el otro perfume y el porcentaje */
data class SimilarToVote(val opinion: SimilarityOpinion, val other: EnrichedTriedPerfume) {
    val percent: Int get() = opinion.similarityPercent
}

data class SimilarToUiState(
    val perfume: PerfumeMetadata? = null,
    val votes: List<SimilarToVote> = emptyList(),
    val collection: List<EnrichedTriedPerfume> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false
)

/**
 * "Se parece a…" en la ficha de un perfume probado: votar a qué perfumes se parece y ver, cambiar o quitar
 * esos votos. Equivale a SimilarToVotesSheet y al botón similarToButton de PerfumeDetailView.swift.
 */
@HiltViewModel
class SimilarToViewModel @Inject constructor(
    private val similarityService: SimilarityOpinionService,
    private val triedPerfumeService: TriedPerfumeService,
    private val metadataIndexManager: MetadataIndexManager,
    private val searchIndex: PerfumeSearchIndex
) : ViewModel() {

    private val _uiState = MutableStateFlow(SimilarToUiState())
    val uiState: StateFlow<SimilarToUiState> = _uiState.asStateFlow()

    private var matcher: PerfumeSearchMatcher? = null

    fun load(perfumeKey: String) {
        viewModelScope.launch {
            val perfume = metadataIndexManager.getByIdOrKey(perfumeKey)
            val tried = triedPerfumeService.getTriedPerfumes()
            val collection = tried.filter { it.perfumeId != perfumeKey }.mapNotNull { enrich(it.perfumeId) }
            _uiState.update { it.copy(perfume = perfume, collection = collection) }
            reloadVotes()
            matcher = searchIndex.matcher()
        }
    }

    /** Buscador del selector: cualquier perfume del catálogo, por palabras */
    fun search(query: String): List<EnrichedTriedPerfume> =
        matcher?.search(query, limit = 30)?.map { enrich(it) }.orEmpty()

    fun save(otherKey: String, percent: Int) {
        val key = _uiState.value.perfume?.key ?: return
        _uiState.update { it.copy(isSaving = true, saveSuccess = false) }
        viewModelScope.launch {
            similarityService.saveSimilarityOpinion(key, otherKey, percent)
                .onSuccess { _uiState.update { it.copy(isSaving = false, saveSuccess = true) } }
                .onFailure { e ->
                    AppLogger.error(TAG, "Could not save similarity vote", e)
                    _uiState.update { it.copy(isSaving = false) }
                }
            reloadVotes()
        }
    }

    fun remove(vote: SimilarToVote) {
        val id = vote.opinion.id ?: SimilarityOpinion.generateOpinionId(vote.opinion.perfumeAdded, vote.opinion.similarTo)
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            similarityService.removeSimilarityOpinionById(id)
                .onFailure { e -> AppLogger.error(TAG, "Could not remove similarity vote", e) }
            _uiState.update { it.copy(isSaving = false) }
            reloadVotes()
        }
    }

    fun clearSaveSuccess() = _uiState.update { it.copy(saveSuccess = false) }

    private suspend fun reloadVotes() {
        val key = _uiState.value.perfume?.key ?: return
        val votes = similarityService.fetchOpinionsForPerfume(key).mapNotNull { opinion ->
            enrich(otherKey(opinion, key))?.let { SimilarToVote(opinion, it) }
        }.sortedByDescending { it.percent }
        _uiState.update { it.copy(votes = votes, isLoading = false) }
    }

    private suspend fun enrich(key: String): EnrichedTriedPerfume? = metadataIndexManager.getByIdOrKey(key)?.let { enrich(it) }

    private fun enrich(metadata: PerfumeMetadata) = EnrichedTriedPerfume(
        perfumeId = metadata.key,
        perfumeName = metadata.name,
        perfumeBrand = metadata.toPerfume().brandName,
        perfumeImageURL = metadata.imageURL,
        family = metadata.family,
        perfumeGender = metadata.gender,
        personalRating = 0.0,
        globalRating = metadata.currentRating
    )

    companion object {
        private const val TAG = "SimilarToVM"

        /** El otro perfume del voto, esté este como "añadido" o como "se parece a" */
        fun otherKey(opinion: SimilarityOpinion, perfumeKey: String): String =
            if (opinion.perfumeAdded == perfumeKey) opinion.similarTo else opinion.perfumeAdded
    }
}
