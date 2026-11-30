package com.jrlabs.baura.domain.recommendation

import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.utils.AppLogger
import kotlin.math.abs
import kotlin.math.min

/**
 * RecommendationScoring - Equivalent to RecommendationScoring.swift
 * Algoritmo de scoring para recomendaciones de perfumes
 *
 * ## Dos Fórmulas según el flujo:
 *
 * ### Fórmula SIN notas (Total: 100 pts):
 * - Familia Principal: 30 pts (con match cruzado)
 * - Subfamilias: 10 pts
 * - Personalidades: 14 pts
 * - Ocasiones: 16 pts
 * - Temporada: 10 pts
 * - Presence: 14 pts (basado en presencePreference del perfil)
 * - Duración: 6 pts
 *
 * ### Fórmula CON notas (Total: 100 pts):
 * - Familia Principal: 25 pts (con match cruzado)
 * - Subfamilias: 10 pts
 * - Personalidades: 12 pts
 * - Ocasiones: 14 pts
 * - Temporada: 9 pts
 * - Presence: 12 pts
 * - Duración: 6 pts
 * - Notas: 12 pts
 *
 * ## Match Cruzado de Familias:
 * - Match exacto familia: 100% de puntos
 * - Familia perfil en subfamilias perfume: 60% de puntos
 * - Familia perfume en subfamilias perfil: 50% de puntos
 */
object RecommendationScoring {

    // MARK: - Weight Configurations
    // Updated weights per iOS sync (Feb 2025)

    /** Pesos para fórmula SIN notas preferidas */
    object WeightsWithoutNotes {
        const val FAMILY = 32.0      // Was 30
        const val SUBFAMILIES = 10.0
        const val PERSONALITIES = 10.0  // Was 14
        const val OCCASIONS = 10.0   // Was 16
        const val SEASON = 11.0      // Was 10
        const val PRESENCE = 17.0    // Was 14
        const val DURATION = 10.0    // Was 6
        const val TOTAL = 100.0
    }

    /** Pesos para fórmula CON notas preferidas */
    object WeightsWithNotes {
        const val FAMILY = 27.0      // Was 25
        const val SUBFAMILIES = 10.0
        const val PERSONALITIES = 8.0   // Was 12
        const val OCCASIONS = 8.0    // Was 14
        const val SEASON = 9.0
        const val PRESENCE = 14.0    // Was 12
        const val DURATION = 8.0     // Was 6
        const val NOTES = 16.0       // Was 12
        const val TOTAL = 100.0
    }

    // MARK: - Score Breakdown

    data class ScoreBreakdown(
        val familyScore: Double,
        val familyMax: Double,
        val subfamilyScore: Double,
        val subfamilyMax: Double,
        val personalityScore: Double,
        val personalityMax: Double,
        val occasionScore: Double,
        val occasionMax: Double,
        val seasonScore: Double,
        val seasonMax: Double,
        val presenceScore: Double,
        val presenceMax: Double,
        val durationScore: Double,
        val durationMax: Double,
        val notesScore: Double,
        val notesMax: Double,
        val matchingNotes: List<String>,
        val hasNotesInFormula: Boolean
    ) {
        val total: Double
            get() = familyScore + subfamilyScore + personalityScore +
                    occasionScore + seasonScore + presenceScore +
                    durationScore + notesScore

        companion object {
            fun zero(withNotes: Boolean): ScoreBreakdown {
                return if (withNotes) {
                    ScoreBreakdown(
                        familyScore = 0.0, familyMax = WeightsWithNotes.FAMILY,
                        subfamilyScore = 0.0, subfamilyMax = WeightsWithNotes.SUBFAMILIES,
                        personalityScore = 0.0, personalityMax = WeightsWithNotes.PERSONALITIES,
                        occasionScore = 0.0, occasionMax = WeightsWithNotes.OCCASIONS,
                        seasonScore = 0.0, seasonMax = WeightsWithNotes.SEASON,
                        presenceScore = 0.0, presenceMax = WeightsWithNotes.PRESENCE,
                        durationScore = 0.0, durationMax = WeightsWithNotes.DURATION,
                        notesScore = 0.0, notesMax = WeightsWithNotes.NOTES,
                        matchingNotes = emptyList(),
                        hasNotesInFormula = true
                    )
                } else {
                    ScoreBreakdown(
                        familyScore = 0.0, familyMax = WeightsWithoutNotes.FAMILY,
                        subfamilyScore = 0.0, subfamilyMax = WeightsWithoutNotes.SUBFAMILIES,
                        personalityScore = 0.0, personalityMax = WeightsWithoutNotes.PERSONALITIES,
                        occasionScore = 0.0, occasionMax = WeightsWithoutNotes.OCCASIONS,
                        seasonScore = 0.0, seasonMax = WeightsWithoutNotes.SEASON,
                        presenceScore = 0.0, presenceMax = WeightsWithoutNotes.PRESENCE,
                        durationScore = 0.0, durationMax = WeightsWithoutNotes.DURATION,
                        notesScore = 0.0, notesMax = 0.0,
                        matchingNotes = emptyList(),
                        hasNotesInFormula = false
                    )
                }
            }
        }
    }

