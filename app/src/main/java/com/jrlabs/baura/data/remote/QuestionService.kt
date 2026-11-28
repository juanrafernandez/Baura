package com.jrlabs.baura.data.remote

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.model.Question
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

private val Context.questionPrefsDataStore by preferencesDataStore(name = "question_prefs")

/**
 * QuestionService - Manages test questions
 * Equivalent to QuestionsService.swift
 *
 * Uses collection "questions" with category filter:
 * - category_profile: Personal profile questions
 * - category_gift: Gift search questions
 * - evaluation: Tried perfume evaluation questions
 *
 * Update detection:
 * - Uses _metadata document with lastUpdatedAt field
 * - Checks once per session for updates
 * - If updates detected, invalidates all category caches
 */
@Singleton
class QuestionService @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager,
    @ApplicationContext private val context: Context
) {
    companion object {
        const val COLLECTION_QUESTIONS = "questions"
        const val CATEGORY_PROFILE = "category_profile"
        const val CATEGORY_GIFT = "category_gift"
        const val CATEGORY_EVALUATION = "evaluation"
        private val LAST_FIREBASE_UPDATE_KEY = doublePreferencesKey("questions_firebase_lastUpdatedAt")
    }

    // Flag to check updates only once per session (like iOS)
    private var hasCheckedForUpdates = false

    // Memory cache per category
    private val memoryCaches = mutableMapOf<String, List<Question>>()

    /**
     * Get questions for personal profile test
     */
    suspend fun getProfileQuestions(): List<Question> {
        return getQuestionsByCategory(CATEGORY_PROFILE)
    }

    /**
     * Get questions for gift search
     */
    suspend fun getGiftQuestions(): List<Question> {
        return getQuestionsByCategory(CATEGORY_GIFT)
    }

    /**
     * Get questions by category
     * Uses 3-tier caching: Memory → Disk → Firebase
     * Checks for updates once per session via _metadata document
     */
    suspend fun getQuestionsByCategory(category: String): List<Question> {
        // 1. Check memory cache (fastest)
        memoryCaches[category]?.let { cached ->
            AppLogger.debug("QuestionService", "Returned from MEMORY cache ($category): ${cached.size}")
            return cached
        }

        // 2. Check disk cache
        val cacheKey = "${CacheManager.KEY_QUESTIONS}_$category"
        val diskCached = cacheManager.load<List<Question>>(cacheKey)
        if (diskCached != null && diskCached.isNotEmpty()) {
            AppLogger.info("QuestionService", "Loaded ${diskCached.size} questions from disk cache ($category)")
            memoryCaches[category] = diskCached

            // Check for updates in background (only once per session)
            if (!hasCheckedForUpdates) {
                hasCheckedForUpdates = true
                CoroutineScope(Dispatchers.IO).launch {
                    val needsUpdate = checkForUpdates()
                    if (needsUpdate) {
                        AppLogger.info("QuestionService", "Updates detected - invalidating all category caches...")
                        invalidateAllCaches()
                    }
                }
            }

            return diskCached
        }

        // 3. Download from Firebase
        AppLogger.info("QuestionService", "No cache found for $category - fetching from Firebase...")
        return downloadQuestions(category)
    }

    /**
     * Download questions from Firebase and cache them
     */
    private suspend fun downloadQuestions(category: String): List<Question> {
        return try {
            val snapshot = firestore.collection(COLLECTION_QUESTIONS)
                .whereEqualTo("category", category)
                .get()
                .await()

            AppLogger.info("QuestionService", "Firestore returned ${snapshot.documents.size} documents for $category")

            val questions = snapshot.documents.mapNotNull { doc ->
                try {
                    val question = doc.toObject(Question::class.java)?.copy(id = doc.id)
                    // Debug: log dataSource for notes questions
                    if (question?.text?.contains("notas") == true || question?.dataSource != null) {
                        AppLogger.debug("QuestionService", "Question '${doc.id}': dataSource='${question?.dataSource}', text='${question?.text?.take(40)}...'")
                    }
                    question
                } catch (e: Exception) {
                    AppLogger.warning("QuestionService", "Failed to parse question ${doc.id}: ${e.message}")
                    null
                }
            }.sortedBy { it.order }

            if (questions.isNotEmpty()) {
                val cacheKey = "${CacheManager.KEY_QUESTIONS}_$category"
                cacheManager.save(questions, cacheKey)
                memoryCaches[category] = questions
                AppLogger.info("QuestionService", "Cached ${questions.size} questions ($category)")
            }

            questions
        } catch (e: Exception) {
            AppLogger.error("QuestionService", "Failed to get questions", e)
            emptyList()
        }
    }

    /**
     * Check for updates by reading _metadata document
     * Only makes 1 Firestore read to check if questions have been updated
     * Equivalent to checkForUpdates() in iOS QuestionsService
     */
    suspend fun checkForUpdates(): Boolean {
        return try {
            val metadataDoc = firestore.collection(COLLECTION_QUESTIONS)
                .document("_metadata")
                .get()
                .await()

            val serverTimestamp = metadataDoc.getTimestamp("lastUpdatedAt")
            if (serverTimestamp == null) {
                AppLogger.warning("QuestionService", "No _metadata document found - assuming no updates")
                return false
            }

            val serverDate = serverTimestamp.toDate().time / 1000.0
            val localTimestamp = context.questionPrefsDataStore.data.map { prefs ->
                prefs[LAST_FIREBASE_UPDATE_KEY] ?: 0.0
            }.first()

            AppLogger.debug("QuestionService", "Checking for updates: Server=${serverDate}, Local=$localTimestamp")

            if (serverDate > localTimestamp) {
                AppLogger.info("QuestionService", "Updates available! Server is newer.")
                // Save the new timestamp
                context.questionPrefsDataStore.edit { prefs ->
                    prefs[LAST_FIREBASE_UPDATE_KEY] = serverDate
                }
                return true
            }

            AppLogger.info("QuestionService", "Cache is up to date")
            false
        } catch (e: Exception) {
            AppLogger.error("QuestionService", "Error checking for updates", e)
            false
        }
    }

    /**
     * Invalidate all category caches (memory + disk)
     */
    private suspend fun invalidateAllCaches() {
        val categories = listOf(CATEGORY_PROFILE, CATEGORY_GIFT, CATEGORY_EVALUATION)
        for (category in categories) {
            memoryCaches.remove(category)
            cacheManager.delete("${CacheManager.KEY_QUESTIONS}_$category")
        }
        AppLogger.info("QuestionService", "All question caches invalidated")
    }

    /**
     * Legacy method - now uses category-based approach
     */
    suspend fun getQuestions(
        language: String = "es",
        flowType: String? = null
    ): List<Question> {
        // Map flowType to category
        val category = when (flowType) {
            "profile" -> CATEGORY_PROFILE
            "gift" -> CATEGORY_GIFT
            else -> CATEGORY_PROFILE
        }
        return getQuestionsByCategory(category)
    }

    /**
     * Get questions by experience level
     */
    suspend fun getQuestionsByLevel(
        language: String = "es",
        level: String
    ): List<Question> {
        val allQuestions = getQuestions(language)
        return allQuestions.filter { question ->
            question.flow == level || question.flow == null
        }
    }

    /**
     * Get question by ID
     */
    suspend fun getQuestionById(
        questionId: String,
        language: String = "es"
    ): Question? {
        return try {
            val collectionName = "questions_$language"
            val snapshot = firestore.collection(collectionName)
                .document(questionId)
                .get()
                .await()
            snapshot.toObject(Question::class.java)?.copy(id = snapshot.id)
        } catch (e: Exception) {
            AppLogger.error("QuestionService", "Failed to get question: $questionId", e)
            null
        }
    }

    /**
     * Get evaluation questions (category: evaluation)
     * Used for the tried perfume evaluation flow
     * Now uses unified getQuestionsByCategory for consistent caching
     */
    suspend fun fetchEvaluationQuestions(language: String = "es"): List<Question> {
        return getQuestionsByCategory(CATEGORY_EVALUATION)
    }

    /**
     * Clear questions cache
     */
    suspend fun clearCache() {
        cacheManager.clearCacheByPattern(CacheManager.KEY_QUESTIONS)
    }

    /**
     * Force reload all questions from Firebase (bypassing cache)
     * Use this when you know questions have been updated in Firestore
     */
    suspend fun forceReloadAllQuestions() {
        AppLogger.info("QuestionService", "Force reloading all questions from Firebase...")

        // Clear all caches
        val categories = listOf(CATEGORY_PROFILE, CATEGORY_GIFT, CATEGORY_EVALUATION)
        for (category in categories) {
            memoryCaches.remove(category)
            cacheManager.delete("${CacheManager.KEY_QUESTIONS}_$category")
        }

        // Reset update check flag
        hasCheckedForUpdates = false

        // Reset local timestamp to force next check to detect "update"
        context.questionPrefsDataStore.edit { prefs ->
            prefs[LAST_FIREBASE_UPDATE_KEY] = 0.0
        }

        AppLogger.info("QuestionService", "All caches cleared - questions will reload from Firebase on next request")
    }
}
