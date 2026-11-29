package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import com.jrlabs.baura.data.model.enums.ExperienceLevel
import com.jrlabs.baura.data.model.enums.ProfileType
import kotlinx.serialization.Serializable

/**
 * UnifiedProfile - Result of the olfactory test
 * Equivalent to UnifiedProfile.swift
 */
@Serializable
data class UnifiedProfile(
    // Note: Don't use @DocumentId - conflicts with 'id' field stored in Firestore
    // ID is set manually from document.id after deserialization
    var id: String? = null,
    var name: String = "",

    @get:PropertyName("profileType")
    @set:PropertyName("profileType")
    var profileType: String = ProfileType.PERSONAL.value,

    @get:PropertyName("createdDate")
    @set:PropertyName("createdDate")
    @kotlinx.serialization.Transient
    var createdDate: Timestamp? = null,

    @get:PropertyName("updatedDate")
    @set:PropertyName("updatedDate")
    @kotlinx.serialization.Transient
    var updatedDate: Timestamp? = null,

    @get:PropertyName("experienceLevel")
    @set:PropertyName("experienceLevel")
    var experienceLevel: String = ExperienceLevel.BEGINNER.value,

    @get:PropertyName("flowType")
    @set:PropertyName("flowType")
    var flowType: String? = null,

    // Olfactory preferences
    @get:PropertyName("primaryFamily")
    @set:PropertyName("primaryFamily")
    var primaryFamily: String = "",
    val subfamilies: List<String> = emptyList(),
    @get:PropertyName("familyScores")
    @set:PropertyName("familyScores")
    var familyScores: Map<String, Double> = emptyMap(),

    // Gender preferences
    @get:PropertyName("genderPreference")
    @set:PropertyName("genderPreference")
    var genderPreference: String = "",
    @get:PropertyName("genderFilter")
    @set:PropertyName("genderFilter")
    var genderFilter: List<String> = emptyList(),

    // Additional metadata
    val metadata: UnifiedProfileMetadata = UnifiedProfileMetadata(),

    // Confidence metrics
    @get:PropertyName("confidenceScore")
    @set:PropertyName("confidenceScore")
    var confidenceScore: Double = 0.0,
    @get:PropertyName("answerCompleteness")
    @set:PropertyName("answerCompleteness")
    var answerCompleteness: Double = 0.0,

    // Recommendations
    @get:PropertyName("recommendedPerfumes")
    @set:PropertyName("recommendedPerfumes")
    var recommendedPerfumes: List<RecommendedPerfume>? = null,
    @get:PropertyName("dismissedPerfumeIds")
    @set:PropertyName("dismissedPerfumeIds")
    var dismissedPerfumeIds: List<String>? = null,

    // View filters
    @get:PropertyName("viewFilters")
    @set:PropertyName("viewFilters")
    var viewFilters: ViewFilters? = null,

    // Usage metadata
    @get:PropertyName("usageMetadata")
    @set:PropertyName("usageMetadata")
    var usageMetadata: ProfileUsageMetadata? = null,

    // Questions and answers from the test
    @get:PropertyName("questionsAndAnswers")
    @set:PropertyName("questionsAndAnswers")
    var questionsAndAnswers: List<QuestionAnswer>? = null,

    // Timestamp when recommendations were last updated (for incremental updates)
    @get:PropertyName("recommendationsUpdatedAt")
    @set:PropertyName("recommendationsUpdatedAt")
    // Se guarda en la caché local: sin él, el recálculo incremental de recomendaciones no funciona
    @kotlinx.serialization.Serializable(with = com.jrlabs.baura.data.model.serialization.TimestampSerializer::class)
    var recommendationsUpdatedAt: Timestamp? = null,

    // Order for sorting profiles (mapped to "orderIndex" in Firestore)
    @get:PropertyName("orderIndex")
    @set:PropertyName("orderIndex")
    var order: Int = 0,

    // Description of the profile (optional, user-editable)
    @get:PropertyName("descriptionProfile")
    @set:PropertyName("descriptionProfile")
    var descriptionProfile: String? = null,

    // Icon for the profile (optional)
    @get:PropertyName("icon")
    @set:PropertyName("icon")
    var icon: String? = null
) {
    /**
     * Display name - returns name or a default based on profile type
     */
    val displayName: String
        get() = name.ifBlank {
            if (profileType == ProfileType.GIFT.value) "Perfil de Regalo" else "Mi Perfil"
        }

    /**
     * Summary - generates a description based on primary family
     * Matches iOS UnifiedProfile.summary exactly
     */
    val summary: String
        get() = when (primaryFamily.lowercase()) {
            "aquatic", "acuaticos" -> "Perfumes frescos y acuáticos con notas marinas y ozónicas."
            "citrus", "citricos" -> "Perfumes vibrantes y energizantes con cítricos chispeantes."
            "floral", "florales" -> "Perfumes elegantes y románticos con el corazón de las flores."
            "fruity", "frutales" -> "Perfumes dulces y jugosos con frutas frescas y maduras."
            "gourmand" -> "Perfumes dulces y cálidos inspirados en postres y alimentos deliciosos."
            "green", "verdes" -> "Perfumes frescos y naturales con notas herbales y vegetales."
            "oriental", "orientales" -> "Perfumes opulentos y sensuales con especias y resinas exóticas."
            "spicy", "especiados" -> "Perfumes cálidos y audaces con especias aromáticas."
            "woody", "amaderados" -> "Perfumes cálidos y sofisticados con notas de maderas secas y resinosas."
            else -> "Perfil olfativo personalizado"
        }
    /**
     * Get profile type as enum
     */
    fun getProfileTypeEnum(): ProfileType {
        return ProfileType.fromValue(profileType) ?: ProfileType.PERSONAL
    }

    /**
     * Get experience level as enum
     */
    fun getExperienceLevelEnum(): ExperienceLevel {
        return ExperienceLevel.fromValue(experienceLevel) ?: ExperienceLevel.BEGINNER
    }

    /**
     * Get top families sorted by score
     */
    fun getTopFamilies(limit: Int = 3): List<Pair<String, Double>> {
        return familyScores.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
    }
}