    // MARK: - Match Result

    data class PerfumeMatchResult(
        val perfumeKey: String,
        val totalScore: Double,
        val breakdown: ScoreBreakdown,
        val isExcluded: Boolean,
        val exclusionReason: String?
    )

    // MARK: - Check Exclusions

    fun checkExclusions(perfume: Perfume, profile: UnifiedProfile): String? {
        // Verificar familia excluida
        profile.metadata.excludeFamilies?.let { excludeFamilies ->
            if (excludeFamilies.isNotEmpty()) {
                val excludeLower = excludeFamilies.map { it.lowercase() }.toSet()

                if (excludeLower.contains(perfume.family.lowercase())) {
                    return "Familia '${perfume.family}' excluida"
                }

                for (subfamily in perfume.subfamilies) {
                    if (excludeLower.contains(subfamily.lowercase())) {
                        return "Subfamilia '$subfamily' excluida"
                    }
                }
            }
        }

        // Verificar notas excluidas
        profile.metadata.excludeNotes?.let { excludeNotes ->
            if (excludeNotes.isNotEmpty()) {
                val allNotes = (perfume.topNotes.orEmpty()) +
                        (perfume.heartNotes.orEmpty()) +
                        (perfume.baseNotes.orEmpty())
                val allNotesLower = allNotes.map { it.lowercase() }.toSet()
                val excludeNotesLower = excludeNotes.map { it.lowercase() }.toSet()

                val intersection = allNotesLower.intersect(excludeNotesLower)
                if (intersection.isNotEmpty()) {
                    return "Nota '${intersection.first()}' excluida"
                }
            }
        }

        return null
    }

    // MARK: - Debug Perfumes

    private val debugPerfumeKeys = setOf(
        "giorgio_armani_acqua_di_gio",
        "dior_miss_dior_eau_de_parfum_2021",
        "dior_sauvage",
        "lattafa_khamrah",
        "maison_francis_kurkdjian_baccarat_rouge_540",
        "dior_dior_homme_intense_2011"
    )

    private fun shouldDebugPerfume(perfumeKey: String): Boolean {
        return debugPerfumeKeys.contains(perfumeKey)
    }

    // MARK: - Main Scoring Function

    /**
     * Calcula el match de un perfume contra un perfil (0-100)
     * Usa fórmula CON notas si el perfil tiene preferredNotes, sino usa fórmula SIN notas
     */
    fun calculatePerfumeMatch(
        perfume: Perfume,
        profile: UnifiedProfile
    ): PerfumeMatchResult {
        val isDebugPerfume = shouldDebugPerfume(perfume.key)

        // 1. VERIFICAR EXCLUSIONES
        val exclusionReason = checkExclusions(perfume, profile)
        if (exclusionReason != null) {
            val hasNotes = !profile.metadata.preferredNotes.isNullOrEmpty()
            if (isDebugPerfume) {
                AppLogger.debug("${perfume.key} EXCLUIDO: $exclusionReason")
            }
            return PerfumeMatchResult(
                perfumeKey = perfume.key,
                totalScore = 0.0,
                breakdown = ScoreBreakdown.zero(hasNotes),
                isExcluded = true,
                exclusionReason = exclusionReason
            )
        }

        // 2. DETERMINAR QUÉ FÓRMULA USAR
        val preferredNotes = profile.metadata.preferredNotes.orEmpty()
        val useNotesFormula = preferredNotes.isNotEmpty()

        // 3. CALCULAR SCORES CON PESOS APROPIADOS
        val result = if (useNotesFormula) {
            calculateWithNotesFormula(perfume, profile, preferredNotes)
        } else {
            calculateWithoutNotesFormula(perfume, profile)
        }

        // 4. LOG DETALLADO PARA PERFUMES DE DEBUG
        if (isDebugPerfume) {
            printDetailedScoringLog(perfume, profile, result, useNotesFormula)
        }

        return result
    }

