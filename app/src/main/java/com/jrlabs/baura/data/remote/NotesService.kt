package com.jrlabs.baura.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.model.Note
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NotesService - Fetches aromatic notes from Firebase
 */
@Singleton
class NotesService @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager
) {
    companion object {
        const val COLLECTION_NOTES = "notes"
        private const val CACHE_KEY_ALL_NOTES = "all_notes"
    }

    /**
     * Get all notes from Firebase
     */
    suspend fun getAllNotes(): List<Note> {
        // Try cache first
        val cached = cacheManager.load<List<Note>>(CACHE_KEY_ALL_NOTES)
        if (cached != null) {
            AppLogger.Cache.hit(CACHE_KEY_ALL_NOTES)
            return cached
        }

        return try {
            val snapshot = firestore.collection(COLLECTION_NOTES)
                .get()
                .await()

            val notes = snapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(Note::class.java)?.copy(id = doc.id)
                } catch (e: Exception) {
                    AppLogger.warning("NotesService", "Failed to parse note ${doc.id}: ${e.message}")
                    null
                }
            }

            AppLogger.info("NotesService", "Loaded ${notes.size} notes from Firebase")

            // Cache the results
            if (notes.isNotEmpty()) {
                cacheManager.save(notes, CACHE_KEY_ALL_NOTES)
                AppLogger.Cache.save(CACHE_KEY_ALL_NOTES)
            }

            notes
        } catch (e: Exception) {
            AppLogger.error("NotesService", "Failed to get notes", e)
            emptyList()
        }
    }

    /**
     * Get note names for searching (localized)
     */
    suspend fun getNoteNames(language: String = "es"): List<String> {
        val notes = getAllNotes()
        return notes.map { it.getLocalizedName(language) }.distinct().sorted()
    }

    /**
     * Clear notes cache
     */
    suspend fun clearCache() {
        cacheManager.clearCacheByPattern(CACHE_KEY_ALL_NOTES)
    }
}
