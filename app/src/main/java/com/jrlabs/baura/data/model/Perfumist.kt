package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Perfumist - Represents a fragrance creator/perfumer
 * Equivalent to Perfumist.swift in iOS
 *
 * Firestore structure:
 * - id: Document ID
 * - translations: { "es": { "name": "..." }, "en": { "name": "..." } }
 * - imageUrl: Optional image URL
 * - createdAt: Timestamp
 * - updatedAt: Timestamp
 */
@Serializable
data class Perfumist(
    @DocumentId
    val id: String = "",

    val name: String = "",

    @PropertyName("imageUrl")
    val imageUrl: String? = null,

    val country: String = "",

    val year: Int = 0,

    @Transient
    val createdAt: Timestamp? = null,

    @Transient
    val updatedAt: Timestamp? = null
) {
    /**
     * Secondary constructor for creating from Firestore with translations
     */
    companion object {
        fun fromFirestore(
            id: String,
            data: Map<String, Any?>,
            language: String = "es"
        ): Perfumist {
            // Extract translations for current language
            @Suppress("UNCHECKED_CAST")
            val translations = data["translations"] as? Map<String, Any> ?: emptyMap()
            @Suppress("UNCHECKED_CAST")
            val langData = translations[language] as? Map<String, Any>
                ?: translations["es"] as? Map<String, Any>
                ?: emptyMap()

            val name = langData["name"] as? String
                ?: data["key"] as? String
                ?: ""

            return Perfumist(
                id = id,
                name = name,
                imageUrl = data["imageUrl"] as? String,
                country = data["country"] as? String ?: "",
                year = (data["year"] as? Long)?.toInt() ?: 0,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp
            )
        }
    }
}
