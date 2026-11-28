package com.jrlabs.baura.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.model.Note
import com.jrlabs.baura.data.remote.NotesService
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * NotesViewModel - Manages aromatic notes data for the UI
 * Equivalent to NotesViewModel.swift in iOS
 *
 * Features:
 * - Load and cache notes
 * - Helper methods for note lookup
 */
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val notesService: NotesService
) : ViewModel() {

    companion object {
        private const val TAG = "NotesViewModel"
    }

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /**
     * Load initial notes data
     */
    fun loadInitialData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val loadedNotes = notesService.getAllNotes()
                _notes.value = loadedNotes
                AppLogger.info(TAG, "Notes loaded successfully. Total: ${loadedNotes.size}")
            } catch (e: Exception) {
                handleError("Error loading notes: ${e.message}")
                AppLogger.error(TAG, "Failed to load notes", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Handle error messages
     */
    private fun handleError(message: String) {
        _errorMessage.value = message
    }

    /**
     * Get note by key
     */
    fun getNoteByKey(key: String): Note? {
        return _notes.value.find { it.key == key }
    }

    /**
     * Get note by ID
     */
    fun getNoteById(id: String): Note? {
        return _notes.value.find { it.id == id }
    }

    /**
     * Get note name for a given key
     * @param language Language code ("es" or "en")
     */
    fun getNoteName(noteKey: String, language: String = "es"): String {
        val note = _notes.value.find { it.key == noteKey }
        return note?.getLocalizedName(language) ?: noteKey.replaceFirstChar { it.uppercase() }
    }

    /**
     * Search notes by query
     * @param query Search query
     * @param language Language code for searching
     * @return List of matching notes
     */
    fun searchNotes(query: String, language: String = "es"): List<Note> {
        if (query.isBlank()) return _notes.value

        val lowercaseQuery = query.lowercase()
        return _notes.value.filter { note ->
            note.getLocalizedName(language).lowercase().contains(lowercaseQuery) ||
            note.key.lowercase().contains(lowercaseQuery)
        }
    }

    /**
     * Get notes by category (top, heart, base)
     */
    fun getNotesByCategory(category: String): List<Note> {
        return _notes.value.filter { it.category == category }
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        AppLogger.debug(TAG, "NotesViewModel cleared")
    }
}
