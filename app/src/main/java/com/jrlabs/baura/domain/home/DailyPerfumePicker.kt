package com.jrlabs.baura.domain.home

import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DailyPerfumePick(
    val profile: UnifiedProfile,
    val recommendation: RecommendedPerfume
)

/**
 * Elige el "perfume del día" de Inicio entre las recomendaciones ya calculadas de los perfiles personales.
 * Sin estado: el mismo día da siempre el mismo perfume. Port de DailyPerfumePicker.swift.
 */
object DailyPerfumePicker {

    /** Día de referencia a partir del cual se cuentan los días de rotación */
    private val REFERENCE_DATE: LocalDate = LocalDate.of(2024, 1, 1)

    /**
     * Cada día toca un perfil (rotando por `orderIndex`) y, dentro de él, la siguiente recomendación
     * por afinidad. Al acabar la lista vuelve a empezar.
     *
     * @param today día local para el que se elige (el cambio de día es a medianoche local)
     * @param isAvailable descarta recomendaciones que no deben mostrarse (ya probadas, no están en el catálogo)
     */
    fun pick(
        profiles: List<UnifiedProfile>,
        today: LocalDate = LocalDate.now(),
        isAvailable: (RecommendedPerfume) -> Boolean = { true }
    ): DailyPerfumePick? {
        val candidatesByProfile = profiles
            .sortedBy { it.order }
            .map { profile ->
                profile to activeRecommendations(profile)
                    .filter(isAvailable)
                    .sortedByDescending { it.matchPercentage }
            }
            .filter { (_, recommendations) -> recommendations.isNotEmpty() }

        if (candidatesByProfile.isEmpty()) return null

        val day = dayIndex(today)
        val (profile, recommendations) = candidatesByProfile[day % candidatesByProfile.size]
        val position = (day / candidatesByProfile.size) % recommendations.size
        return DailyPerfumePick(profile, recommendations[position])
    }

    /** Recomendaciones sin las descartadas por el usuario (`activeRecommendations` en iOS) */
    fun activeRecommendations(profile: UnifiedProfile): List<RecommendedPerfume> {
        val dismissed = profile.dismissedPerfumeIds.orEmpty().toSet()
        return profile.recommendedPerfumes.orEmpty().filter { it.perfumeId !in dismissed }
    }

    /** Días transcurridos desde la fecha de referencia (nunca negativo) */
    fun dayIndex(today: LocalDate): Int =
        maxOf(0L, ChronoUnit.DAYS.between(REFERENCE_DATE, today)).toInt()
}