    // MARK: - Cross-Family Matching Helper

    /**
     * Calcula el score de familia con match cruzado
     * - Familia exacta: 100% de maxPoints
     * - Familia del perfil en subfamilias del perfume: 60% de maxPoints
     * - Subfamilias del perfil coinciden con familia del perfume: 50% de maxPoints
     */
    private fun calculateFamilyScoreWithCrossMatch(
        perfumeFamily: String,
        perfumeSubfamilies: List<String>,
        profileFamily: String,
        profileSubfamilies: List<String>,
        maxPoints: Double
    ): Double {
        val perfumeFamilyLower = perfumeFamily.lowercase()
        val profileFamilyLower = profileFamily.lowercase()
        val perfumeSubfamiliesLower = perfumeSubfamilies.map { it.lowercase() }.toSet()
        val profileSubfamiliesLower = profileSubfamilies.map { it.lowercase() }.toSet()

        // Match exacto de familia principal: 100%
        if (perfumeFamilyLower == profileFamilyLower) {
            return maxPoints
        }

        // Familia del perfil está en las subfamilias del perfume: 60%
        if (perfumeSubfamiliesLower.contains(profileFamilyLower)) {
            return maxPoints * 0.6
        }

        // Familia del perfume está en las subfamilias del perfil: 50%
        if (profileSubfamiliesLower.contains(perfumeFamilyLower)) {
            return maxPoints * 0.5
        }

        // Sin match de familia
        return 0.0
    }

    // MARK: - Formula WITHOUT Notes

