package com.jrlabs.baura.domain.recommendation

import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.UnifiedProfileMetadata
import kotlin.math.abs

/**
 * RecommendationFilters - Equivalent to RecommendationFilters.swift
 * Filtros y validaciones para el motor de recomendaciones
 * Los filtros se aplican ANTES del scoring para reducir el pool de perfumes
 */
object RecommendationFilters {

    // MARK: - Price Filter (TODOS LOS FLOWS)

    /**
     * Filtro de precio - Filtro DURO que excluye perfumes fuera del rango de precio
     * - Si allowedPrices incluye todos los precios (4), no filtra
     * - Si está vacío, no filtra
     */
    fun filterByPrice(perfumes: List<Perfume>, allowedPrices: List<String>?): List<Perfume> {
        if (allowedPrices.isNullOrEmpty()) return perfumes

        // Si incluye todos los precios, no filtrar
        val allPrices = listOf("€", "€€", "€€€", "€€€€")
        if (allowedPrices.toSet() == allPrices.toSet() || allowedPrices.size >= 4) {
            return perfumes
        }

        return perfumes.filter { perfume ->
            perfume.price?.let { allowedPrices.contains(it) } ?: false
        }
    }

    // MARK: - Market Segment Filter (Flow B/C)

    /**
     * Filtro de segmento de mercado - Filtro DURO
     * Valores válidos: "mainstream", "designer", "niche", "indie"
     */
    fun filterByMarketSegment(perfumes: List<Perfume>, allowedSegments: List<String>?): List<Perfume> {
        if (allowedSegments.isNullOrEmpty()) return perfumes

        // Si incluye "all", no filtrar
        if (allowedSegments.any { it.lowercase() == "all" }) {
            return perfumes
        }

        val segmentsLower = allowedSegments.map { it.lowercase() }
        return perfumes.filter { perfume ->
            perfume.marketSegment?.let { segmentsLower.contains(it.lowercase()) } ?: false
        }
    }

    // MARK: - Line Type Filter (Flow A/B/C)

    /**
     * Filtro de tipo de línea - Filtro DURO
     * Valores válidos: "mainline", "exclusive", "private", "limited"
     */
    fun filterByLineType(perfumes: List<Perfume>, allowedLineTypes: List<String>?): List<Perfume> {
        if (allowedLineTypes.isNullOrEmpty()) return perfumes

        // Si incluye "all", no filtrar
        if (allowedLineTypes.any { it.lowercase() == "all" }) {
            return perfumes
        }

        val lineTypesLower = allowedLineTypes.map { it.lowercase() }
        return perfumes.filter { perfume ->
            perfume.lineType?.let {
                lineTypesLower.contains(it.lowercase())
            } ?: run {
                // Sin lineType conocido:
                // - Si solo buscan "mainline", asumir que null = mainline (es el default)
                // - Si buscan exclusive/private/limited, excluir
                lineTypesLower == listOf("mainline")
            }
        }
    }

    // MARK: - Gender Matching

    /**
     * Verifica si el perfume coincide con la preferencia de género
     */
    fun matchesGender(perfume: Perfume, preference: String): Boolean {
        val perfumeGender = perfume.gender.lowercase().trim()
        val preferredGender = preference.lowercase().trim()

        if (preferredGender == "any" || preferredGender == "all") {
            return true
        }

        if (perfumeGender == "unisex" || preferredGender == "unisex") {
            return true
        }

        val maleVariants = listOf("hombre", "masculino", "male", "man", "men", "masculine")
        val femaleVariants = listOf("mujer", "femenino", "female", "woman", "women", "feminine")

        val isMalePreference = maleVariants.contains(preferredGender)
        val isFemalePreference = femaleVariants.contains(preferredGender)
        val isMalePerfume = maleVariants.contains(perfumeGender)
        val isFemalePerfume = femaleVariants.contains(perfumeGender)

        return (isMalePreference && isMalePerfume) || (isFemalePreference && isFemalePerfume)
    }

