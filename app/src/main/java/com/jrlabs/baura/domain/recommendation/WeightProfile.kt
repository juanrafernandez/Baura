package com.jrlabs.baura.domain.recommendation

import com.jrlabs.baura.data.model.enums.ExperienceLevel
import com.jrlabs.baura.data.model.enums.ProfileType

/**
 * WeightProfile - Equivalent to WeightProfile.swift
 * Pesos contextuales según tipo de perfil y nivel de experiencia
 * Utilizado por UnifiedRecommendationEngine para ajustar la importancia de cada factor
 *
 * IMPORTANTE: Los pesos SOLO incluyen parámetros que se capturan en las preguntas.
 * - Flow A (beginner): families + context = 100%
 * - Flow B (intermediate): families + notes + context = 100%
 * - Flow C (expert): families + notes + context = 100%
 *
 * FamilyMatch incluye: familia, subfamilias, intensity, duration, projection
 * ContextMatch incluye: occasions, seasons, personalities
 *
 * NOTA: Accesibilidad (price, marketSegment) se usa como FILTRO, no como peso
 */
data class WeightProfile(
    val families: Double,
    val notes: Double,
    val context: Double,
    val popularity: Double,
    val price: Double,
    val occasion: Double,
    val season: Double
) {
    companion object {
        /**
         * Obtiene pesos ajustados según el tipo de perfil y nivel de experiencia
         * NOTA: Popularidad ya NO afecta el score, solo se usa para ordenar resultados
         * NOTA: Price NO se incluye porque no se captura en las preguntas
         */
        fun getWeights(profileType: ProfileType, experienceLevel: ExperienceLevel): WeightProfile {
            return if (profileType == ProfileType.PERSONAL) {
                when (experienceLevel) {
                    ExperienceLevel.BEGINNER -> {
                        // Flow A (7 preguntas): Solo familias y contexto
                        // FamilyMatch (80%) + ContextMatch (20%) = 100%
                        WeightProfile(
                            families = 0.80,
                            notes = 0.00,
                            context = 0.20,
                            popularity = 0.00,
                            price = 0.00,
                            occasion = 0.10,
                            season = 0.10
                        )
                    }
                    ExperienceLevel.INTERMEDIATE -> {
                        // Flow B: Familias + notas + contexto
                        // FamilyMatch (65%) + NotesMatch (20%) + ContextMatch (15%) = 100%
                        WeightProfile(
                            families = 0.65,
                            notes = 0.20,
                            context = 0.15,
                            popularity = 0.00,
                            price = 0.00,
                            occasion = 0.075,
                            season = 0.075
                        )
                    }
                    ExperienceLevel.ADVANCED, ExperienceLevel.EXPERT -> {
                        // Flow C: Mayor peso en notas específicas
                        // FamilyMatch (55%) + NotesMatch (30%) + ContextMatch (15%) = 100%
                        WeightProfile(
                            families = 0.55,
                            notes = 0.30,
                            context = 0.15,
                            popularity = 0.00,
                            price = 0.00,
                            occasion = 0.075,
                            season = 0.075
                        )
                    }
                }
            } else {
                // Gift: Pesos fijos (no depende de experiencia del receptor)
                // FamilyMatch (50%) + NotesMatch (15%) + ContextMatch (35%) = 100%
                // Context más alto porque en regalo importa mucho la ocasión
                WeightProfile(
                    families = 0.50,
                    notes = 0.15,
                    context = 0.35,
                    popularity = 0.00,
                    price = 0.00,
                    occasion = 0.175,
                    season = 0.175
                )
            }
        }
    }
}
