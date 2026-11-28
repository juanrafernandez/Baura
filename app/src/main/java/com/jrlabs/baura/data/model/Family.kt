package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Family model - Olfactory family
 * Equivalent to Family.swift
 */
@Serializable
data class Family(
    @DocumentId
    val id: String = "",
    val name: String = "",
    val key: String = "",
    val description: String? = null,
    @get:PropertyName("imageURL")
    @set:PropertyName("imageURL")
    var imageURL: String? = null,
    val color: String? = null,
    val subfamilies: List<String> = emptyList(),
    val keyNotes: List<String> = emptyList(),
    val associatedIngredients: List<String> = emptyList(),
    val averageIntensity: String = "medium",
    val recommendedSeason: List<String> = emptyList(),
    val associatedPersonality: List<String> = emptyList(),
    val occasion: List<String> = emptyList(),
    @get:PropertyName("perfumeCount")
    @set:PropertyName("perfumeCount")
    var perfumeCount: Int = 0,
    val translations: Map<String, FamilyTranslation>? = null,
    @Transient
    val createdAt: Timestamp? = null,
    @Transient
    val updatedAt: Timestamp? = null
) {
    /**
     * Get localized name
     */
    fun getLocalizedName(language: String = "es"): String {
        return translations?.get(language)?.name ?: name
    }

    /**
     * Get localized description
     */
    fun getLocalizedDescription(language: String = "es"): String? {
        return translations?.get(language)?.description ?: description
    }

    companion object {
        /**
         * Create Family from Firestore document data with translations
         */
        fun fromFirestore(
            id: String,
            data: Map<String, Any?>,
            language: String = "es"
        ): Family {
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
            val description = langData["description"] as? String
                ?: data["description"] as? String
                ?: ""

            @Suppress("UNCHECKED_CAST")
            return Family(
                id = id,
                key = data["key"] as? String ?: id,
                name = name,
                description = description,
                imageURL = data["imageURL"] as? String,
                color = data["familyColor"] as? String ?: data["color"] as? String ?: "#CCCCCC",
                keyNotes = (data["keyNotes"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                associatedIngredients = (data["associatedIngredients"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                averageIntensity = data["averageIntensity"] as? String ?: "medium",
                recommendedSeason = (data["recommendedSeason"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                associatedPersonality = (data["associatedPersonality"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                occasion = (data["occasion"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                perfumeCount = (data["perfumeCount"] as? Long)?.toInt() ?: 0,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp
            )
        }

        /**
         * Default family for unknown cases
         */
        val defaultFamily = Family(
            id = "",
            key = "default",
            name = "Familia Desconocida",
            description = "Esta es una familia predeterminada utilizada cuando no se encuentra la familia real.",
            color = "#CCCCCC"
        )
    }
}

/**
 * Family translation
 */
@Serializable
data class FamilyTranslation(
    val name: String? = null,
    val description: String? = null
)
