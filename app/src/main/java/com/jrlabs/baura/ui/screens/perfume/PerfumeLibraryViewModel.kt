package com.jrlabs.baura.ui.screens.perfume

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.WishlistItem
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.WishlistService
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Si el perfume está en probados y en la lista de deseos. Probados se guarda por key y deseos por id */
data class PerfumeLibraryState(
    val triedPerfume: TriedPerfume? = null,
    val isInWishlist: Boolean = false,
    /** Ids con los que está en la lista de deseos (id y key, por si quedan registros antiguos) */
    val wishlistIds: Set<String> = emptySet(),
    val isLoaded: Boolean = false,
    val isSaving: Boolean = false,
    /** Recién marcado como probado: se propone añadir la opinión */
    val offerOpinion: Boolean = false
) {
    val isTried: Boolean get() = triedPerfume != null

    companion object {
        fun of(perfume: Perfume, tried: List<TriedPerfume>, wishlist: List<WishlistItem>): PerfumeLibraryState {
            val ids = setOf(perfume.key, perfume.id).filter { it.isNotEmpty() }.toSet()
            val wishlistIds = wishlist.map { it.perfumeId }.filter { it in ids }.toSet()
            return PerfumeLibraryState(
                triedPerfume = tried.firstOrNull { it.perfumeId in ids },
                isInWishlist = wishlistIds.isNotEmpty(),
                wishlistIds = wishlistIds,
                isLoaded = true
            )
        }
    }
}

/**
 * Probados y lista de deseos desde la ficha (P1.5, como PerfumeDetailView.swift):
 * - marcar como probado lo guarda sin opinión, lo quita de la lista de deseos y propone opinar;
 * - probado y deseado son excluyentes: con el perfume probado, el corazón no se puede usar;
 * - quitar de probados se confirma antes (se pierde la opinión).
 */
@HiltViewModel
class PerfumeLibraryViewModel @Inject constructor(
    private val triedPerfumeService: TriedPerfumeService,
    private val wishlistService: WishlistService
) : ViewModel() {

    private val _state = MutableStateFlow(PerfumeLibraryState())
    val state: StateFlow<PerfumeLibraryState> = _state.asStateFlow()

    private var perfume: Perfume? = null

    fun bind(perfume: Perfume) {
        if (this.perfume?.key == perfume.key) return
        this.perfume = perfume
        viewModelScope.launch {
            combine(triedPerfumeService.getTriedPerfumesFlow(), wishlistService.getWishlistFlow()) { tried, wishlist ->
                PerfumeLibraryState.of(perfume, tried, wishlist)
            }.collect { live ->
                _state.update { live.copy(isSaving = it.isSaving, offerOpinion = it.offerOpinion) }
            }
        }
    }

    /** Lo añade a probados sin opinión (por key, como iOS) y lo quita de la lista de deseos */
    fun markAsTried() {
        val perfume = perfume ?: return
        val current = _state.value
        if (current.isTried || current.isSaving || perfume.key.isEmpty()) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            triedPerfumeService.addTriedPerfume(TriedPerfume(id = perfume.key, perfumeId = perfume.key))
                .onSuccess {
                    current.wishlistIds.forEach { wishlistService.removeFromWishlist(it) }
                    AppLogger.info(TAG, "Marked as tried from the page: ${perfume.key}")
                    _state.update { it.copy(isSaving = false, offerOpinion = true) }
                }
                .onFailure { e ->
                    AppLogger.error(TAG, "Could not mark as tried", e)
                    _state.update { it.copy(isSaving = false) }
                }
        }
    }

    fun onOpinionPromptHandled() = _state.update { it.copy(offerOpinion = false) }

    /** Lo quita de probados (y con él la opinión). La ficha lo confirma antes */
    fun removeFromTried(onRemoved: () -> Unit = {}) {
        val tried = _state.value.triedPerfume ?: return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            triedPerfumeService.removeTriedPerfume(tried.perfumeId)
                .onSuccess { onRemoved() }
                .onFailure { e -> AppLogger.error(TAG, "Could not remove from tried", e) }
            _state.update { it.copy(isSaving = false) }
        }
    }

    fun addToWishlist() {
        val perfume = perfume ?: return
        if (_state.value.isTried) return
        viewModelScope.launch { wishlistService.addToWishlist(perfume.id.ifEmpty { perfume.key }) }
    }

    fun removeFromWishlist() {
        val ids = _state.value.wishlistIds
        viewModelScope.launch { ids.forEach { wishlistService.removeFromWishlist(it) } }
    }

    private companion object {
        const val TAG = "PerfumeLibrary"
    }
}
