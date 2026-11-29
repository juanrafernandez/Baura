package com.jrlabs.baura.domain

import com.jrlabs.baura.data.model.Perfume
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result of similarity calculation between two perfumes
 */
data class SimilarityResult(
    val perfume: Perfume,
    val matchPercentage: Double,
    val baseNotesScore: Double,
    val heartNotesScore: Double,
    val topNotesScore: Double,
    val familyScore: Double,
    val subfamilyScore: Double,
    val characteristicsScore: Double,
    val crossLayerBonus: Double,
    val perfumistBonus: Double,
    val signaturePenalty: Double,
    /** Misma pirámide declarada (clones): lo dice la ficha, no garantiza que huelan igual */
    val sameNotes: Boolean = false
)

/**
 * SimilarityCalculator - Calculates composition similarity between perfumes
 *
 * EXACT PORT from iOS UnifiedRecommendationEngine.calculateSimilarityScore()
 *
 * Algorithm (max 120 points; the score is scaled to 0-100 over that maximum):
 * 1. Base notes: 35 points
 * 2. Heart notes: 25 points
 * 3. Top notes: 15 points
 * 4. Family: 15 points (8 if subfamily match)
 * 5. Subfamilies: 10 points
 * 6. Cross-layer bonus: 10 points
 * 7. Presence + Duration: 5 points (2.5 each)
 * 8. Signature penalty: -10 max (5 per missing note)
 * 9. Perfumist bonus: +5 points
 */
@Singleton
class SimilarityCalculator @Inject constructor() {

    companion object {
        /**
         * Suma máxima de los pesos (35+25+15+15+10+10+5 y +5 de mismo perfumista). El score se escala a 0-100
         * con ella: antes la suma podía llegar a 120 y se recortaba a 100, así que perfumes distintos salían al 100%
         */
        const val MAX_RAW_SCORE = 120.0

        /** Umbral para considerar "similar" (era 40 sobre la escala sin normalizar: 40 × 100/120), como iOS */
        const val MINIMUM_MATCH_THRESHOLD = 33.0

        /**
         * Peso de las notas de la referencia que tiene el candidato frente a las del candidato que tiene la
         * referencia. Solo en un sentido, un candidato con todas las notas de la referencia y muchas más puntuaba
         * como idéntico; del todo simétrico castigaría a los perfumes mejor documentados
         */
        private const val REFERENCE_COVERAGE_WEIGHT = 0.75

        // Related note match factor (same as iOS: relatedNoteMatchFactor = 0.6)
        private const val RELATED_NOTE_MATCH_FACTOR = 0.6

        // Signature notes that deserve penalty if missing (from iOS)
        private val SIGNATURE_ROOTS = setOf(
            "tabaco", "tobacco", "oud", "cuero", "leather",
            "rosa", "rose", "tuberosa", "iris",
            "vainilla", "vanilla", "cafe", "coffee", "chocolate",
            "incienso", "frankincense", "mirra", "myrrh"
        )
    }

    /**
     * Calculate similarity between a reference perfume and a list of candidates
     * Returns only results above the minimum threshold, sorted by match percentage
     */
    fun calculateSimilarities(
        reference: Perfume,
        candidates: List<Perfume>,
        excludeSameBrand: Boolean = false
    ): List<SimilarityResult> {
        return candidates
            .filter { it.id != reference.id && it.key != reference.key }
            .filter { !excludeSameBrand || it.brand != reference.brand }
            .map { candidate -> calculateSimilarity(reference, candidate) }
            .filter { it.matchPercentage >= MINIMUM_MATCH_THRESHOLD }
            .sortedByDescending { it.matchPercentage }
    }

