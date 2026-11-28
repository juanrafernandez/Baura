package com.jrlabs.baura.domain.recommendation

import com.jrlabs.baura.data.model.Question
import com.jrlabs.baura.config.AppConstants

/**
 * Sistema de Estrategias de Procesamiento de Preguntas
 * Equivalent to QuestionProcessingStrategy.swift
 *
 * Define cómo cada tipo de pregunta contribuye al cálculo del perfil olfativo.
 * El algoritmo es único y flexible, adaptándose según los parámetros de cada pregunta.
 *
 * ## Tipos de Estrategia (determinados por `dataSource` o `questionType`)
 *
 * ### 1. `standard` (default)
 * - Usa `option.families` directamente
 * - Multiplica puntos por `question.weight`
 * - Extrae metadata de `option.metadata`
 *
 * ### 2. `perfume_database`
 * - Usuario selecciona perfumes de referencia
 * - Analiza cada perfume y extrae sus familias
 *
 * ### 3. `notes_database`
 * - Usuario selecciona notas específicas
 * - NO suma a familias (weight siempre = 0 efectivo para familias)
 * - Guarda notas en metadata para bonus directo en scoring
 *
 * ### 4. `brands_database`
 * - Usuario selecciona marcas (1-5)
 * - NO suma a familias
 * - Guarda marcas como FILTRO OBLIGATORIO en recomendaciones
 *
 * ### 5. `routing`
 * - `questionType: "routing"`
 * - NO contribuye a familias (weight = 0)
 * - Solo determina el siguiente flujo via `option.nextFlow`
 *
 * ### 6. `metadata_only`
 * - Preguntas con `weight: 0` explícito
 * - Solo extraen metadata (género, intensidad, familias a evitar)
 * - No contribuyen a family_scores
 */
enum class QuestionProcessingStrategy {
    /** Usa families directamente con weight */
    STANDARD,

    /** Analiza perfumes de referencia */
    PERFUME_DATABASE,

    /** Guarda notas para bonus (no suma familias) */
    NOTES_DATABASE,

    /** Filtro obligatorio de marcas */
    BRANDS_DATABASE,

    /** Solo routing, no contribuye */
    ROUTING,

    /** Solo extrae metadata */
    METADATA_ONLY;

    companion object {
        /**
         * Determina la estrategia basándose en los campos de la pregunta
         */
        fun determine(question: Question): QuestionProcessingStrategy {
            // 1. Routing explícito
            if (question.questionType.lowercase() == "routing") {
                return ROUTING
            }

            // 2. Tipos de autocomplete
            val questionType = question.questionType.lowercase()
            when {
                questionType.contains("autocomplete_perfumes") ||
                questionType.contains("perfume_database") -> return PERFUME_DATABASE

                questionType.contains("autocomplete_notes") ||
                questionType.contains("notes_database") -> return NOTES_DATABASE

                questionType.contains("autocomplete_brands") ||
                questionType.contains("brands_database") -> return BRANDS_DATABASE
            }

            // 3. DataSource explícito (fallback para compatibilidad)
            question.dataSource?.lowercase()?.let { dataSource ->
                when (dataSource) {
                    "perfume_database", "perfumes" -> return PERFUME_DATABASE
                    "notes_database", "notes" -> return NOTES_DATABASE
                    "brands_database", "brands" -> return BRANDS_DATABASE
                }
            }

            // 4. Metadata only si weight = 0
            if (question.weight == 0) {
                return METADATA_ONLY
            }

            // 5. Default: standard
            return STANDARD
        }
    }
}

/**
 * Valores especiales que pueden aparecer en option.families
 */
enum class SpecialFamilyValue(val value: String) {
    /** Heredar familias del perfume de referencia */
    INHERIT_FROM_REFERENCE("inherit_from_reference"),

    /** Complementar (no duplicar) el perfume de referencia */
    COMPLEMENT_REFERENCE("complement_reference");

    companion object {
        /**
         * Detecta si un diccionario de families contiene valores especiales
         */
        fun detect(families: Map<String, Int>): SpecialFamilyValue? {
            for (key in families.keys) {
                entries.find { it.value == key }?.let { return it }
            }
            return null
        }
    }
}

/**
 * Resultado del procesamiento de todas las preguntas
 */
data class QuestionProcessingResult(
    /** Puntos a sumar por familia */
    val familyContributions: MutableMap<String, Double> = mutableMapOf(),

    /** Metadata extraída */
    val metadata: ExtractedMetadata = ExtractedMetadata(),

    /** Filtros a aplicar en recomendaciones */
    val filters: ProfileFilters = ProfileFilters(),

    /** Perfumes de referencia (para inherit) */
    val referencePerfumeIds: MutableList<String> = mutableListOf()
)

/**
 * Metadata extraída de las respuestas
 */