/**
 * Profile metadata - additional information about the profile
 * Equivalent to UnifiedProfileMetadata.swift
 */
@Serializable
data class UnifiedProfileMetadata(
    // Context
    @get:PropertyName("preferredOccasions")
    @set:PropertyName("preferredOccasions")
    var preferredOccasions: List<String>? = null,
    @get:PropertyName("preferredSeasons")
    @set:PropertyName("preferredSeasons")
    var preferredSeasons: List<String>? = null,
    @get:PropertyName("personalityTraits")
    @set:PropertyName("personalityTraits")
    var personalityTraits: List<String>? = null,

    // Performance
    @get:PropertyName("presencePreference")
    @set:PropertyName("presencePreference")
    var presencePreference: String? = null,
    @get:PropertyName("presenceMax")
    @set:PropertyName("presenceMax")
    var presenceMax: String? = null,
    @get:PropertyName("durationPreference")
    @set:PropertyName("durationPreference")
    var durationPreference: List<String>? = null,
    @get:PropertyName("projectionPreference")
    @set:PropertyName("projectionPreference")
    var projectionPreference: String? = null,

    // Notes
    @get:PropertyName("preferredNotes")
    @set:PropertyName("preferredNotes")
    var preferredNotes: List<String>? = null,
    @get:PropertyName("mustContainNotes")
    @set:PropertyName("mustContainNotes")
    var mustContainNotes: List<String>? = null,
    @get:PropertyName("heartNotesBonus")
    @set:PropertyName("heartNotesBonus")
    var heartNotesBonus: List<String>? = null,
    @get:PropertyName("baseNotesBonus")
    @set:PropertyName("baseNotesBonus")
    var baseNotesBonus: List<String>? = null,

    // Exclusions
    @get:PropertyName("excludeFamilies")
    @set:PropertyName("excludeFamilies")
    var excludeFamilies: List<String>? = null,
    @get:PropertyName("excludeNotes")
    @set:PropertyName("excludeNotes")
    var excludeNotes: List<String>? = null,

    // Structure preferences (Profile C)
    @get:PropertyName("phasePreference")
    @set:PropertyName("phasePreference")
    var phasePreference: String? = null,
    @get:PropertyName("discoveryMode")
    @set:PropertyName("discoveryMode")
    var discoveryMode: String? = null,
    @get:PropertyName("structurePreference")
    @set:PropertyName("structurePreference")
    var structurePreference: String? = null,

    // Accessibility (Flow A)
    @get:PropertyName("priceRange")
    @set:PropertyName("priceRange")
    var priceRange: List<String>? = null,
    @get:PropertyName("preferredMarketSegments")
    @set:PropertyName("preferredMarketSegments")
    var preferredMarketSegments: List<String>? = null,
    @get:PropertyName("preferredLineTypes")
    @set:PropertyName("preferredLineTypes")
    var preferredLineTypes: List<String>? = null,

    // Year/Era (Flow B)
    @get:PropertyName("yearRangePreference")
    @set:PropertyName("yearRangePreference")
    var yearRangePreference: String? = null,

    // Region (Flow B)
    @get:PropertyName("preferredRegions")
    @set:PropertyName("preferredRegions")
    var preferredRegions: List<String>? = null,

    // Reference perfumes
    @get:PropertyName("referencePerfumes")
    @set:PropertyName("referencePerfumes")
    var referencePerfumes: List<String>? = null,

    // Brands filter (Gift flow)
    @get:PropertyName("allowedBrands")
    @set:PropertyName("allowedBrands")
    var allowedBrands: List<String>? = null,

    // Legacy fields for compatibility
    val seasons: List<String> = emptyList(),
    val occasions: List<String> = emptyList(),
    val personalities: List<String> = emptyList(),
    val intensity: String? = null,
    val projection: String? = null,
    val notes: List<String> = emptyList(),
    @get:PropertyName("preferredBrands")
    @set:PropertyName("preferredBrands")
    var preferredBrands: List<String> = emptyList(),
    @get:PropertyName("avoidedNotes")
    @set:PropertyName("avoidedNotes")
    var avoidedNotes: List<String> = emptyList()
) {
    /**
     * Nested class for type-safe access (equivalent to UnifiedProfile.Metadata in iOS)
     */
    companion object
}

