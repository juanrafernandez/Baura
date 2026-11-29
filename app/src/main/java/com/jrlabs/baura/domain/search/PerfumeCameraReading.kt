package com.jrlabs.baura.domain.search

import com.jrlabs.baura.data.model.PerfumeMetadata

/**
 * Lectura de la cámara a lo largo del tiempo. Port de PerfumeCameraReading.swift.
 *
 * El escáner solo entrega el texto que se ve en cada momento, y el nombre de un frasco o una caja suele
 * leerse por partes al moverla (la marca arriba, el nombre en el frente, la concentración en un lateral).
 * Aquí se junta todo lo leído en los últimos segundos y solo se decide tras leer un rato y con el mismo
 * perfume sostenido. Los tiempos van en milisegundos.
 */
class PerfumeCameraReading {

    sealed interface Outcome {
        /** Aún no hay nada claro */
        data object Reading : Outcome
        /** Un perfume encaja sin ambigüedad, pendiente de sostenerse */
        data class Candidate(val metadata: PerfumeMetadata) : Outcome
        /** Varios encajan igual: el usuario elige */
        data class Options(val matches: List<PerfumeMetadata>) : Outcome
        /** Leído el tiempo suficiente y sin cambiar: se abre su ficha */
        data class Confirmed(val metadata: PerfumeMetadata) : Outcome
    }

    private class Line(val text: String, var lastSeen: Long)

    /** Líneas leídas (sin repetir), en el orden en que aparecieron, con la última vez que se vieron */
    private val lines = mutableListOf<Line>()
    /** Cuándo empezó a leerse texto (se reinicia si todo se olvida) */
    private var startedAt: Long? = null
    private var candidateKey: String? = null
    private var candidateSince: Long? = null

    /** Líneas que el escáner ve en este momento */
    fun add(visibleLines: List<String>, now: Long) {
        forgetOldLines(now)
        for (line in visibleLines) {
            val text = line.trim()
            if (text.isEmpty()) continue
            val existing = lines.firstOrNull { it.text == text }
            if (existing != null) existing.lastSeen = now else lines += Line(text, now)
        }
        if (lines.isNotEmpty() && startedAt == null) startedAt = now
    }

    /** Todo lo leído que aún se recuerda */
    fun text(now: Long): String =
        lines.filter { now - it.lastSeen <= LINE_MEMORY_MS }.joinToString("\n") { it.text }

    /** Decide con todo lo leído en los últimos segundos */
    fun evaluate(matcher: PerfumeSearchMatcher, now: Long): Outcome {
        forgetOldLines(now)
        val started = startedAt ?: run {
            resetCandidate()
            return Outcome.Reading
        }
        val text = text(now)
        val hasReadEnough = now - started >= MINIMUM_READING_TIME_MS

        val best = matcher.confidentMatch(text)
        if (best == null) {
            resetCandidate()
            val matches = matcher.match(text, limit = 4)
            return if (hasReadEnough && matches.size > 1) Outcome.Options(matches) else Outcome.Reading
        }

        if (best.key != candidateKey) {
            candidateKey = best.key
            candidateSince = now
        }
        val stableTime = when {
            matcher.isBrandOnlyName(best) -> STABLE_TIME_FOR_BRAND_ONLY_NAME_MS
            matcher.hasLongerVariants(best) -> STABLE_TIME_WITH_LONGER_VARIANTS_MS
            else -> STABLE_TIME_MS
        }
        val since = candidateSince
        if (hasReadEnough && since != null && now - since >= stableTime) return Outcome.Confirmed(best)
        return Outcome.Candidate(best)
    }

    private fun forgetOldLines(now: Long) {
        lines.removeAll { now - it.lastSeen > LINE_MEMORY_MS }
        if (lines.isEmpty()) startedAt = null
    }

    private fun resetCandidate() {
        candidateKey = null
        candidateSince = null
    }

    companion object {
        /** Tiempo mínimo leyendo antes de decidir: lo primero que se lee suele ser solo parte del texto */
        const val MINIMUM_READING_TIME_MS = 1_000L
        /** Tiempo que el mismo perfume debe seguir siendo el mejor (al empezar puede leerse "Sauvage" antes que "Sauvage Elixir") */
        const val STABLE_TIME_MS = 600L
        /** Con variantes más largas ("Legend" y "Legend Blue") se espera por si se lee la palabra que las distingue */
        const val STABLE_TIME_WITH_LONGER_VARIANTS_MS = 2_000L
        /** Si el nombre es solo la marca ("Prada") se espera por si el resto ("L'Homme") está en otra cara */
        const val STABLE_TIME_FOR_BRAND_ONLY_NAME_MS = 4_000L
        /** Cuánto se recuerda una línea que ha salido del encuadre */
        const val LINE_MEMORY_MS = 5_000L
    }
}