data class ExtractedMetadata(
    var gender: String? = null,
    var genderFilter: MutableList<String> = mutableListOf(),
    var preferredOccasions: MutableList<String> = mutableListOf(),
    var preferredSeasons: MutableList<String> = mutableListOf(),
    var personalityTraits: MutableList<String> = mutableListOf(),
    var presencePreference: String? = null,
    var presenceMax: String? = null,
    var durationPreference: MutableList<String> = mutableListOf(),
    var projectionPreference: String? = null,
    var excludeFamilies: MutableList<String> = mutableListOf(),
    var excludeNotes: MutableList<String> = mutableListOf(),
    var preferredNotes: MutableList<String> = mutableListOf(),
    var mustContainNotes: MutableList<String> = mutableListOf(),
    var heartNotesBonus: MutableList<String> = mutableListOf(),
    var baseNotesBonus: MutableList<String> = mutableListOf(),
    var phasePreference: String? = null,
    var discoveryMode: String? = null,
    var referencePerfumes: MutableList<String> = mutableListOf(),

    // Accesibilidad (Flow A - pregunta A6)
    var priceRange: MutableList<String> = mutableListOf(),
    var marketSegment: MutableList<String> = mutableListOf(),
    var lineType: MutableList<String> = mutableListOf(),

    // Época del perfume (Flow B - pregunta B7)
    var yearRangePreference: String? = null,

    // Región/Tradición (Flow B - pregunta B8)
    var preferredRegions: MutableList<String> = mutableListOf()
) {
    /**
     * Merge con otra metadata
     */
    fun merge(other: ExtractedMetadata) {
        other.gender?.let { gender = it }
        if (other.genderFilter.isNotEmpty()) genderFilter = other.genderFilter
        preferredOccasions.addAll(other.preferredOccasions)
        preferredSeasons.addAll(other.preferredSeasons)
        personalityTraits.addAll(other.personalityTraits)
        other.presencePreference?.let { presencePreference = it }
        other.presenceMax?.let { presenceMax = it }
        durationPreference.addAll(other.durationPreference)
        other.projectionPreference?.let { projectionPreference = it }
        excludeFamilies.addAll(other.excludeFamilies)
        excludeNotes.addAll(other.excludeNotes)
        preferredNotes.addAll(other.preferredNotes)
        mustContainNotes.addAll(other.mustContainNotes)
        heartNotesBonus.addAll(other.heartNotesBonus)
        baseNotesBonus.addAll(other.baseNotesBonus)
        other.phasePreference?.let { phasePreference = it }
        other.discoveryMode?.let { discoveryMode = it }
        referencePerfumes.addAll(other.referencePerfumes)

        // Accesibilidad
        priceRange.addAll(other.priceRange)
        marketSegment.addAll(other.marketSegment)
        lineType.addAll(other.lineType)

        // Época y Región
        other.yearRangePreference?.let { yearRangePreference = it }
        preferredRegions.addAll(other.preferredRegions)
    }
}

/**
 * Filtros obligatorios extraídos del test para recomendaciones
 */
data class ProfileFilters(
    /** Marcas permitidas (si no está vacío, es filtro obligatorio) */
    val allowedBrands: MutableList<String> = mutableListOf(),

    /** Género requerido */
    var requiredGender: String? = null,

    /** Precio máximo */
    var maxPrice: String? = null,

    /** Intensidad máxima */
    var maxIntensity: String? = null
) {
    /** Si hay filtros activos */
    val hasActiveFilters: Boolean
        get() = allowedBrands.isNotEmpty() ||
                requiredGender != null ||
                maxPrice != null ||
                maxIntensity != null

    /**
     * Merge con otros filtros
     */
    fun merge(other: ProfileFilters) {
        allowedBrands.addAll(other.allowedBrands)
        other.requiredGender?.let { requiredGender = it }
        other.maxPrice?.let { maxPrice = it }
        other.maxIntensity?.let { maxIntensity = it }
    }
}

/**
 * Datos extraídos de un perfume de referencia
 */
data class PerfumeReferenceData(
    val perfumeId: String,
    val perfumeKey: String,
    val name: String,
    val brand: String,
    val family: String,
    val subfamilies: List<String>,
    val presence: String?,
    val price: String?,
    val gender: String
) {
    /**
     * Convierte a contribuciones de familia con un factor de herencia
     */
    fun toFamilyContributions(
        factor: Double = 1.0,
        basePoints: Double = 10.0
    ): Map<String, Double> {
        val contributions = mutableMapOf<String, Double>()

        // Familia principal: puntos base completos
        contributions[family] = basePoints * factor

        // Subfamilias: puntos proporcionales
        subfamilies.take(3).forEachIndexed { index, subfamily ->
            val subfamilyPoints = basePoints *
                AppConstants.Scoring.SUBFAMILY_MULTIPLIER *
                (1.0 - index * AppConstants.Scoring.SUBFAMILY_POSITION_DECREMENT)
            contributions[subfamily] = subfamilyPoints * factor
        }

        return contributions
    }
}
