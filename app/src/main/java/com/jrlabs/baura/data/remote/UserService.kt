package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.model.User
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UserService - Manages user profile data
 * Equivalent to UserService.swift
 */
@Singleton
class UserService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val currentUserId: String?
        get() = auth.currentUser?.uid

    /**
     * Get current user as Flow
     */
    fun getCurrentUserFlow(): Flow<User?> = callbackFlow {
        val userId = currentUserId
        if (userId == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val listener = firestore.collection(COLLECTION_USERS)
            .document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.error("UserService", "Error listening to user", error)
                    return@addSnapshotListener
                }
                val user = snapshot?.toObject(User::class.java)?.copy(id = snapshot.id)
                trySend(user)
            }

        awaitClose { listener.remove() }
    }

    /**
     * Get current user
     */
    suspend fun getCurrentUser(): User? {
        val userId = currentUserId ?: return null
        return try {
            val snapshot = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .get()
                .await()
            snapshot.toObject(User::class.java)?.copy(id = snapshot.id)
        } catch (e: Exception) {
            AppLogger.error("UserService", "Failed to get user", e)
            null
        }
    }

    /**
     * Update user profile
     */
    suspend fun updateUser(
        displayName: String? = null,
        photoUrl: String? = null
    ): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to Timestamp.now()
            )
            displayName?.let { updates["displayName"] = it }
            photoUrl?.let { updates["photoURL"] = it }

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error("UserService", "Failed to update user", e)
            Result.failure(e)
        }
    }

    /**
     * Update user display name (convenience method)
     */
    suspend fun updateUserDisplayName(userId: String, displayName: String): Result<Unit> {
        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .update(
                    mapOf(
                        "displayName" to displayName,
                        "updatedAt" to Timestamp.now()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error("UserService", "Failed to update display name", e)
            Result.failure(e)
        }
    }

    /**
     * Get user by ID
     */
    suspend fun getUserById(userId: String): User? {
        return try {
            val snapshot = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .get()
                .await()
            snapshot.toObject(User::class.java)?.copy(id = snapshot.id)
        } catch (e: Exception) {
            AppLogger.error("UserService", "Failed to get user by ID", e)
            null
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
    }
}
