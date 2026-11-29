package com.jrlabs.baura.data.model

import java.util.Locale

/**
 * Nota viva de la comunidad. La calculan las Cloud Functions (codebase `community-ratings`): parte de
 * `popularity` y se mueve con las valoraciones de quien lo ha probado. La app solo escribe la opinión del
 * usuario en `users/{uid}/tried_perfumes/{perfumeId}` (`rating`, `userDuration`, `userPresence`).
 */
object PerfumeRating {
    /** "9,5 (1)" con valoraciones, "10,0" sin ellas; null si no hay nota (como `PerfumeRating.text` en iOS) */
    fun text(rating: Double?, count: Int?, locale: Locale = Locale.getDefault()): String? {
        rating ?: return null
        val value = format(rating, locale)
        return if (count != null && count > 0) "$value ($count)" else value
    }

    /** Un decimal con el separador del idioma ("8,7" en español) */
    fun format(rating: Double, locale: Locale = Locale.getDefault()): String = String.format(locale, "%.1f", rating)

    /** Usuarios que han votado una escala (duración o estela); 0 si nadie */
    fun voteCount(votes: Map<String, Int>?): Int = votes?.values?.sum() ?: 0
}

/** La nota que se muestra, filtra y ordena: la viva si hay valoraciones; si no, la popularity inicial */
val Perfume.currentRating: Double? get() = ratingAverage ?: popularity
val Perfume.ratingText: String? get() = PerfumeRating.text(currentRating, ratingCount)
val Perfume.durationVoteCount: Int get() = PerfumeRating.voteCount(durationVotes)
val Perfume.presenceVoteCount: Int get() = PerfumeRating.voteCount(presenceVotes)

val PerfumeMetadata.ratingText: String? get() = PerfumeRating.text(currentRating, ratingCount)
