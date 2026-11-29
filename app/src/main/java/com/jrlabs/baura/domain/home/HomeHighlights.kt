package com.jrlabs.baura.domain.home

import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.WishlistItem
import java.text.Normalizer
import java.time.LocalDate

/**
 * Segunda fila de Inicio: un perfume de la lista de deseos y una novedad, distintos cada día.
 * Sin estado: el día elige la posición en una lista con orden estable, así que lo que pase en otras
 * pantallas (probar o quitar perfumes) no cambia el elegido de hoy. Port de HomeHighlights.swift.
 */
object HomeHighlights {

    /** Novedades: lanzamientos de este año y del anterior */
    const val NOVELTY_YEARS = 2

    /** Formatos que no se proponen como novedad: aceites y brumas (el mismo perfume en otro formato) */
    private val EXCLUDED_FORMAT_WORDS = setOf("oil", "oils", "mist", "brume", "huile")

    /**
     * Perfume de la lista de deseos para hoy, en orden de cuándo se añadió, sin los de [excluding]
     * (el perfume del día: si está en la lista, no se repite en Inicio).
     */
    fun wishlistPick(
        items: List<WishlistItem>,
        excluding: Set<String> = emptySet(),
        today: LocalDate = LocalDate.now()
    ): WishlistItem? {
        val candidates = items.filter { it.perfumeId !in excluding }
        if (candidates.isEmpty()) return null
        val ordered = candidates.sortedWith(
            compareBy<WishlistItem>({ it.addedAt?.seconds ?: 0L }, { it.addedAt?.nanoseconds ?: 0 }, { it.perfumeId })
        )
        return ordered[DailyPerfumePicker.dayIndex(today) % ordered.size]
    }

    /**
     * Novedad para hoy entre los lanzamientos recientes con foto, del género de los perfiles (más unisex).
     * Rota en un orden fijo y mezclado que no depende de la popularidad: la nota cambia con las opiniones
     * de los usuarios y movería la novedad del día. Si la de hoy está en [excluding], la siguiente.
     */
    fun novelty(
        metadata: List<PerfumeMetadata>,
        genders: Set<String>?,
        excluding: Set<String>,
        today: LocalDate = LocalDate.now()
    ): PerfumeMetadata? {
        val currentYear = today.year
        val recent = metadata.filter { item ->
            val year = item.year ?: return@filter false
            if (year <= currentYear - NOVELTY_YEARS || year > currentYear) return@filter false
            if (isExcludedFormat(item.name) || item.imageURL.isNullOrEmpty()) return@filter false
            genders == null || item.gender in genders || item.gender == "unisex"
        }
        if (recent.isEmpty()) return null

        val ordered = recent.sortedWith(
            compareBy<PerfumeMetadata>({ stableHash(it.key) }, { it.key })
        )
        val start = DailyPerfumePicker.dayIndex(today) % ordered.size
        val rotated = ordered.drop(start) + ordered.take(start)
        return rotated.firstOrNull { it.key !in excluding && it.id !in excluding }
    }

    /** Géneros de los perfiles en el formato del catálogo; null sin perfiles (cualquier género) */
    fun genders(profiles: List<UnifiedProfile>): Set<String>? {
        if (profiles.isEmpty()) return null
        val normalized = profiles
            .flatMap { if (it.genderFilter.isEmpty()) listOf(it.genderPreference) else it.genderFilter }
            .map { gender ->
                when (gender.lowercase()) {
                    "masculine" -> "male"
                    "feminine" -> "female"
                    else -> gender.lowercase()
                }
            }
        return normalized.toSet() + "unisex"
    }

    /** Afinidad ya calculada y el perfil del que sale */
    data class KnownMatch(val percentage: Double, val profileName: String)

    /** Afinidad ya calculada en las recomendaciones de algún perfil (la mayor); null si no está */
    fun knownMatch(perfumeId: String, key: String, profiles: List<UnifiedProfile>): KnownMatch? {
        var best: KnownMatch? = null
        for (profile in profiles) {
            for (recommendation in profile.recommendedPerfumes.orEmpty()) {
                if (recommendation.perfumeId != perfumeId && recommendation.perfumeId != key) continue
                if (recommendation.matchPercentage > (best?.percentage ?: -1.0)) {
                    best = KnownMatch(recommendation.matchPercentage, profile.name)
                }
            }
        }
        return best
    }

    /** "Tempting Tonka Perfume Oil", "Body Mist", "Brume"… */
    fun isExcludedFormat(name: String): Boolean = words(name).any { it in EXCLUDED_FORMAT_WORDS }

    /** Palabras en minúsculas, sin tildes ni apóstrofes (PerfumeSearchMatcher.words en iOS) */
    internal fun words(text: String): Set<String> {
        val normalized = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("'", "")
        return normalized.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()
    }

    /** FNV-1a de 64 bits sobre UTF-8: el mismo número en cada arranque y que en iOS */
    internal fun stableHash(text: String): ULong =
        text.toByteArray(Charsets.UTF_8).fold(14_695_981_039_346_656_037uL) { hash, byte ->
            (hash xor byte.toUByte().toULong()) * 1_099_511_628_211uL
        }
}
