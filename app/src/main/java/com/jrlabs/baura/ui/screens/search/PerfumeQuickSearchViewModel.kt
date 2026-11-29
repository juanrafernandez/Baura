package com.jrlabs.baura.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.domain.search.PerfumeSearchIndex
import com.jrlabs.baura.domain.search.PerfumeSearchMatcher
import com.jrlabs.baura.domain.search.RecentPerfumesStore
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class QuickSearchUiState(
    val query: String = "",
    /** El índice ya está cargado y el buscador listo */
    val isReady: Boolean = false,
    val results: List<PerfumeMetadata> = emptyList(),
    val recents: List<PerfumeMetadata> = emptyList()
) {
    val trimmedQuery: String get() = query.trim()
}

/** Búsqueda rápida de Inicio. Equivale al estado de PerfumeQuickSearchView.swift */
@HiltViewModel
class PerfumeQuickSearchViewModel @Inject constructor(
    private val metadataIndexManager: MetadataIndexManager,
    private val searchIndex: PerfumeSearchIndex,
    private val recentStore: RecentPerfumesStore,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuickSearchUiState())
    val uiState: StateFlow<QuickSearchUiState> = _uiState.asStateFlow()

    /** Buscador sobre el índice; también lo usa el escáner */
    var matcher: PerfumeSearchMatcher? = null
        private set
    private var byKey: Map<String, PerfumeMetadata> = emptyMap()
    private var searchJob: Job? = null

    private val userId: String? get() = auth.currentUser?.uid

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val metadata = metadataIndexManager.getAllMetadata()
            byKey = metadata.associateBy { it.key } + metadata.associateBy { it.id }
            // Los recientes no esperan a que el buscador esté listo
            withContext(Dispatchers.Main) { _uiState.update { it.copy(recents = loadRecents()) } }
            matcher = searchIndex.matcher()
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(isReady = true) }
                updateResults()
            }
        }
    }

    /** Cada vez que se abre la hoja empieza vacía, con los recientes al día (el ViewModel vive con Inicio) */
    fun onSheetOpened() {
        _uiState.update { it.copy(query = "", results = emptyList(), recents = loadRecents()) }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        updateResults()
    }

    fun clearRecents() {
        userId?.let { recentStore.clear(it) }
        _uiState.update { it.copy(recents = emptyList()) }
    }

    /** Al abrir un perfume (buscado, reciente o leído por la cámara) pasa a ser el más reciente */
    fun onOpen(metadata: PerfumeMetadata) {
        userId?.let { recentStore.add(metadata.key, it) }
        AppLogger.info(TAG, "Quick search opened '${metadata.key}'")
        _uiState.update { it.copy(recents = loadRecents()) }
    }

    private fun loadRecents(): List<PerfumeMetadata> =
        userId?.let { uid -> recentStore.load(uid).mapNotNull { byKey[it] } }.orEmpty()

    private fun updateResults() {
        val query = _uiState.value.trimmedQuery
        searchJob?.cancel()
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            val results = matcher?.search(query).orEmpty()
            withContext(Dispatchers.Main) { _uiState.update { it.copy(results = results) } }
        }
    }

    private companion object {
        const val TAG = "QuickSearch"
    }
}