    private fun calculateWithoutNotesFormula(
        perfume: Perfume,
        profile: UnifiedProfile
    ): PerfumeMatchResult {
        var totalScore = 0.0

        // 1. FAMILIA PRINCIPAL CON MATCH CRUZADO (30 puntos)
        val familyScore = calculateFamilyScoreWithCrossMatch(
            perfumeFamily = perfume.family,
            perfumeSubfamilies = perfume.subfamilies,
            profileFamily = profile.primaryFamily,
            profileSubfamilies = profile.subfamilies,
            maxPoints = WeightsWithoutNotes.FAMILY
        )
        totalScore += familyScore

        // 2. SUBFAMILIAS (10 puntos máximo)
        val profileSubfamilies = profile.subfamilies.map { it.lowercase() }.toSet()
        val perfumeSubfamilies = perfume.subfamilies.map { it.lowercase() }.toSet()
        val matchingSubfamilies = profileSubfamilies.intersect(perfumeSubfamilies)
        val subfamilyScore = min(matchingSubfamilies.size, 2).toDouble() * (WeightsWithoutNotes.SUBFAMILIES / 2.0)
        totalScore += subfamilyScore

        // 3. PERSONALIDADES (14 puntos máximo)
        val profilePersonalities = (profile.metadata.personalityTraits.orEmpty()).map { it.lowercase() }.toSet()
        val perfumePersonalities = perfume.associatedPersonalities.map { it.lowercase() }.toSet()
        val matchingPersonalities = profilePersonalities.intersect(perfumePersonalities)
        val personalityScore = min(matchingPersonalities.size, 2).toDouble() * (WeightsWithoutNotes.PERSONALITIES / 2.0)
        totalScore += personalityScore

        // 4. OCASIONES (16 puntos máximo)
        val profileOccasions = (profile.metadata.preferredOccasions.orEmpty()).map { it.lowercase() }.toSet()
        val perfumeOccasions = perfume.occasion.map { it.lowercase() }.toSet()
        val occasionScore = if (profileOccasions.isNotEmpty() && perfumeOccasions.isNotEmpty()) {
            val matchingOccasions = profileOccasions.intersect(perfumeOccasions)
            val ratio = matchingOccasions.size.toDouble() / perfumeOccasions.size.toDouble()
            ratio * WeightsWithoutNotes.OCCASIONS
        } else 0.0
        totalScore += occasionScore

        // 5. TEMPORADA (10 puntos)
        var profileSeasons = (profile.metadata.preferredSeasons.orEmpty()).map { it.lowercase() }.toMutableSet()
        var perfumeSeasons = perfume.recommendedSeason.map { it.lowercase() }.toMutableSet()

        if (profileSeasons.contains("all")) {
            profileSeasons = mutableSetOf("spring", "summer", "fall", "autumn", "winter")
        }
        if (perfumeSeasons.contains("all")) {
            perfumeSeasons = mutableSetOf("spring", "summer", "fall", "autumn", "winter")
        }

        val seasonScore = if (profileSeasons.isNotEmpty() && perfumeSeasons.isNotEmpty()) {
            val matchingSeasons = profileSeasons.intersect(perfumeSeasons)
            if (matchingSeasons.isEmpty()) 0.0 else WeightsWithoutNotes.SEASON
        } else 0.0
        totalScore += seasonScore

        // 6. PRESENCE (14 puntos)
        val presenceScore = calculatePresenceScore(
            profilePresence = profile.metadata.presencePreference,
            perfumePresence = perfume.presence,
            maxPoints = WeightsWithoutNotes.PRESENCE
        )
        totalScore += presenceScore

        // 7. DURACIÓN (6 puntos)
        val durationScore = calculateDurationScore(
            profileValue = profile.metadata.durationPreference,
            perfumeValue = perfume.duration,
            maxPoints = WeightsWithoutNotes.DURATION
        )
        totalScore += durationScore

        val breakdown = ScoreBreakdown(
            familyScore = familyScore, familyMax = WeightsWithoutNotes.FAMILY,
            subfamilyScore = subfamilyScore, subfamilyMax = WeightsWithoutNotes.SUBFAMILIES,
            personalityScore = personalityScore, personalityMax = WeightsWithoutNotes.PERSONALITIES,
            occasionScore = occasionScore, occasionMax = WeightsWithoutNotes.OCCASIONS,
            seasonScore = seasonScore, seasonMax = WeightsWithoutNotes.SEASON,
            presenceScore = presenceScore, presenceMax = WeightsWithoutNotes.PRESENCE,
            durationScore = durationScore, durationMax = WeightsWithoutNotes.DURATION,
            notesScore = 0.0, notesMax = 0.0,
            matchingNotes = emptyList(),
            hasNotesInFormula = false
        )

        return PerfumeMatchResult(
            perfumeKey = perfume.key,
            totalScore = totalScore,
            breakdown = breakdown,
            isExcluded = false,
            exclusionReason = null
        )
    }

    // MARK: - Formula WITH Notes

