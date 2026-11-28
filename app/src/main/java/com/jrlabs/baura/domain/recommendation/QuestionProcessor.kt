package com.jrlabs.baura.domain.recommendation

import com.jrlabs.baura.data.model.Question
import com.jrlabs.baura.data.model.QuestionOption
import com.jrlabs.baura.data.remote.PerfumeService
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * QuestionProcessor - Processes user answers according to each question's strategy
 * Equivalent to QuestionProcessor.swift (Actor)
 *
 * Responsibilities:
 * 1. Determine the processing strategy for each question
 * 2. Calculate family contributions according to strategy
 * 3. Extract metadata from selected options
 * 4. Handle special cases (reference perfumes, notes, brands)
 */
@Singleton
class QuestionProcessor @Inject constructor(
    private val perfumeService: PerfumeService
) {
    private val mutex = Mutex()

    // Configuration
    private val perfumeReferenceBasePoints = 10.0
    private val multiPerfumeNormalizationFactor = 0.7

    /**
     * Process all answers and return consolidated result
     */
    suspend fun processAnswers(
        answers: Map<String, Pair<Question, QuestionOption>>,
        referencePerfumeData: Map<String, PerfumeReferenceData> = emptyMap()
    ): QuestionProcessingResult = mutex.withLock {
        val result = QuestionProcessingResult()
        var totalWeight = 0
        val perfumeReferenceContributions = mutableMapOf<String, Double>()

        AppLogger.info("QuestionProcessor", "Processing ${answers.size} answers...")

        // First pass: process all questions except inherit_from_reference
        for ((questionKey, pair) in answers) {
            val (question, option) = pair
            val strategy = QuestionProcessingStrategy.determine(question)
            val weight = question.weight ?: 0

            AppLogger.debug("QuestionProcessor", "Question: ${question.id} | questionType: ${question.questionType} | strategy: $strategy")

            when (strategy) {
                QuestionProcessingStrategy.STANDARD -> {
                    val contributions = processStandardQuestion(question, option, weight)
                    if (contributions.isNotEmpty()) {
                        val contributionStr = contributions.entries.joinToString(", ") { "${it.key}:${String.format("%.0f", it.value)}" }
                        AppLogger.debug("QuestionProcessor", "${question.key} (w:$weight) → [$contributionStr]")
                    }
                    mergeContributions(contributions, result.familyContributions)
                    totalWeight += weight
                }

                QuestionProcessingStrategy.PERFUME_DATABASE -> {
                    val refResult = processPerfumeDatabaseQuestion(question, option, weight)
                    // Save perfume contributions separately for normalization
                    mergeContributions(refResult.contributions, perfumeReferenceContributions)
                    result.referencePerfumeIds.addAll(refResult.perfumeIds)
                    // Add extracted notes from reference perfumes to preferred notes
                    result.metadata.preferredNotes.addAll(refResult.notes)
                    // Inherit occasions and seasons from reference perfumes
                    result.metadata.preferredOccasions.addAll(refResult.occasions)
                    result.metadata.preferredSeasons.addAll(refResult.seasons)
                    totalWeight += weight
                }

                QuestionProcessingStrategy.NOTES_DATABASE -> {
                    processNotesDatabaseQuestion(option, result.metadata)
                }

                QuestionProcessingStrategy.BRANDS_DATABASE -> {
                    processBrandsDatabaseQuestion(option, result.filters)
                }

                QuestionProcessingStrategy.ROUTING -> {
                    // No contribution
                }

                QuestionProcessingStrategy.METADATA_ONLY -> {
                    // No contribution
                }
            }

            // Always extract metadata from the option
            extractOptionMetadata(option, result.metadata)

            // Detect special values in families
            SpecialFamilyValue.detect(option.families)?.let { specialValue ->
                processSpecialFamilyValue(specialValue, option, referencePerfumeData, result)
            }
        }

        // Normalize perfume reference contributions
        if (perfumeReferenceContributions.isNotEmpty()) {
            val normalizedPerfumeContributions = normalizePerfumeContributions(
                perfumeReferenceContributions,
                result.referencePerfumeIds.size
            )
            mergeContributions(normalizedPerfumeContributions, result.familyContributions)
        }

        AppLogger.info("QuestionProcessor", "TOTAL CONTRIBUTIONS (before normalization):")
        result.familyContributions.entries
            .sortedByDescending { it.value }
            .forEach { (family, score) ->
                AppLogger.debug("QuestionProcessor", "• $family: ${String.format("%.1f", score)}")
            }

        return result
    }

    /**
     * Process standard question with direct families
     */
    private fun processStandardQuestion(
        question: Question,
        option: QuestionOption,
        weight: Int
    ): Map<String, Double> {
        AppLogger.debug("QuestionProcessor", "Processing standard question: question.id=${question.id}, weight=$weight, option.id=${option.id}, families=${option.families}")

        if (weight <= 0) {
            AppLogger.warning("QuestionProcessor", "Skipping question: weight <= 0")
            return emptyMap()
        }

        val contributions = mutableMapOf<String, Double>()

        for ((family, points) in option.families) {
            // Ignore special values
            if (SpecialFamilyValue.entries.any { it.value == family }) continue

            val contribution = points.toDouble() * weight
            contributions[family] = (contributions[family] ?: 0.0) + contribution
            AppLogger.debug("QuestionProcessor", "$family: $points × $weight = $contribution")
        }

        return contributions
    }

    /**
     * Result of processing a perfume database question
     */
    data class PerfumeReferenceResult(
        val contributions: Map<String, Double>,
        val perfumeIds: List<String>,
        val notes: List<String>,
        val occasions: List<String>,
        val seasons: List<String>
    )

    /**
     * Process perfume database question (reference perfumes)
     * Extracts from reference perfumes:
     * - Family contributions: Main family (10 × weight pts), Subfamilies (50%, 35%, 20%)
     * - Notes: max 3 heart, 2 base, 1 top per perfume
     * - Occasions: inherited from perfume's occasion field
     * - Seasons: inherited from perfume's recommendedSeason field
     */
    private suspend fun processPerfumeDatabaseQuestion(
        question: Question,
        option: QuestionOption,
        weight: Int
    ): PerfumeReferenceResult {
        // Extract perfume IDs/keys from option value
        val perfumeKeys = option.value
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (perfumeKeys.isEmpty()) return PerfumeReferenceResult(emptyMap(), emptyList(), emptyList(), emptyList(), emptyList())

        val contributions = mutableMapOf<String, Double>()
        val validPerfumeIds = mutableListOf<String>()
        val extractedNotes = mutableListOf<String>()
        val extractedOccasions = mutableListOf<String>()
        val extractedSeasons = mutableListOf<String>()

        for (perfumeKey in perfumeKeys) {
            try {
                val perfume = perfumeService.getPerfumeByKey(perfumeKey) ?: continue

                validPerfumeIds.add(perfume.key) // Use key instead of id for consistency

                // Main family: base points × weight
                val mainFamilyPoints = perfumeReferenceBasePoints * weight
                contributions[perfume.family] = (contributions[perfume.family] ?: 0.0) + mainFamilyPoints

                // Subfamilies: proportionally decreasing points
                perfume.subfamilies.take(3).forEachIndexed { index, subfamily ->
                    val subfamilyFactor = 0.5 - (index * 0.15) // 50%, 35%, 20%
                    val subfamilyPoints = perfumeReferenceBasePoints * weight * subfamilyFactor
                    contributions[subfamily] = (contributions[subfamily] ?: 0.0) + subfamilyPoints
                }

                // Extract notes from reference perfume (iOS: 3 heart, 2 base, 1 top)
                perfume.heartNotes?.take(3)?.let { extractedNotes.addAll(it) }
                perfume.baseNotes?.take(2)?.let { extractedNotes.addAll(it) }
                perfume.topNotes?.take(1)?.let { extractedNotes.addAll(it) }

                // Extract occasions and seasons from reference perfume (inherit context)
                extractedOccasions.addAll(perfume.occasion)
                extractedSeasons.addAll(perfume.recommendedSeason)

                AppLogger.debug("QuestionProcessor", "Reference perfume ${perfume.name}: " +
                    "notes=${extractedNotes.size}, occasions=${perfume.occasion.size}, seasons=${perfume.recommendedSeason.size}")
            } catch (e: Exception) {
                AppLogger.warning("QuestionProcessor", "Failed to fetch perfume: $perfumeKey")
                continue
            }
        }

        return PerfumeReferenceResult(contributions, validPerfumeIds, extractedNotes, extractedOccasions, extractedSeasons)
    }

    /**
     * Process notes database question (preferred notes - metadata only, no family scoring)
     */
    private fun processNotesDatabaseQuestion(
        option: QuestionOption,
        metadata: ExtractedMetadata
    ) {
        AppLogger.debug("QuestionProcessor", "Processing notes from option: option.id=${option.id}, value='${option.value}', label='${option.label}'")

        val notes = option.value
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        AppLogger.debug("QuestionProcessor", "Extracted notes: $notes")

        metadata.preferredNotes.addAll(notes)
    }

    /**
     * Process brands database question (mandatory filter)
     */
    private fun processBrandsDatabaseQuestion(
        option: QuestionOption,
        filters: ProfileFilters
    ) {
        val brands = option.value
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        filters.allowedBrands.addAll(brands)
    }

    /**
     * Process special family values
     */
    private suspend fun processSpecialFamilyValue(
        specialValue: SpecialFamilyValue,
        option: QuestionOption,
        referencePerfumeData: Map<String, PerfumeReferenceData>,
        result: QuestionProcessingResult
    ) {
        when (specialValue) {
            SpecialFamilyValue.INHERIT_FROM_REFERENCE -> {
                // Get inheritance factor (numeric value from field)
                val factor = option.families[specialValue.value]?.toDouble() ?: 1.0

                // Use already processed reference perfumes
                if (result.referencePerfumeIds.isEmpty()) {
                    // Try to find perfume from option value
                    val perfume = perfumeService.getPerfumeByKey(option.value)
                    if (perfume != null) {
                        val refData = PerfumeReferenceData(
                            perfumeId = perfume.id,
                            perfumeKey = perfume.key,
                            name = perfume.name,
                            brand = perfume.brand,
                            family = perfume.family,
                            subfamilies = perfume.subfamilies,
                            presence = perfume.presence,
                            price = perfume.price,
                            gender = perfume.gender ?: "unisex"
                        )
                        val contributions = refData.toFamilyContributions(factor)
                        mergeContributions(contributions, result.familyContributions)
                        result.referencePerfumeIds.add(perfume.id)
                    }
                }
            }

            SpecialFamilyValue.COMPLEMENT_REFERENCE -> {
                // This flag will be used in scoring to penalize very similar perfumes
                // and favor complementary ones
            }
        }
    }

    /**
     * Extract metadata from an option
     */
    private fun extractOptionMetadata(option: QuestionOption, metadata: ExtractedMetadata) {
        val optionMeta = option.metadata ?: return

        // Gender - prefer genderFilter (array) over gender/genderType (string)
        // ACCUMULATE genders from multiple selected options
        optionMeta.genderFilter?.let { genderFilter ->
            if (genderFilter.isNotEmpty()) {
                for (gender in genderFilter) {
                    if (!metadata.genderFilter.contains(gender)) {
                        metadata.genderFilter.add(gender)
                    }
                }
                AppLogger.debug("QuestionProcessor", "genderFilter accumulated: ${metadata.genderFilter}")
            }
        } ?: run {
            (optionMeta.genderType ?: optionMeta.gender)?.let { gender ->
                metadata.gender = gender
                // Convert to genderFilter for consistency and accumulate
                if (!metadata.genderFilter.contains(gender)) {
                    metadata.genderFilter.add(gender)
                }
                AppLogger.debug("QuestionProcessor", "gender converted and accumulated: ${metadata.genderFilter}")
            }
        }

        // Context
        optionMeta.occasion?.let { metadata.preferredOccasions.addAll(it) }
        optionMeta.season?.let { metadata.preferredSeasons.addAll(it) }
        optionMeta.personality?.let { metadata.personalityTraits.addAll(it) }

        // Performance
        optionMeta.getIntensityString()?.let { metadata.presencePreference = it }
        optionMeta.intensityMax?.let { metadata.presenceMax = it }
        optionMeta.duration?.let { duration ->
            AppLogger.debug("QuestionProcessor", "duration from option: $duration (count: ${duration.size})")
            metadata.durationPreference.addAll(duration)
        }
        optionMeta.getProjectionString()?.let { metadata.projectionPreference = it }

        // presence (Flow A/B) - map to presence and projection
        optionMeta.getPresenceString()?.let { presence ->
            val (mappedPresence, mappedProjection) = mapPresenceToIntensityAndProjection(presence)
            if (metadata.presencePreference == null) metadata.presencePreference = mappedPresence
            if (metadata.projectionPreference == null) metadata.projectionPreference = mappedProjection
            AppLogger.debug("QuestionProcessor", "presence '$presence' → presence: $mappedPresence, projection: $mappedProjection")
        }

        // Exclusions
        optionMeta.excludeFamilies?.let { metadata.excludeFamilies.addAll(it) }
        optionMeta.excludeNotes?.let { metadata.excludeNotes.addAll(it) }

        // Specific notes (Profile B)
        optionMeta.mustContainNotes?.let { metadata.mustContainNotes.addAll(it) }
        optionMeta.heartNotesBonus?.let { metadata.heartNotesBonus.addAll(it) }
        optionMeta.baseNotesBonus?.let { metadata.baseNotesBonus.addAll(it) }

        // Structure preferences (Profile C)
        optionMeta.phasePreference?.let { metadata.phasePreference = it }
        optionMeta.discoveryMode?.let { metadata.discoveryMode = it }

        // Accessibility (Flow A - question A6)
        optionMeta.priceRange?.let { priceRange ->
            metadata.priceRange.addAll(priceRange)
            AppLogger.debug("QuestionProcessor", "priceRange extracted: $priceRange")
        }
        optionMeta.marketSegment?.let { metadata.marketSegment.addAll(it) }
        optionMeta.lineType?.let { lineType ->
            metadata.lineType.addAll(lineType)
            AppLogger.debug("QuestionProcessor", "lineType extracted: $lineType")
        }

        // Perfume era (Flow B - question B7)
        (optionMeta.yearRange as? String)?.let { metadata.yearRangePreference = it }

        // Region/Tradition (Flow B - question B8)
        optionMeta.region?.let { metadata.preferredRegions.add(it) }
    }

    /**
     * Map unified presence value to intensity and projection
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
     * Merge family contributions
     */
    private fun mergeContributions(
        contributions: Map<String, Double>,
        target: MutableMap<String, Double>
    ) {
        for ((family, score) in contributions) {
            target[family] = (target[family] ?: 0.0) + score
        }
    }

    /**
     * Normalize contributions from multiple reference perfumes
     */
    private fun normalizePerfumeContributions(
        contributions: Map<String, Double>,
        perfumeCount: Int
    ): Map<String, Double> {
        if (perfumeCount <= 0) return contributions

        // If multiple perfumes, normalize to avoid dominating
        // but maintain their relative importance
        val normalizationFactor = when {
            perfumeCount == 1 -> 1.0
            perfumeCount == 2 -> multiPerfumeNormalizationFactor // 0.7
            else -> multiPerfumeNormalizationFactor * 0.8 // 0.56 for 3+ perfumes
        }

        return contributions.mapValues { it.value * normalizationFactor }
    }
}