/**
 * Recommended perfume with match percentage
 * Equivalent to RecommendedPerfume.swift
 */
@Serializable
data class RecommendedPerfume(
    @get:PropertyName("perfumeId")
    @set:PropertyName("perfumeId")
    var perfumeId: String = "",
    @get:PropertyName("matchPercentage")
    @set:PropertyName("matchPercentage")
    var matchPercentage: Double = 0.0,
    @get:PropertyName("matchReasons")
    @set:PropertyName("matchReasons")
    var matchReasons: List<String> = emptyList(),
    @get:PropertyName("isPrimary")
    @set:PropertyName("isPrimary")
    var isPrimary: Boolean = false,
    // Legacy field for compatibility
    val score: Double = 0.0
)

/**
 * View filters applied by user in AllPerfumesView
 * Equivalent to ViewFilters in iOS
 */
@Serializable
data class ViewFilters(
    @get:PropertyName("selectedRegions")
    @set:PropertyName("selectedRegions")
    var selectedRegions: List<String>? = null,

    @get:PropertyName("selectedPopularityRanges")
    @set:PropertyName("selectedPopularityRanges")
    var selectedPopularityRanges: List<String>? = null,

    @get:PropertyName("selectedEraRanges")
    @set:PropertyName("selectedEraRanges")
    var selectedEraRanges: List<String>? = null,

    @get:PropertyName("groupByCollection")
    @set:PropertyName("groupByCollection")
    var groupByCollection: Boolean? = null
) {
    /**
     * Check if any filters are active
     */
    val hasActiveFilters: Boolean
        get() = !selectedRegions.isNullOrEmpty() ||
                !selectedPopularityRanges.isNullOrEmpty() ||
                !selectedEraRanges.isNullOrEmpty() ||
                groupByCollection == true

    /**
     * Count of active filter categories
     */
    val activeFilterCount: Int
        get() {
            var count = 0
            if (!selectedRegions.isNullOrEmpty()) count++
            if (!selectedPopularityRanges.isNullOrEmpty()) count++
            if (!selectedEraRanges.isNullOrEmpty()) count++
            if (groupByCollection == true) count++
            return count
        }
}

/**
 * Profile usage metadata
 */
@Serializable
data class ProfileUsageMetadata(
    @get:PropertyName("lastViewedAt")
    @set:PropertyName("lastViewedAt")
    @kotlinx.serialization.Transient
    var lastViewedAt: Timestamp? = null,
    @get:PropertyName("viewCount")
    @set:PropertyName("viewCount")
    var viewCount: Int = 0,
    @get:PropertyName("recommendationsGenerated")
    @set:PropertyName("recommendationsGenerated")
    var recommendationsGenerated: Int = 0
)