    private fun calculateWithNotesFormula(
        perfume: Perfume,
        profile: UnifiedProfile,
        preferredNotes: List<String>
    ): PerfumeMatchResult {
        var totalScore = 0.0

        // 1. FAMILIA PRINCIPAL CON MATCH CRUZADO (25 puntos)
        val familyScore = calculateFamilyScoreWithCrossMatch(
            perfumeFamily = perfume.family,
            perfumeSubfamilies = perfume.subfamilies,
            profileFamily = profile.primaryFamily,
            profileSubfamilies = profile.subfamilies,
            maxPoints = WeightsWithNotes.FAMILY
        )
        totalScore += familyScore

        // 2. SUBFAMILIAS (10 puntos máximo)
        val profileSubfamilies = profile.subfamilies.map { it.lowercase() }.toSet()
        val perfumeSubfamilies = perfume.subfamilies.map { it.lowercase() }.toSet()
        val matchingSubfamilies = profileSubfamilies.intersect(perfumeSubfamilies)
        val subfamilyScore = min(matchingSubfamilies.size, 2).toDouble() * (WeightsWithNotes.SUBFAMILIES / 2.0)
        totalScore += subfamilyScore

        // 3. PERSONALIDADES (12 puntos máximo)
        val profilePersonalities = (profile.metadata.personalityTraits.orEmpty()).map { it.lowercase() }.toSet()
        val perfumePersonalities = perfume.associatedPersonalities.map { it.lowercase() }.toSet()
        val matchingPersonalities = profilePersonalities.intersect(perfumePersonalities)
        val personalityScore = min(matchingPersonalities.size, 2).toDouble() * (WeightsWithNotes.PERSONALITIES / 2.0)
        totalScore += personalityScore

        // 4. OCASIONES (14 puntos máximo)
        val profileOccasions = (profile.metadata.preferredOccasions.orEmpty()).map { it.lowercase() }.toSet()
        val perfumeOccasions = perfume.occasion.map { it.lowercase() }.toSet()
        val occasionScore = if (profileOccasions.isNotEmpty() && perfumeOccasions.isNotEmpty()) {
            val matchingOccasions = profileOccasions.intersect(perfumeOccasions)
            val ratio = matchingOccasions.size.toDouble() / perfumeOccasions.size.toDouble()
            ratio * WeightsWithNotes.OCCASIONS
        } else 0.0
        totalScore += occasionScore

        // 5. TEMPORADA (9 puntos)
        var profileSeasons = (profile.metadata.preferredSeasons.orEmpty()).map { it.lowercase() }.toMutableSet()
        var perfumeSeasons = perfume.recommendedSeason.map { it.lowercase() }.toMutableSet()

        if (profileSeasons.contains("all")) {
            profileSeasons = mutableSetOf("spring", "summer", "fall", "autumn", "winter")
        }
        if (perfumeSeasons.contains("all")) {
            perfumeSeasons = mutableSetOf("spring", "summer", "fall", "autumn", "winter")
        }

        val seasonScore = if (profileSeasons.isNotEmpty() && perfumeSeasons.isNotEmpty()) {
            val matchingSeasons = profileSeasons.intersect(perfumeSeasons)
            if (matchingSeasons.isEmpty()) 0.0 else WeightsWithNotes.SEASON
        } else 0.0
        totalScore += seasonScore

        // 6. PRESENCE (12 puntos)
        val presenceScore = calculatePresenceScore(
            profilePresence = profile.metadata.presencePreference,
            perfumePresence = perfume.presence,
            maxPoints = WeightsWithNotes.PRESENCE
        )
        totalScore += presenceScore

        // 7. DURACIÓN (6 puntos)
        val durationScore = calculateDurationScore(
            profileValue = profile.metadata.durationPreference,
            perfumeValue = perfume.duration,
            maxPoints = WeightsWithNotes.DURATION
        )
        totalScore += durationScore

        // 8. NOTAS (12 puntos máximo)
        val (notesScore, matchingNotes) = calculateNotesScore(
            perfume = perfume,
            preferredNotes = preferredNotes,
            maxPoints = WeightsWithNotes.NOTES
        )
        totalScore += notesScore

        val breakdown = ScoreBreakdown(
            familyScore = familyScore, familyMax = WeightsWithNotes.FAMILY,
            subfamilyScore = subfamilyScore, subfamilyMax = WeightsWithNotes.SUBFAMILIES,
            personalityScore = personalityScore, personalityMax = WeightsWithNotes.PERSONALITIES,
            occasionScore = occasionScore, occasionMax = WeightsWithNotes.OCCASIONS,
            seasonScore = seasonScore, seasonMax = WeightsWithNotes.SEASON,
            presenceScore = presenceScore, presenceMax = WeightsWithNotes.PRESENCE,
            durationScore = durationScore, durationMax = WeightsWithNotes.DURATION,
            notesScore = notesScore, notesMax = WeightsWithNotes.NOTES,
            matchingNotes = matchingNotes,
            hasNotesInFormula = true
        )

        return PerfumeMatchResult(
            perfumeKey = perfume.key,
            totalScore = totalScore,
            breakdown = breakdown,
            isExcluded = false,
            exclusionReason = null
        )
    }

    // MARK: - Presence Score Helper

