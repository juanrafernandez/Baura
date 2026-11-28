package com.jrlabs.baura.data.model

import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * QuestionAnswer - Stores a question-answer pair from the test
 * Equivalent to QuestionAnswer.swift
 */
@Serializable
data class QuestionAnswer(
    val id: String = UUID.randomUUID().toString(),
    @get:PropertyName("questionId")
    @set:PropertyName("questionId")
    var questionId: String = "",
    @get:PropertyName("answerId")
    @set:PropertyName("answerId")
    var answerId: String = ""
) {
    /**
     * Convert to map for Firestore
     */
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "questionId" to questionId,
            "answerId" to answerId
        )
    }

    companion object {
        /**
         * Create from Firestore map
         */
        fun fromMap(map: Map<String, Any>): QuestionAnswer? {
            val id = map["id"] as? String ?: return null
            val questionId = map["questionId"] as? String ?: return null
            val answerId = map["answerId"] as? String ?: return null
            return QuestionAnswer(id, questionId, answerId)
        }
    }
}