    /**
     * Calculate similarity between two perfumes
     * EXACT PORT from iOS calculateSimilarityScore()
     */
    fun calculateSimilarity(reference: Perfume, candidate: Perfume): SimilarityResult {
        var totalScore = 0.0

        // Prepare note sets (lowercased like iOS)
        val refBaseNotes = (reference.baseNotes ?: emptyList()).map { it.lowercase() }.toSet()
        val candBaseNotes = (candidate.baseNotes ?: emptyList()).map { it.lowercase() }.toSet()

        val refHeartNotes = (reference.heartNotes ?: emptyList()).map { it.lowercase() }.toSet()
        val candHeartNotes = (candidate.heartNotes ?: emptyList()).map { it.lowercase() }.toSet()

        val refTopNotes = (reference.topNotes ?: emptyList()).map { it.lowercase() }.toSet()
        val candTopNotes = (candidate.topNotes ?: emptyList()).map { it.lowercase() }.toSet()

        // ═══════════════════════════════════════════════════════════════
        // 1. NOTAS DE FONDO COMPARTIDAS (peso: 35 puntos)
        // iOS: if !refBaseNotes.isEmpty && !candBaseNotes.isEmpty
        // ═══════════════════════════════════════════════════════════════
        var baseNotesScore = 0.0
        if (refBaseNotes.isNotEmpty() && candBaseNotes.isNotEmpty()) {
            val baseMatchRatio = blendedNotesSimilarity(refBaseNotes, candBaseNotes)
            baseNotesScore = 35.0 * baseMatchRatio
            totalScore += baseNotesScore
        }

        // ═══════════════════════════════════════════════════════════════
        // 2. NOTAS DE CORAZÓN COMPARTIDAS (peso: 25 puntos)
        // iOS: if !refHeartNotes.isEmpty && !candHeartNotes.isEmpty
        // ═══════════════════════════════════════════════════════════════
        var heartNotesScore = 0.0
        if (refHeartNotes.isNotEmpty() && candHeartNotes.isNotEmpty()) {
            val heartMatchRatio = blendedNotesSimilarity(refHeartNotes, candHeartNotes)
            heartNotesScore = 25.0 * heartMatchRatio
            totalScore += heartNotesScore
        }

        // ═══════════════════════════════════════════════════════════════
        // 3. NOTAS DE SALIDA COMPARTIDAS (peso: 15 puntos)
        // iOS: if !refTopNotes.isEmpty && !candTopNotes.isEmpty
        // ═══════════════════════════════════════════════════════════════
        var topNotesScore = 0.0
        if (refTopNotes.isNotEmpty() && candTopNotes.isNotEmpty()) {
            val topMatchRatio = blendedNotesSimilarity(refTopNotes, candTopNotes)
            topNotesScore = 15.0 * topMatchRatio
            totalScore += topNotesScore
        }

        // ═══════════════════════════════════════════════════════════════
        // 4. FAMILIA PRINCIPAL (peso: 15 puntos)
        // iOS exact logic:
        // - if candidate.family == reference.family → +15
        // - else if reference.subfamilies.contains(candidate.family) ||
        //          candidate.subfamilies.contains(reference.family) → +8
        // ═══════════════════════════════════════════════════════════════
        var familyScore = 0.0
        if (candidate.family == reference.family) {
            familyScore = 15.0
        } else if (reference.subfamilies.contains(candidate.family) ||
            candidate.subfamilies.contains(reference.family)) {
            familyScore = 8.0
        }
        totalScore += familyScore

        // ═══════════════════════════════════════════════════════════════
        // 5. SUBFAMILIAS COMPARTIDAS (peso: 10 puntos)
        // iOS: if !reference.subfamilies.isEmpty && !candidate.subfamilies.isEmpty
        // ═══════════════════════════════════════════════════════════════
        var subfamilyScore = 0.0
        if (reference.subfamilies.isNotEmpty() && candidate.subfamilies.isNotEmpty()) {
            val refSubfamilies = reference.subfamilies.toSet()
            val candSubfamilies = candidate.subfamilies.toSet()
            val subfamilyIntersection = refSubfamilies.intersect(candSubfamilies)
            val subfamilyRatio = subfamilyIntersection.size.toDouble() / refSubfamilies.size.toDouble()
            subfamilyScore = 10.0 * subfamilyRatio
            totalScore += subfamilyScore
        }

        // ═══════════════════════════════════════════════════════════════
        // 6. BONUS CROSS-LAYER (peso: 10 puntos)
        // iOS: allRefNotes = refBaseNotes.union(refHeartNotes).union(refTopNotes)
        // ═══════════════════════════════════════════════════════════════
        var crossLayerBonus = 0.0
        val allRefNotes = refBaseNotes.union(refHeartNotes).union(refTopNotes)
        val allCandNotes = candBaseNotes.union(candHeartNotes).union(candTopNotes)

        if (allRefNotes.isNotEmpty() && allCandNotes.isNotEmpty()) {
            val crossLayerMatchRatio = blendedNotesSimilarity(allRefNotes, allCandNotes)
            crossLayerBonus = 10.0 * crossLayerMatchRatio
            totalScore += crossLayerBonus
        }

        // ═══════════════════════════════════════════════════════════════
        // 7. PRESENCIA Y DURACIÓN (peso: 5 puntos)
        // iOS: 2.5 for presence match, 2.5 for duration match
        // Only compare if both values are non-null
        // ═══════════════════════════════════════════════════════════════
        var characteristicsScore = 0.0
        if (!reference.presence.isNullOrEmpty() && !candidate.presence.isNullOrEmpty() &&
            reference.presence == candidate.presence) {
            characteristicsScore += 2.5
        }
        if (!reference.duration.isNullOrEmpty() && !candidate.duration.isNullOrEmpty() &&
            reference.duration == candidate.duration) {
            characteristicsScore += 2.5
        }
        totalScore += characteristicsScore

        // ═══════════════════════════════════════════════════════════════
        // 8. PENALIZACIÓN: NOTAS SIGNATURE FALTANTES (-10 puntos máx)
        // iOS CRITICAL: Only uses base+heart notes, NOT top notes!
        // candAllNotes = candBaseNotes.union(candHeartNotes)
        // refAllNotes = refBaseNotes.union(refHeartNotes)
        // ═══════════════════════════════════════════════════════════════
        val candSignatureNotes = candBaseNotes.union(candHeartNotes)
        val refSignatureNotes = refBaseNotes.union(refHeartNotes)

        val candSignatureRoots = extractSignatureRoots(candSignatureNotes)
        val refSignatureRoots = extractSignatureRoots(refSignatureNotes)

        // Only penalize if reference has signature notes that candidate doesn't have
        val missingSignatureInCand = refSignatureRoots.subtract(candSignatureRoots)
        var signaturePenalty = 0.0
        if (missingSignatureInCand.isNotEmpty()) {
            signaturePenalty = minOf(missingSignatureInCand.size * 5.0, 10.0)
            totalScore -= signaturePenalty
        }

        // ═══════════════════════════════════════════════════════════════
        // 9. BONUS: MISMO PERFUMISTA (+5 puntos)
        // ═══════════════════════════════════════════════════════════════
        var perfumistBonus = 0.0
        val refPerfumists = reference.perfumists
        val candPerfumists = candidate.perfumists
        if (!refPerfumists.isNullOrEmpty() && !candPerfumists.isNullOrEmpty()) {
            val refSet = refPerfumists.toSet()
            val candSet = candPerfumists.toSet()
            if (refSet.intersect(candSet).isNotEmpty()) {
                perfumistBonus = 5.0
                totalScore += perfumistBonus
            }
        }

        // Escalar a 0-100 sobre la suma máxima posible y asegurar el rango (iOS)
        val finalScore = maxOf(0.0, minOf(totalScore * 100.0 / MAX_RAW_SCORE, 100.0))

        return SimilarityResult(
            perfume = candidate,
            matchPercentage = finalScore,
            baseNotesScore = baseNotesScore,
            heartNotesScore = heartNotesScore,
            topNotesScore = topNotesScore,
            familyScore = familyScore,
            subfamilyScore = subfamilyScore,
            characteristicsScore = characteristicsScore,
            crossLayerBonus = crossLayerBonus,
            perfumistBonus = perfumistBonus,
            signaturePenalty = signaturePenalty,
            sameNotes = hasSameNotes(reference, candidate)
        )
    }