    /**
     * Calcula score de presence comparando directamente
     * - Exacto = maxPoints completos
     * - ±1 nivel = mitad de puntos
     * - >1 nivel = 0
     */
    private fun calculatePresenceScore(
        profilePresence: String?,
        perfumePresence: String?,
        maxPoints: Double
    ): Double {
        val presenceScale = mapOf(
            "intimate" to 1, "light" to 1, "low" to 1,
            "moderate" to 2, "medium" to 2,
            "notable" to 3, "high" to 3, "intense" to 3,
            "powerful" to 4, "extreme" to 4, "very_intense" to 4
        )

        // Perfume sin datos de estela: mitad de puntos (ni premia ni castiga lo que no sabemos), como iOS
        if (perfumePresence.isNullOrEmpty() && !profilePresence.isNullOrEmpty()) return maxPoints * 0.5
        if (profilePresence.isNullOrEmpty() || perfumePresence.isNullOrEmpty()) return 0.0

        val profileLevel = presenceScale[profilePresence.lowercase()] ?: return 0.0
        val perfumeLevel = presenceScale[perfumePresence.lowercase()] ?: return 0.0

        val diff = abs(profileLevel - perfumeLevel)
        return when (diff) {
            0 -> maxPoints           // Match exacto = 100%
            1 -> maxPoints * 0.5     // ±1 nivel = 50%
            else -> 0.0              // >1 nivel = 0%
        }
    }

    // MARK: - Duration Score Helper

    /**
     * Calcula score de duración comparando array de duraciones del perfil con la duración del perfume
     */
    private fun calculateDurationScore(
        profileValue: List<String>?,
        perfumeValue: String?,
        maxPoints: Double
    ): Double {
        val durationScale = mapOf(
            "short" to 1,
            "moderate" to 2,
            "long" to 3, "long_lasting" to 3,
            "very_long" to 4
        )

        if (profileValue.isNullOrEmpty() || perfumeValue.isNullOrEmpty()) return 0.0

        val perfumeLevel = durationScale[perfumeValue.lowercase()] ?: return 0.0

        // Buscar el mejor match entre todas las duraciones del perfil
        var bestScore = 0.0

        for (profileDuration in profileValue) {
            val profileLevel = durationScale[profileDuration.lowercase()] ?: continue

            val difference = abs(profileLevel - perfumeLevel)
            val score = when (difference) {
                0 -> maxPoints           // Match exacto = 100%
                1 -> maxPoints * 0.5     // ±1 nivel = 50%
                else -> 0.0              // >1 nivel = 0%
            }

            if (score > bestScore) {
                bestScore = score
            }

            // Si ya tenemos match exacto, no hace falta seguir buscando
            if (bestScore == maxPoints) break
        }

        return bestScore
    }

    // MARK: - Notes Score Helper

    private val noteSynonyms = mapOf(
        "orange_blossom" to "flor_naranjo_azahar",
        "azahar" to "flor_naranjo_azahar",
        "neroli" to "flor_naranjo_azahar",
        "vanilla" to "vainilla",
        "coffee" to "cafe",
        "patchouli" to "pachuli",
        "sandalwood" to "sandalo",
        "cedar" to "cedro",
        "musk" to "almizcle",
        "amber" to "ambar",
        "jasmine" to "jazmin",
        "rose" to "rosa",
        "bergamot" to "bergamota",
        "lavender" to "lavanda",
        "vetiver" to "vetiver",
        "oud" to "oud",
        "leather" to "cuero",
        "tobacco" to "tabaco",
        "cinnamon" to "canela",
        "cardamom" to "cardamomo",
        "saffron" to "azafran",
        "iris" to "iris",
        "violet" to "violeta",
        "tuberose" to "tuberosa",
        "ylang_ylang" to "ylang_ylang",
        "peony" to "peonia"
    )

    /**
     * Normaliza una nota para comparación
     */
    private fun normalizeNote(note: String): String {
        var normalized = note.lowercase().trim()
            .replace("_de_", "_")
            .replace("de_", "")

        return noteSynonyms[normalized] ?: normalized
    }