    /**
     * Verifica si el perfume coincide con alguno de los géneros permitidos (genderFilter)
     * Ejemplo: genderFilter=["masculine", "unisex"] → pasa masculine y unisex, NO feminine
     */
    fun matchesGenderFilter(perfume: Perfume, allowedGenders: List<String>): Boolean {
        // Si no hay filtro, todos pasan
        if (allowedGenders.isEmpty()) return true

        val perfumeGender = perfume.gender.lowercase().trim()

        // Normalizar los géneros permitidos
        val normalizedAllowed = allowedGenders.map { it.lowercase().trim() }

        // Variantes de cada género
        val maleVariants = listOf("hombre", "masculino", "male", "man", "men", "masculine")
        val femaleVariants = listOf("mujer", "femenino", "female", "woman", "women", "feminine")
        val unisexVariants = listOf("unisex")

        // Determinar qué géneros están permitidos en el filtro
        val allowsMale = normalizedAllowed.any { maleVariants.contains(it) }
        val allowsFemale = normalizedAllowed.any { femaleVariants.contains(it) }
        val allowsUnisex = normalizedAllowed.any { unisexVariants.contains(it) }

        // Determinar el género del perfume
        val isMalePerfume = maleVariants.contains(perfumeGender)
        val isFemalePerfume = femaleVariants.contains(perfumeGender)
        val isUnisexPerfume = unisexVariants.contains(perfumeGender)

        // Verificar coincidencia exacta
        if (isMalePerfume && allowsMale) return true
        if (isFemalePerfume && allowsFemale) return true
        if (isUnisexPerfume && allowsUnisex) return true

        return false
    }

    // MARK: - Presence Matching (Profile B)

    /**
     * Verifica si el perfume cumple con el límite de presencia máxima
     */
    fun matchesPresenceLimit(perfume: Perfume, maxPresence: String): Boolean {
        val presenceLevels = mapOf(
            "intimate" to 1, "light" to 1, "low" to 1,
            "moderate" to 2, "medium" to 2,
            "notable" to 3, "high" to 3,
            "powerful" to 4, "extreme" to 4, "very_high" to 4
        )

        val perfumePresence = perfume.presence?.lowercase()?.trim()
        val maxPresenceNormalized = maxPresence.lowercase().trim()

        if (perfumePresence.isNullOrEmpty()) {
            return true // No presence data, don't filter out
        }

        val perfumeLevel = presenceLevels[perfumePresence]
        val maxLevel = presenceLevels[maxPresenceNormalized]

        if (perfumeLevel == null || maxLevel == null) {
            return true
        }

        return perfumeLevel <= maxLevel
    }

    // MARK: - Required Notes (Profile B)

    /**
     * Verifica si el perfume contiene TODAS las notas requeridas
     */
    fun containsAllRequiredNotes(perfume: Perfume, requiredNotes: List<String>): Boolean {
        val allNotes = (perfume.topNotes.orEmpty()) +
                (perfume.heartNotes.orEmpty()) +
                (perfume.baseNotes.orEmpty())
        val allNotesLower = allNotes.map { it.lowercase().trim() }

        for (requiredNote in requiredNotes) {
            val noteLower = requiredNote.lowercase().trim()
            if (!allNotesLower.contains(noteLower)) {
                return false
            }
        }

        return true
    }

    // MARK: - Accessibility Matching (Flow A - A7)

    /**
     * Verifica si el perfume coincide con las preferencias de accesibilidad
     * Este es un filtro SUAVE: si no hay preferencias, pasa todo
     */
    data class AccessibilityResult(val passes: Boolean, val score: Double)

    fun matchesAccessibility(perfume: Perfume, metadata: UnifiedProfileMetadata): AccessibilityResult {
        var matchCount = 0
        var totalChecks = 0

        // Capture to local val to avoid smart cast issues
        val priceRange = metadata.priceRange
        val preferredMarketSegments = metadata.preferredMarketSegments

        // Verificar precio
        if (!priceRange.isNullOrEmpty()) {
            totalChecks++
            perfume.price?.let { price ->
                if (priceRange.contains(price)) {
                    matchCount++
                }
            }
        }

        // Verificar segmento de mercado
        if (!preferredMarketSegments.isNullOrEmpty()) {
            totalChecks++
            perfume.marketSegment?.let { segment ->
                if (preferredMarketSegments.any { it.equals(segment, ignoreCase = true) }) {
                    matchCount++
                }
            }
        }

        // Si no hay preferencias de accesibilidad, todo pasa con score 1.0
        if (totalChecks == 0) {
            return AccessibilityResult(true, 1.0)
        }

        // Calcular score de accesibilidad (0.0 a 1.0)
        val score = matchCount.toDouble() / totalChecks.toDouble()

        // Siempre pasa el filtro, pero con diferente score
        return AccessibilityResult(true, score)
    }

