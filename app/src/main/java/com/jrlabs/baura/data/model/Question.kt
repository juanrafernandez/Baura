package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Question model - equivalent to Question.swift
 * Questions for the olfactory test
 *
 * NOTE: No usar @DocumentId porque algunos documentos tienen campo 'id'.
 * El id se asigna manualmente con doc.id después de parsear.
 */
@Serializable
data class Question(
    // ID se asigna manualmente desde document.id
    val id: String = "",
    val key: String = "",
    @get:PropertyName("questionType")
    @set:PropertyName("questionType")
    var questionType: String = "",
    val order: Int = 0,
    val category: String = "",
    val text: String = "",
    val subtitle: String? = null,
    @get:PropertyName("stepType")
    @set:PropertyName("stepType")
    var stepType: String? = null,
    val placeholder: String? = null,

    @get:PropertyName("multiSelect")
    @set:PropertyName("multiSelect")
    var multiSelect: Boolean? = null,
    @get:PropertyName("minSelections")
    @set:PropertyName("minSelections")
    var minSelections: Int? = null,
    @get:PropertyName("maxSelections")
    @set:PropertyName("maxSelections")
    var maxSelections: Int? = null,
    val weight: Int? = null,

    @SerialName("dataSource")
    @get:PropertyName("dataSource")
    @set:PropertyName("dataSource")
    var dataSource: String? = null,
    @get:PropertyName("skipOption")
    @set:PropertyName("skipOption")
    var skipOption: SkipOption? = null,

    val flow: String? = null,
    @get:PropertyName("flowType")
    @set:PropertyName("flowType")
    var flowType: String? = null,
    @get:PropertyName("isConditional")
    @set:PropertyName("isConditional")
    var isConditional: Boolean? = null,
    @get:PropertyName("conditionalRules")
    @set:PropertyName("conditionalRules")
    var conditionalRules: Map<String, String>? = null,

    @get:PropertyName("uiConfig")
    @set:PropertyName("uiConfig")
    var uiConfig: UIConfig? = null,
    val options: List<QuestionOption> = emptyList(),

    // Translations
    val translations: QuestionTranslations? = null,

    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    @kotlinx.serialization.Transient
    var createdAt: Timestamp? = null,
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    @kotlinx.serialization.Transient
    var updatedAt: Timestamp? = null
) {
    /**
     * Get localized text
     */
    fun getLocalizedText(language: String = "es"): String {
        return when (language) {
            "en" -> translations?.en?.text ?: text
            else -> translations?.es?.text ?: text
        }
    }

    /**
     * Get localized subtitle
     */
    fun getLocalizedSubtitle(language: String = "es"): String? {
        return when (language) {
            "en" -> translations?.en?.subtitle ?: subtitle
            else -> translations?.es?.subtitle ?: subtitle
        }
    }
}

/**
 * Question option - equivalent to Option in iOS
 */
@Serializable
data class QuestionOption(
    val id: String = "",
    val label: String = "",
    val value: String = "",
    val description: String = "",
    @get:PropertyName("image_asset")
    @set:PropertyName("image_asset")
    var imageAsset: String = "",

    // Scoring Data (for personal profile test)
    val families: Map<String, Int> = emptyMap(),
    @kotlinx.serialization.Transient
    val metadata: OptionMetadata? = null,

    // Gift Question Fields
    val nextFlow: String? = null,
    val route: String? = null,
    @kotlinx.serialization.Transient
    val filters: Map<String, Any>? = null,
    val weights: Map<String, Double>? = null,
    val personalities: List<String>? = null,
    val occasions: List<String>? = null,
    val seasons: List<String>? = null,
    val intensity: List<String>? = null,
    val projection: List<String>? = null,
    val priceRange: List<String>? = null,

    // Translations
    val translations: OptionTranslations? = null
) {
    /**
     * Get localized label
     */
    fun getLocalizedLabel(language: String = "es"): String {
        return when (language) {
            "en" -> translations?.en?.label ?: label
            else -> translations?.es?.label ?: label
        }
    }

    /**
     * Get localized description
     */
    fun getLocalizedDescription(language: String = "es"): String {
        return when (language) {
            "en" -> translations?.en?.description ?: description
            else -> translations?.es?.description ?: description
        }
    }
}

/**
 * Option metadata - equivalent to OptionMetadata in iOS
 * Note: Some fields (presence, intensity, projection, yearRange) can be String or List in Firestore,
 * so we use Any? and convert as needed
 */
data class OptionMetadata(
    val gender: String? = null,
    val genderType: String? = null,
    val genderFilter: List<String>? = null,
    val occasion: List<String>? = null,
    val season: List<String>? = null,
    val personality: List<String>? = null,
    @kotlinx.serialization.Transient
    val intensity: Any? = null,          // Can be String or List<String>
    val intensityMax: String? = null,
    val duration: List<String>? = null,
    @kotlinx.serialization.Transient
    val projection: Any? = null,         // Can be String or List<String>
    @kotlinx.serialization.Transient
    val presence: Any? = null,           // Can be String or List<String>
    val excludeFamilies: List<String>? = null,
    val excludeNotes: List<String>? = null,
    val mustContainNotes: List<String>? = null,
    val heartNotesBonus: List<String>? = null,
    val baseNotesBonus: List<String>? = null,
    val phasePreference: String? = null,
    val discoveryMode: String? = null,
    val priceRange: List<String>? = null,
    val marketSegment: List<String>? = null,
    val lineType: List<String>? = null,
    @kotlinx.serialization.Transient
    val yearRange: Any? = null,          // Can be String or Map
    val region: String? = null
) {
    /** Get presence as String (takes first element if it's a list) */
    fun getPresenceString(): String? = when (presence) {
        is String -> presence
        is List<*> -> (presence as? List<*>)?.firstOrNull()?.toString()
        else -> null
    }

    /** Get intensity as String */
    fun getIntensityString(): String? = when (intensity) {
        is String -> intensity
        is List<*> -> (intensity as? List<*>)?.firstOrNull()?.toString()
        else -> null
    }

    /** Get projection as String */
    fun getProjectionString(): String? = when (projection) {
        is String -> projection
        is List<*> -> (projection as? List<*>)?.firstOrNull()?.toString()
        else -> null
    }
}

/**
 * Skip option configuration
 */
@Serializable
data class SkipOption(
    val enabled: Boolean = false,
    val text: String? = null
)

/**
 * UI configuration for the question
 */
@Serializable
data class UIConfig(
    val layout: String? = null,
    val columns: Int? = null,
    @get:PropertyName("showImages")
    @set:PropertyName("showImages")
    var showImages: Boolean? = null,
    @get:PropertyName("showDescriptions")
    @set:PropertyName("showDescriptions")
    var showDescriptions: Boolean? = null,
    @get:PropertyName("imageSize")
    @set:PropertyName("imageSize")
    var imageSize: String? = null
)

/**
 * Question translations
 */
@Serializable
data class QuestionTranslations(
    val es: QuestionLocalization? = null,
    val en: QuestionLocalization? = null
)

/**
 * Localization for question
 */
@Serializable
data class QuestionLocalization(
    val text: String? = null,
    val subtitle: String? = null,
    val description: String? = null
)

/**
 * Option translations
 */
@Serializable
data class OptionTranslations(
    val es: OptionLocalization? = null,
    val en: OptionLocalization? = null
)

/**
 * Localization for option
 */
@Serializable
data class OptionLocalization(
    val label: String? = null,
    val description: String? = null
)