    /**
     * Calcula score por notas preferidas
     * - 2 puntos por cada nota que hace match
     * - Máximo según maxPoints (12 pts con 6 notas)
     */
    private fun calculateNotesScore(
        perfume: Perfume,
        preferredNotes: List<String>,
        maxPoints: Double
    ): Pair<Double, List<String>> {
        if (preferredNotes.isEmpty()) {
            return Pair(0.0, emptyList())
        }

        // Normalizar todas las notas del perfume
        val allPerfumeNotes = ((perfume.topNotes.orEmpty()) +
                (perfume.heartNotes.orEmpty()) +
                (perfume.baseNotes.orEmpty()))
            .map { normalizeNote(it) }
            .toSet()

        // Normalizar las notas preferidas del perfil
        val normalizedPreferredNotes = preferredNotes.map { normalizeNote(it) }

        // Buscar matches con notas normalizadas
        val matchingNotes = mutableListOf<String>()
        normalizedPreferredNotes.forEachIndexed { index, normalizedNote ->
            if (allPerfumeNotes.contains(normalizedNote)) {
                // Devolver el nombre original de la nota preferida
                matchingNotes.add(preferredNotes[index])
            }
        }

        // 2 puntos por nota, máximo maxPoints (12 pts = 6 notas)
        val pointsPerNote = 2.0
        val score = min(matchingNotes.size * pointsPerNote, maxPoints)

        return Pair(score, matchingNotes)
    }

    // MARK: - Detailed Scoring Log

    private fun printDetailedScoringLog(
        perfume: Perfume,
        profile: UnifiedProfile,
        result: PerfumeMatchResult,
        useNotesFormula: Boolean
    ) {
        val b = result.breakdown

        AppLogger.info("SCORING DEBUG: ${perfume.name}")
        AppLogger.debug("Key: ${perfume.key}")
        AppLogger.debug("PERFUME DATA:")
        AppLogger.debug("  - Familia: ${perfume.family}")
        AppLogger.debug("  - Subfamilias: ${perfume.subfamilies.joinToString(", ")}")
        AppLogger.debug("  - Gender: ${perfume.gender}")
        AppLogger.debug("  - Presence: ${perfume.presence}")
        AppLogger.debug("  - Duration: ${perfume.duration}")
        AppLogger.debug("PROFILE DATA:")
        AppLogger.debug("  - Primary Family: ${profile.primaryFamily}")
        AppLogger.debug("  - Subfamilies: ${profile.subfamilies.joinToString(", ")}")
        AppLogger.debug("  - Gender Filter: ${profile.genderFilter.joinToString(", ")}")
        AppLogger.debug("FORMULA: ${if (useNotesFormula) "CON NOTAS" else "SIN NOTAS"}")
        AppLogger.debug("SCORE BREAKDOWN:")
        AppLogger.debug("  - Familia: %.1f / %.0f pts".format(b.familyScore, b.familyMax))
        AppLogger.debug("  - Subfamilias: %.1f / %.0f pts".format(b.subfamilyScore, b.subfamilyMax))
        AppLogger.debug("  - Personalidad: %.1f / %.0f pts".format(b.personalityScore, b.personalityMax))
        AppLogger.debug("  - Ocasiones: %.1f / %.0f pts".format(b.occasionScore, b.occasionMax))
        AppLogger.debug("  - Temporada: %.1f / %.0f pts".format(b.seasonScore, b.seasonMax))
        AppLogger.debug("  - Presence: %.1f / %.0f pts".format(b.presenceScore, b.presenceMax))
        AppLogger.debug("  - Duración: %.1f / %.0f pts".format(b.durationScore, b.durationMax))
        if (b.hasNotesInFormula) {
            AppLogger.debug("  - Notas: %.1f / %.0f pts".format(b.notesScore, b.notesMax))
            if (b.matchingNotes.isNotEmpty()) {
                AppLogger.debug("    -> Matches: ${b.matchingNotes.joinToString(", ")}")
            }
        }
        AppLogger.info("TOTAL: %.1f / 100 pts".format(result.totalScore))
    }

    // MARK: - Legacy Note Bonus (for backward compatibility)

    /**
     * Calcula bonus por notas preferidas (método legacy para compatibilidad)
     */
    fun calculateNoteBonus(perfume: Perfume, preferredNotes: List<String>): Pair<Double, List<String>> {
        return calculateNotesScore(perfume, preferredNotes, 12.0)
    }
}
