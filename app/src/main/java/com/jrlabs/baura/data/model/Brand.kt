package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Brand model - equivalent to Brand.swift
 */
@Serializable
data class Brand(
    @DocumentId
    val id: String = "",
    val name: String = "",
    val key: String = "",
    val country: String? = null,
    val region: String = "european",
    val description: String? = null,
    @get:PropertyName("imageURL")
    @set:PropertyName("imageURL")
    var imageURL: String? = null,
    @get:PropertyName("logoURL")
    @set:PropertyName("logoURL")
    var logoURL: String? = null,
    @get:PropertyName("marketSegment")
    @set:PropertyName("marketSegment")
    var marketSegment: String? = null,
    @get:PropertyName("perfumeCount")
    @set:PropertyName("perfumeCount")
    var perfumeCount: Int = 0,
    val perfumist: List<String> = emptyList(),
    val translations: Map<String, BrandTranslation>? = null,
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
         * Create Brand from Firestore document data with translations
         */
        fun fromFirestore(
            id: String,
            data: Map<String, Any?>,
            language: String = "es"
        ): Brand {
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
            return Brand(
                id = id,
                key = data["key"] as? String ?: id,
                name = name,
                description = description,
                imageURL = data["imageURL"] as? String,
                logoURL = data["logoURL"] as? String,
                country = data["country"] as? String,
                region = data["region"] as? String ?: "european",
                marketSegment = data["marketSegment"] as? String,
                perfumeCount = (data["perfumeCount"] as? Long)?.toInt() ?: 0,
                perfumist = (data["perfumist"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp
            )
        }
    }
}

/**
 * Brand translation
 */
@Serializable
data class BrandTranslation(
    val name: String? = null,
    val description: String? = null
)
