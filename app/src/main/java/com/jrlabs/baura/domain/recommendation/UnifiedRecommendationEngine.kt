package com.jrlabs.baura.domain.recommendation

import com.jrlabs.baura.config.AppConstants
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.Question
import com.jrlabs.baura.data.model.QuestionOption
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.UnifiedProfileMetadata
import com.jrlabs.baura.data.model.enums.ExperienceLevel
import com.jrlabs.baura.data.model.enums.ProfileType
import com.jrlabs.baura.data.repository.PerfumeRepository
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * UnifiedRecommendationEngine - Equivalent to UnifiedRecommendationEngine.swift
 *
 * Motor unificado de cálculo de perfiles y recomendaciones de perfumes.
 * Sistema único para perfiles personales y de regalo.
 *
 * ## Responsabilidades
 * 1. Cálculo de Perfiles: Procesa respuestas del test y genera UnifiedProfile
 * 2. Scoring de Perfumes: Calcula match entre perfumes y perfiles
 * 3. Recomendaciones: Genera listas rankeadas de perfumes recomendados
 *
 * ## Uso
 * ```kotlin
 * // 1. Obtener instancia (Hilt singleton)
 * @Inject lateinit var recommendationEngine: UnifiedRecommendationEngine
 *
 * // 2. Calcular perfil
 * val profile = recommendationEngine.calculateProfile(
 *     answers = answers,
 *     profileName = "Mi Perfil",
 *     profileType = ProfileType.PERSONAL
 * )
 *
 * // 3. Obtener recomendaciones
 * val recommendations = recommendationEngine.getRecommendations(
 *     profile = profile,
 *     perfumes = allPerfumes,
 *     minimumScore = 60.0
 * )
 * ```
 */