    /** Misma pirámide (salida, corazón y fondo) que el perfume de referencia, como `hasSameNotes` en iOS */
    fun hasSameNotes(reference: Perfume, candidate: Perfume): Boolean {
        fun layers(p: Perfume) = listOf(p.topNotes, p.heartNotes, p.baseNotes)
            .map { notes -> notes.orEmpty().map { it.lowercase() }.toSet() }
        val referenceLayers = layers(reference)
        if (referenceLayers.all { it.isEmpty() }) return false
        return referenceLayers == layers(candidate)
    }

    /**
     * Calculate notes similarity using root matching
     * EXACT PORT from iOS calculateNotesSimilarity()
     *
     * - Exact match: 100% (1.0)
     * - Same root (rosa vs rosa_damascena): 60% (0.6)
     * - No match: 0%
     */
    /** Similitud de notas en los dos sentidos, ponderada por [REFERENCE_COVERAGE_WEIGHT] */
    private fun blendedNotesSimilarity(referenceNotes: Set<String>, candidateNotes: Set<String>): Double {
        val referenceCoverage = calculateNotesSimilarity(referenceNotes, candidateNotes)
        val candidateCoverage = calculateNotesSimilarity(candidateNotes, referenceNotes)
        return REFERENCE_COVERAGE_WEIGHT * referenceCoverage + (1 - REFERENCE_COVERAGE_WEIGHT) * candidateCoverage
    }

    private fun calculateNotesSimilarity(referenceNotes: Set<String>, candidateNotes: Set<String>): Double {
        if (referenceNotes.isEmpty()) return 0.0

        var totalSimilarity = 0.0

        for (refNote in referenceNotes) {
            val refRoot = extractNoteRoot(refNote)

            // Find best match for this note
            var bestMatch = 0.0

            for (candNote in candidateNotes) {
                if (refNote == candNote) {
                    // Exact match: 100%
                    bestMatch = 1.0
                    break
                } else {
                    val candRoot = extractNoteRoot(candNote)
                    if (refRoot == candRoot) {
                        // Same root: 60%
                        bestMatch = maxOf(bestMatch, RELATED_NOTE_MATCH_FACTOR)
                    }
                }
            }

            totalSimilarity += bestMatch
        }

        return totalSimilarity / referenceNotes.size.toDouble()
    }

    /**
     * Extract note root (first word before underscore)
     * iOS: extractNoteRoot() - if let underscoreIndex = note.firstIndex(of: "_")
     */
    private fun extractNoteRoot(note: String): String {
        val underscoreIndex = note.indexOf('_')
        return if (underscoreIndex >= 0) {
            note.substring(0, underscoreIndex)
        } else {
            note
        }
    }

    /**
     * Extract signature roots from a set of notes
     * iOS exact logic from extractSignatureRoots(from:)
     */
    private fun extractSignatureRoots(notes: Set<String>): Set<String> {
        val roots = mutableSetOf<String>()
        for (note in notes) {
            val root = extractNoteRoot(note)
            if (SIGNATURE_ROOTS.contains(root)) {
                roots.add(root)
            }
            // Also check if the full note is in signature roots
            if (SIGNATURE_ROOTS.contains(note)) {
                roots.add(note)
            }
        }
        return roots
    }
}