    // MARK: - Year Range Matching (Flow B/C)

    /**
     * Verifica si el perfume coincide con la preferencia de época
     * Este es un filtro DURO: excluye perfumes fuera del rango de años seleccionado
     *
     * Rangos según especificación:
     * - vintage: < 1990 (Shalimar 1925, Opium 1977, Kouros 1981)
     * - classic: 1990-2004 (Angel 1992, Le Male 1995, L'Eau d'Issey 1992)
     * - modern: 2005-2014 (Aventus 2010, La Nuit de L'Homme 2009)
     * - recent: >= 2015 (Sauvage 2015, Lost Cherry 2018)
     */
    fun matchesYearRange(perfume: Perfume, yearRange: String?): Boolean {
        // Sin preferencia = todo pasa
        if (yearRange.isNullOrEmpty()) return true

        // "me_da_igual" o similar = todo pasa
        val normalizedRange = yearRange.lowercase()
        if (normalizedRange.contains("igual") || normalizedRange == "all" || normalizedRange == "any") {
            return true
        }

        // Sin año conocido en el perfume = no pasa el filtro
        val perfumeYear = perfume.year ?: return false

        // Verificar si el año del perfume está en el rango seleccionado
        return when (normalizedRange) {
            "vintage" -> perfumeYear < 1990
            "classic" -> perfumeYear in 1990..2004
            "modern" -> perfumeYear in 2005..2014
            "recent" -> perfumeYear >= 2015
            else -> true // Valor desconocido = todo pasa
        }
    }

    /**
     * Filtro de año para arrays de eras (Flow B/C permiten múltiples)
     */
    fun filterByYear(perfumes: List<Perfume>, allowedEras: List<String>?): List<Perfume> {
        if (allowedEras.isNullOrEmpty()) return perfumes

        // Si incluye todas las épocas, no filtrar
        val allEras = listOf("vintage", "classic", "modern", "recent")
        val erasLower = allowedEras.map { it.lowercase() }
        if (erasLower.toSet() == allEras.toSet() || erasLower.contains("all")) {
            return perfumes
        }

        return perfumes.filter { perfume ->
            val year = perfume.year ?: return@filter false

            erasLower.any { era ->
                when (era) {
                    "vintage" -> year < 1990
                    "classic" -> year in 1990..2004
                    "modern" -> year in 2005..2014
                    "recent" -> year >= 2015
                    else -> false
                }
            }
        }
    }

    /**
     * Filtro de región para arrays (Flow B/C)
     */
    fun filterByRegion(perfumes: List<Perfume>, allowedRegions: List<String>?): List<Perfume> {
        if (allowedRegions.isNullOrEmpty()) return perfumes

        // "all" significa cualquier región
        if (allowedRegions.any { it.lowercase() == "all" }) {
            return perfumes
        }

        val regionsLower = allowedRegions.map { it.lowercase() }
        return perfumes.filter { perfume ->
            perfume.region?.let { regionsLower.contains(it.lowercase()) } ?: false
        }
    }

    // MARK: - Region Matching (Flow B - B8)

    /**
     * Verifica si el perfume coincide con la preferencia de región
     * Este es un filtro DURO: excluye perfumes que no son de la región seleccionada
     */
    fun matchesRegion(perfume: Perfume, preferredRegions: List<String>?): Boolean {
        // Sin preferencia = todo pasa
        if (preferredRegions.isNullOrEmpty()) return true

        // "all" significa cualquier región
        if (preferredRegions.any { it.lowercase() == "all" }) {
            return true
        }

        // Sin región conocida en el perfume = no pasa el filtro
        val perfumeRegion = perfume.region
        if (perfumeRegion.isNullOrEmpty()) return false

        // Verificar si la región del perfume está en las preferencias
        return preferredRegions.any { it.equals(perfumeRegion, ignoreCase = true) }
    }
}