@Singleton
class UnifiedRecommendationEngine @Inject constructor(
    private val perfumeRepository: PerfumeRepository
) {
    private val mutex = Mutex()

    // MARK: - Calculate Profile

    /**
     * Calcula un perfil unificado a partir de respuestas
     */
    suspend fun calculateProfile(
        answers: Map<String, Pair<Question, QuestionOption>>,
        profileName: String,
        profileType: ProfileType = ProfileType.PERSONAL,
        flowType: String? = null
    ): UnifiedProfile = mutex.withLock {
        AppLogger.info("Calculando perfil desde ${answers.size} respuestas...")

        // Extraer nivel de experiencia según el tipo de preguntas
        val experienceLevel = determineExperienceLevel(answers)

        // Procesar todas las respuestas
        val processingResult = processAnswers(answers)

        // Extraer género
        val genderFilter = processingResult.metadata.genderFilter
        val genderPreference = when {
            genderFilter.isEmpty() -> extractGenderFromAnswers(answers)
            genderFilter.size == 1 -> genderFilter[0]
            genderFilter.size >= 3 -> "unisex"
            else -> genderFilter.joinToString(" y ")
        }

        AppLogger.debug("genderFilter extraído: ${if (genderFilter.isEmpty()) "[]" else genderFilter.joinToString(", ")}")
        AppLogger.debug("genderPreference: $genderPreference")

        // Obtener family scores del procesador
        var familyScores = processingResult.familyContributions.toMutableMap()

        // Penalizar familias a evitar (antes de normalizar)
        if (processingResult.metadata.excludeFamilies.isNotEmpty()) {
            AppLogger.debug("Aplicando penalizaciones a familias a evitar...")

            for (avoidFamily in processingResult.metadata.excludeFamilies) {
                val normalizedAvoidFamily = avoidFamily.lowercase()
                for ((family, currentScore) in familyScores.toMap()) {
                    if (family.lowercase() == normalizedAvoidFamily) {
                        val originalScore = currentScore
                        familyScores[family] = currentScore * AppConstants.Scoring.EXCLUDED_FAMILY_PENALTY
                        AppLogger.debug("Penalización familia $family: %.1f → %.1f (-80%)".format(originalScore, familyScores[family]))
                    }
                }
            }
        }

        // Normalizar scores a escala 0-100
        val normalizedScores = normalizeFamilyScores(familyScores)

        // Determinar familia principal y subfamilias
        val (primaryFamily, subfamilies) = determinePrimaryFamilies(normalizedScores)

        // Calcular confianza y completitud
        val completeness = calculateCompleteness(answers, experienceLevel)
        val confidence = calculateConfidence(normalizedScores, completeness)

        // Convertir metadata extraída a metadata del perfil
        val metadata = convertToProfileMetadata(processingResult)

        AppLogger.info("PERFIL CALCULADO EXITOSAMENTE")
        AppLogger.info("Familia Principal: $primaryFamily (score: %.1f)".format(normalizedScores[primaryFamily] ?: 0.0))
        AppLogger.info("Subfamilias: ${if (subfamilies.isEmpty()) "ninguna" else subfamilies.joinToString(", ")}")
        AppLogger.info("Género: $genderPreference")
        AppLogger.info("Nivel de experiencia: ${experienceLevel.value}")

        return@withLock UnifiedProfile(
            name = profileName,
            profileType = profileType.value,
            experienceLevel = experienceLevel.value,
            flowType = flowType,
            primaryFamily = primaryFamily,
            subfamilies = subfamilies,
            familyScores = normalizedScores,
            genderPreference = genderPreference,
            genderFilter = genderFilter.toList(),
            metadata = metadata,
            confidenceScore = confidence,
            answerCompleteness = completeness
        )
    }

    // MARK: - Get Recommendations

    /**
     * Obtiene recomendaciones de perfumes para un perfil
     *
     * @param profile Perfil unificado del usuario
     * @param perfumes Lista de perfumes a evaluar
     * @param minimumScore Umbral mínimo de match (default 60%, Flow C usa 30%)
     * @return Todos los perfumes que superen el umbral mínimo, ordenados por score
     */
    suspend fun getRecommendations(
        profile: UnifiedProfile,
        perfumes: List<Perfume>,
        minimumScore: Double = AppConstants.Scoring.MINIMUM_MATCH_THRESHOLD
    ): List<RecommendedPerfume> = mutex.withLock {
        // Determinar si es Flow C (experto) - usa penalizaciones suaves en vez de filtros duros
        val isFlowC = profile.flowType?.lowercase() == "c" ||
                      profile.experienceLevel?.lowercase() == "expert"

        // Calcular umbral efectivo: Flow C usa 30% porque las penalizaciones suaves reducen los scores
        val effectiveMinimumScore = if (isFlowC) {
            maxOf(minimumScore * 0.5, AppConstants.Scoring.MINIMUM_MATCH_THRESHOLD_FLOW_C)
        } else {
            minimumScore
        }

        AppLogger.info("GENERANDO RECOMENDACIONES")
        AppLogger.info("Perfil: ${profile.name}")
        AppLogger.info("Tipo: ${profile.profileType}")
        AppLogger.info("Flow: ${profile.flowType ?: "standard"}")
        AppLogger.info("Familia principal: ${profile.primaryFamily}")
        AppLogger.info("Total de perfumes a evaluar: ${perfumes.size}")
        AppLogger.info("Umbral mínimo de match: $effectiveMinimumScore% ${if (isFlowC) "(Flow C: penalizaciones suaves)" else ""}")

        // PASO 1: APLICAR FILTROS (duros para Flow A/B, suaves para Flow C)
        var filteredPerfumes = perfumes

        // Filtro de género - siempre duro (género es fundamental)
        if (profile.genderFilter.isNotEmpty()) {
            val countBefore = filteredPerfumes.size
            filteredPerfumes = filteredPerfumes.filter { perfume ->
                RecommendationFilters.matchesGenderFilter(perfume, profile.genderFilter)
            }
            AppLogger.info("FILTRO DE GÉNERO: ${profile.genderFilter.joinToString(", ")} → $countBefore → ${filteredPerfumes.size} perfumes")
        }

        // Para Flow C, NO aplicamos filtros duros de precio/segmento/lineType/región/año
        // En su lugar, se aplicarán como penalizaciones en el scoring
        if (!isFlowC) {
            // Filtro de precio (duro para Flow A/B)
            if (!profile.metadata.priceRange.isNullOrEmpty()) {
                val countBefore = filteredPerfumes.size
                filteredPerfumes = RecommendationFilters.filterByPrice(filteredPerfumes, profile.metadata.priceRange)
                AppLogger.info("FILTRO DE PRECIO: ${profile.metadata.priceRange?.joinToString(", ")} → $countBefore → ${filteredPerfumes.size} perfumes")
            }

            // Filtro de segmento de mercado (duro para Flow A/B)
            if (!profile.metadata.preferredMarketSegments.isNullOrEmpty()) {
                val countBefore = filteredPerfumes.size
                filteredPerfumes = RecommendationFilters.filterByMarketSegment(filteredPerfumes, profile.metadata.preferredMarketSegments)
                AppLogger.info("FILTRO DE SEGMENTO: ${profile.metadata.preferredMarketSegments?.joinToString(", ")} → $countBefore → ${filteredPerfumes.size} perfumes")
            }

            // Filtro de tipo de línea (duro para Flow A/B)
            var lineTypesToUse = profile.metadata.preferredLineTypes
            // Para regalo, incluir mainline si no está
            if (profile.getProfileTypeEnum() == ProfileType.GIFT && !lineTypesToUse.isNullOrEmpty()) {
                if (lineTypesToUse.none { it.equals("mainline", ignoreCase = true) }) {
                    lineTypesToUse = lineTypesToUse.orEmpty() + listOf("mainline")
                    AppLogger.debug("LINETYPE: Añadido 'mainline' para perfil de regalo")
                }
            }
            if (!lineTypesToUse.isNullOrEmpty()) {
                val countBefore = filteredPerfumes.size
                filteredPerfumes = RecommendationFilters.filterByLineType(filteredPerfumes, lineTypesToUse)
                AppLogger.info("FILTRO DE LINETYPE: ${lineTypesToUse.joinToString(", ")} → $countBefore → ${filteredPerfumes.size} perfumes")
            }

            // Filtro de región (duro para Flow A/B)
            if (!profile.metadata.preferredRegions.isNullOrEmpty()) {
                val countBefore = filteredPerfumes.size
                filteredPerfumes = filteredPerfumes.filter { perfume ->
                    RecommendationFilters.matchesRegion(perfume, profile.metadata.preferredRegions)
                }
                AppLogger.info("FILTRO DE REGIÓN: ${profile.metadata.preferredRegions?.joinToString(", ")} → $countBefore → ${filteredPerfumes.size} perfumes")
            }

            // Filtro de año (duro para Flow A/B)
            if (!profile.metadata.yearRangePreference.isNullOrEmpty()) {
                val yearRange = profile.metadata.yearRangePreference!!.lowercase()
                if (!yearRange.contains("igual") && yearRange != "all" && yearRange != "any") {
                    val countBefore = filteredPerfumes.size
                    filteredPerfumes = filteredPerfumes.filter { perfume ->
                        RecommendationFilters.matchesYearRange(perfume, profile.metadata.yearRangePreference)
                    }
                    AppLogger.info("FILTRO DE AÑO: ${profile.metadata.yearRangePreference} → $countBefore → ${filteredPerfumes.size} perfumes")
                }
            }
        } else {
            AppLogger.info("Flow C: Omitiendo filtros duros, se aplicarán como penalizaciones suaves")
        }

        // Filtro de marcas (gift flow) - siempre duro
        if (!profile.metadata.allowedBrands.isNullOrEmpty()) {
            val countBefore = filteredPerfumes.size
            val allowedBrandsLower = profile.metadata.allowedBrands!!.map { it.lowercase().trim() }.toSet()
            filteredPerfumes = filteredPerfumes.filter { perfume ->
                allowedBrandsLower.contains(perfume.brand.lowercase().trim())
            }
            AppLogger.info("FILTRO DE MARCAS: ${profile.metadata.allowedBrands?.size} marcas → $countBefore → ${filteredPerfumes.size} perfumes")
        }

        AppLogger.info("Total tras filtros: ${filteredPerfumes.size} perfumes")

        // PASO 2: CALCULAR SCORES
        val scoredPerfumes = mutableListOf<Triple<Perfume, Double, RecommendationScoring.ScoreBreakdown>>()

        for (perfume in filteredPerfumes) {
            val matchResult = RecommendationScoring.calculatePerfumeMatch(perfume, profile)

            if (!matchResult.isExcluded && matchResult.totalScore > 0) {
                var finalScore = matchResult.totalScore

                // Para Flow C, aplicar penalizaciones suaves en vez de exclusiones
                if (isFlowC) {
                    finalScore = applyFlowCSoftPenalties(perfume, profile, finalScore)
                }

                if (finalScore > 0) {
                    scoredPerfumes.add(Triple(perfume, finalScore, matchResult.breakdown))
                }
            }
        }

        // PASO 3: FILTRAR CON UMBRAL DINÁMICO Y ORDENAR
        // 1. Intentar con umbral principal
        var qualifiedPerfumes = scoredPerfumes.filter { it.second >= effectiveMinimumScore }
        var usedThreshold = effectiveMinimumScore

        // 2. Si hay pocos resultados, usar fallback (excepto para Flow C que ya tiene umbral bajo)
        if (!isFlowC && qualifiedPerfumes.size < AppConstants.Scoring.MIN_RECOMMENDATIONS_BEFORE_FALLBACK) {
            val fallbackThreshold = AppConstants.Scoring.FALLBACK_MATCH_THRESHOLD
            qualifiedPerfumes = scoredPerfumes.filter { it.second >= fallbackThreshold }
            usedThreshold = fallbackThreshold
            AppLogger.info("Pocos resultados (${qualifiedPerfumes.size} < ${AppConstants.Scoring.MIN_RECOMMENDATIONS_BEFORE_FALLBACK}), usando fallback threshold: ${fallbackThreshold.toInt()}%")
        }

        val finalRecommendations = qualifiedPerfumes.sortedWith(
            compareByDescending<Triple<Perfume, Double, RecommendationScoring.ScoreBreakdown>> { it.second }
                .thenBy { it.first.id }
        )

        AppLogger.info("Resultado: ${scoredPerfumes.size} con score > 0, ${finalRecommendations.size} con score >= ${usedThreshold.toInt()}%")

        // Mostrar top 5 recomendaciones
        if (finalRecommendations.isNotEmpty()) {
            AppLogger.info("Top 5:")
            finalRecommendations.take(5).forEachIndexed { index, item ->
                AppLogger.info("  ${index + 1}. ${item.first.name} (${item.first.family}) - %.1f%%".format(item.second))
            }
        }

        return@withLock finalRecommendations.map { item ->
            // Always use perfume.key as perfumeId (consistent with Firebase document IDs)
            RecommendedPerfume(
                perfumeId = item.first.key,
                matchPercentage = item.second
            )
        }
    }

    // MARK: - Flow C Soft Penalties

    /**
     * Aplica penalizaciones suaves para Flow C (experto) en vez de exclusiones duras.
     * Esto permite que perfumes que no cumplen exactamente con las preferencias
     * aún aparezcan con un score reducido.
     *
     * Penalizaciones según iOS:
     * - Precio no preferido: ×0.75 (-25%)
     * - Segmento no preferido: ×0.85 (-15%)
     * - LineType no preferido: ×0.9 (-10%)
     * - Era no preferida: ×0.8 (-20%)
     * - Región no preferida: ×0.85 (-15%)
     */
    private fun applyFlowCSoftPenalties(
        perfume: Perfume,
        profile: UnifiedProfile,
        baseScore: Double
    ): Double {
        var score = baseScore

        // Penalización por precio no preferido
        val priceRange = profile.metadata.priceRange
        if (!priceRange.isNullOrEmpty()) {
            val perfumePrice = perfume.price
            if (perfumePrice != null && !priceRange.contains(perfumePrice)) {
                score *= AppConstants.Scoring.FLOW_C_PRICE_PENALTY
                AppLogger.debug("Flow C penalty: precio '${perfumePrice}' no en $priceRange → ×0.75")
            }
        }

        // Penalización por segmento de mercado no preferido
        val preferredSegments = profile.metadata.preferredMarketSegments
        if (!preferredSegments.isNullOrEmpty()) {
            val perfumeSegment = perfume.marketSegment
            if (perfumeSegment != null && !preferredSegments.any { it.equals(perfumeSegment, ignoreCase = true) }) {
                score *= AppConstants.Scoring.FLOW_C_SEGMENT_PENALTY
                AppLogger.debug("Flow C penalty: segmento '${perfumeSegment}' no en $preferredSegments → ×0.85")
            }
        }

        // Penalización por lineType no preferido
        val preferredLineTypes = profile.metadata.preferredLineTypes
        if (!preferredLineTypes.isNullOrEmpty()) {
            val perfumeLineType = perfume.lineType ?: "mainline" // Default a mainline si no especifica
            if (!preferredLineTypes.any { it.equals(perfumeLineType, ignoreCase = true) }) {
                score *= AppConstants.Scoring.FLOW_C_LINETYPE_PENALTY
                AppLogger.debug("Flow C penalty: lineType '${perfumeLineType}' no en $preferredLineTypes → ×0.9")
            }
        }

        // Penalización por era no preferida
        val yearRangePreference = profile.metadata.yearRangePreference
        if (!yearRangePreference.isNullOrEmpty()) {
            val normalizedRange = yearRangePreference.lowercase()
            if (!normalizedRange.contains("igual") && normalizedRange != "all" && normalizedRange != "any") {
                if (!RecommendationFilters.matchesYearRange(perfume, yearRangePreference)) {
                    score *= AppConstants.Scoring.FLOW_C_ERA_PENALTY
                    AppLogger.debug("Flow C penalty: año ${perfume.year} no coincide con '$yearRangePreference' → ×0.8")
                }
            }
        }

        // Penalización por región no preferida
        val preferredRegions = profile.metadata.preferredRegions
        if (!preferredRegions.isNullOrEmpty()) {
            if (!RecommendationFilters.matchesRegion(perfume, preferredRegions)) {
                score *= AppConstants.Scoring.FLOW_C_REGION_PENALTY
                AppLogger.debug("Flow C penalty: región '${perfume.region}' no en $preferredRegions → ×0.85")
            }
        }

        return score
    }

    // MARK: - Answer Processing

    /**
     * Procesa todas las respuestas y retorna el resultado consolidado
     */
    private suspend fun processAnswers(
        answers: Map<String, Pair<Question, QuestionOption>>
    ): QuestionProcessingResult {
        val result = QuestionProcessingResult()

        AppLogger.debug("Procesando ${answers.size} respuestas...")

        for ((questionKey, pair) in answers) {
            val (question, option) = pair
            val strategy = QuestionProcessingStrategy.determine(question)
            val weight = question.weight ?: 0

            AppLogger.debug("Pregunta: ${question.id} | questionType: ${question.questionType} | strategy: $strategy")

            when (strategy) {
                QuestionProcessingStrategy.STANDARD -> {
                    processStandardQuestion(question, option, weight, result)
                }
                QuestionProcessingStrategy.PERFUME_DATABASE -> {
                    processPerfumeDatabaseQuestion(option, weight, result)
                }
                QuestionProcessingStrategy.NOTES_DATABASE -> {
                    processNotesDatabaseQuestion(option, result)
                }
                QuestionProcessingStrategy.BRANDS_DATABASE -> {
                    processBrandsDatabaseQuestion(option, result)
                }
                QuestionProcessingStrategy.ROUTING,
                QuestionProcessingStrategy.METADATA_ONLY -> {
                    // No contribuye a familias
                }
            }

            // Siempre extraer metadata de la opción
            extractOptionMetadata(option, result.metadata)
        }

        AppLogger.debug("TOTAL CONTRIBUCIONES (antes de normalizar)")
        result.familyContributions.entries.sortedByDescending { it.value }.forEach { (family, score) ->
            AppLogger.debug("• $family: %.1f".format(score))
        }

        return result
    }

    /**
     * Procesa pregunta estándar con families directas
     */
    private fun processStandardQuestion(
        question: Question,
        option: QuestionOption,
        weight: Int,
        result: QuestionProcessingResult
    ) {
        if (weight <= 0) return

        option.families?.forEach { (family, points) ->
            // Ignorar valores especiales
            if (SpecialFamilyValue.entries.none { it.value == family }) {
                val contribution = points * weight
                result.familyContributions[family] = (result.familyContributions[family] ?: 0.0) + contribution
            }
        }
    }

    /**
     * Procesa pregunta de perfumes de referencia
     */
    private suspend fun processPerfumeDatabaseQuestion(
        option: QuestionOption,
        weight: Int,
        result: QuestionProcessingResult
    ) {
        val perfumeKeys = option.value
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: return

        for (perfumeKey in perfumeKeys) {
            try {
                val perfume = perfumeRepository.getPerfumeByKey(perfumeKey) ?: continue
                result.referencePerfumeIds.add(perfume.id)

                // Familia principal
                val mainPoints = 10.0 * weight
                result.familyContributions[perfume.family] =
                    (result.familyContributions[perfume.family] ?: 0.0) + mainPoints

                // Subfamilias
                perfume.subfamilies.take(3).forEachIndexed { index, subfamily ->
                    val subfamilyFactor = 0.5 - (index * 0.15)
                    val subfamilyPoints = 10.0 * weight * subfamilyFactor
                    result.familyContributions[subfamily] =
                        (result.familyContributions[subfamily] ?: 0.0) + subfamilyPoints
                }
            } catch (e: Exception) {
                AppLogger.warning("Error al procesar perfume de referencia: $perfumeKey")
            }
        }
    }

    /**
     * Procesa pregunta de notas preferidas
     */
    private fun processNotesDatabaseQuestion(option: QuestionOption, result: QuestionProcessingResult) {
        val notes = option.value
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: return

        result.metadata.preferredNotes.addAll(notes)
    }

    /**
     * Procesa pregunta de marcas preferidas
     */
    private fun processBrandsDatabaseQuestion(option: QuestionOption, result: QuestionProcessingResult) {
        val brands = option.value
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: return

        result.filters.allowedBrands.addAll(brands)
    }

    /**
     * Extrae metadata de una opción
     */
    private fun extractOptionMetadata(option: QuestionOption, metadata: ExtractedMetadata) {
        val optionMeta = option.metadata ?: return

        // Género
        optionMeta.genderFilter?.forEach { gender ->
            if (!metadata.genderFilter.contains(gender)) {
                metadata.genderFilter.add(gender)
            }
        }
        optionMeta.genderType?.let { gender ->
            metadata.gender = gender
            if (!metadata.genderFilter.contains(gender)) {
                metadata.genderFilter.add(gender)
            }
        }
        optionMeta.gender?.let { gender ->
            metadata.gender = gender
            if (!metadata.genderFilter.contains(gender)) {
                metadata.genderFilter.add(gender)
            }
        }

        // Contexto
        optionMeta.occasion?.let { occasions ->
            metadata.preferredOccasions.addAll(occasions)
        }
        optionMeta.season?.let { seasons ->
            metadata.preferredSeasons.addAll(seasons)
        }
        optionMeta.personality?.let { personalities ->
            metadata.personalityTraits.addAll(personalities)
        }

        // Performance
        optionMeta.getIntensityString()?.let { metadata.presencePreference = it }
        optionMeta.getPresenceString()?.let {
            val (mappedPresence, mappedProjection) = mapPresenceToIntensityAndProjection(it)
            if (metadata.presencePreference == null) metadata.presencePreference = mappedPresence
            if (metadata.projectionPreference == null) metadata.projectionPreference = mappedProjection
        }
        optionMeta.intensityMax?.let { metadata.presenceMax = it }
        optionMeta.duration?.let { durations ->
            metadata.durationPreference.addAll(durations)
        }
        optionMeta.getProjectionString()?.let { metadata.projectionPreference = it }

        // Exclusiones
        optionMeta.excludeFamilies?.let { families ->
            metadata.excludeFamilies.addAll(families)
        }
        optionMeta.excludeNotes?.let { notes ->
            metadata.excludeNotes.addAll(notes)
        }

        // Notas específicas
        optionMeta.mustContainNotes?.let { notes ->
            metadata.mustContainNotes.addAll(notes)
        }
        optionMeta.heartNotesBonus?.let { notes ->
            metadata.heartNotesBonus.addAll(notes)
        }
        optionMeta.baseNotesBonus?.let { notes ->
            metadata.baseNotesBonus.addAll(notes)
        }

        // Preferencias de estructura
        optionMeta.phasePreference?.let { metadata.phasePreference = it }
        optionMeta.discoveryMode?.let { metadata.discoveryMode = it }

        // Accesibilidad
        optionMeta.priceRange?.let { prices ->
            metadata.priceRange.addAll(prices)
        }
        optionMeta.marketSegment?.let { segments ->
            metadata.marketSegment.addAll(segments)
        }
        optionMeta.lineType?.let { types ->
            metadata.lineType.addAll(types)
        }

        // Época y Región
        (optionMeta.yearRange as? String)?.let { metadata.yearRangePreference = it }
        optionMeta.region?.let { metadata.preferredRegions.add(it) }
    }

    // MARK: - Helper Methods

    /**
     * Convierte ExtractedMetadata a UnifiedProfileMetadata
     */
    private fun convertToProfileMetadata(result: QuestionProcessingResult): UnifiedProfileMetadata {
        return UnifiedProfileMetadata(
            preferredOccasions = result.metadata.preferredOccasions.toSet().toList().ifEmpty { null },
            preferredSeasons = result.metadata.preferredSeasons.toSet().toList().ifEmpty { null },
            personalityTraits = result.metadata.personalityTraits.toSet().toList().ifEmpty { null },
            presencePreference = result.metadata.presencePreference,
            presenceMax = result.metadata.presenceMax,
            durationPreference = result.metadata.durationPreference.toSet().toList().ifEmpty { null },
            projectionPreference = result.metadata.projectionPreference,
            preferredNotes = result.metadata.preferredNotes.toSet().toList().ifEmpty { null },
            mustContainNotes = result.metadata.mustContainNotes.toSet().toList().ifEmpty { null },
            heartNotesBonus = result.metadata.heartNotesBonus.toSet().toList().ifEmpty { null },
            baseNotesBonus = result.metadata.baseNotesBonus.toSet().toList().ifEmpty { null },
            excludeFamilies = result.metadata.excludeFamilies.toSet().toList().ifEmpty { null },
            excludeNotes = result.metadata.excludeNotes.toSet().toList().ifEmpty { null },
            phasePreference = result.metadata.phasePreference,
            discoveryMode = result.metadata.discoveryMode,
            priceRange = result.metadata.priceRange.toSet().toList().ifEmpty { null },
            preferredMarketSegments = result.metadata.marketSegment.toSet().toList().ifEmpty { null },
            preferredLineTypes = result.metadata.lineType.toSet().toList().ifEmpty { null },
            yearRangePreference = result.metadata.yearRangePreference,
            preferredRegions = result.metadata.preferredRegions.toSet().toList().ifEmpty { null },
            referencePerfumes = result.referencePerfumeIds.ifEmpty { null },
            allowedBrands = result.filters.allowedBrands.toSet().toList().ifEmpty { null }
        )
    }

    /**
     * Mapea presence a intensity y projection
     */
    private fun mapPresenceToIntensityAndProjection(presence: String): Pair<String, String> {
        return when (presence.lowercase()) {
            "intimate" -> Pair("light", "low")
            "moderate" -> Pair("moderate", "moderate")
            "notable" -> Pair("intense", "high")
            "powerful" -> Pair("very_intense", "extreme")
            else -> Pair("moderate", "moderate")
        }
    }

    /**
     * Determina el nivel de experiencia según las preguntas respondidas
     */
    private fun determineExperienceLevel(answers: Map<String, Pair<Question, QuestionOption>>): ExperienceLevel {
        val questionIds = answers.keys

        return when {
            questionIds.any { it.contains("profile_C") } -> ExperienceLevel.EXPERT
            questionIds.any { it.contains("profile_B") } -> ExperienceLevel.INTERMEDIATE
            else -> ExperienceLevel.BEGINNER
        }
    }

    /**
     * Extrae género de las respuestas (fallback)
     */
    private fun extractGenderFromAnswers(answers: Map<String, Pair<Question, QuestionOption>>): String {
        for ((_, pair) in answers) {
            val (question, option) = pair
            if (question.key.contains("gender", ignoreCase = true)) {
                option.metadata?.genderType?.let { return it }
                option.value?.let { return it }
            }
        }
        return "unisex"
    }

    /**
     * Normaliza scores de familias a escala 0-100
     */
    private fun normalizeFamilyScores(scores: Map<String, Double>): Map<String, Double> {
        val maxScore = scores.values.maxOrNull() ?: return scores
        if (maxScore <= 0) return scores

        val normalizationFactor = 100.0 / maxScore
        return scores.mapValues { it.value * normalizationFactor }
    }

    /**
     * Determina familia principal y subfamilias
     */
    private fun determinePrimaryFamilies(scores: Map<String, Double>): Pair<String, List<String>> {
        val sorted = scores.entries.sortedByDescending { it.value }

        val primary = sorted.firstOrNull()?.key ?: "unknown"
        val subfamilies = sorted.drop(1).take(3).map { it.key }

        return Pair(primary, subfamilies)
    }

    /**
     * Calcula confianza del perfil (0.0 - 1.0)
     */
    private fun calculateConfidence(scores: Map<String, Double>, completeness: Double): Double {
        val sorted = scores.entries.sortedByDescending { it.value }
        val clarity = if (sorted.size >= 2) {
            val diff = sorted[0].value - sorted[1].value
            min(diff / 50.0, 1.0)
        } else {
            1.0
        }

        return (clarity * 0.6) + (completeness * 0.4)
    }

    /**
     * Calcula completitud de respuestas (0.0 - 1.0)
     */
    private fun calculateCompleteness(
        answers: Map<String, Pair<Question, QuestionOption>>,
        experienceLevel: ExperienceLevel
    ): Double {
        val expectedQuestions = when (experienceLevel) {
            ExperienceLevel.BEGINNER -> 6.0
            ExperienceLevel.INTERMEDIATE -> 7.0
            ExperienceLevel.ADVANCED, ExperienceLevel.EXPERT -> 8.0
        }

        return min(answers.size.toDouble() / expectedQuestions, 1.0)
    }
}
