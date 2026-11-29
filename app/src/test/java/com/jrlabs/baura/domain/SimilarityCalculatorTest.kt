package com.jrlabs.baura.domain

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.model.Perfume
import org.junit.Test

/** Puntuación de perfumes similares, normalizada de 0 a 100 como UnifiedRecommendationEngine.swift */
class SimilarityCalculatorTest {

    private val calculator = SimilarityCalculator()

    private fun perfume(
        key: String,
        top: List<String> = listOf("bergamota", "pimienta"),
        heart: List<String> = listOf("lavanda", "geranio"),
        base: List<String> = listOf("ambroxan", "cedro"),
        family: String = "aromatic",
        subfamilies: List<String> = listOf("fresh", "spicy"),
        brand: String = "dior",
        perfumists: List<String>? = null
    ) = Perfume(
        id = key, key = key, name = key, brand = brand, family = family, subfamilies = subfamilies,
        topNotes = top, heartNotes = heart, baseNotes = base, presence = "notable", duration = "long",
        perfumists = perfumists
    )

    private val reference = perfume("sauvage")

    @Test
    fun `an identical perfume scores over the maximum of 120, not over a sum cut at 100`() {
        // 35+25+15+15+10+10+5 = 115 de 120 posibles: 95,8 %, no 100 %
        val twin = calculator.calculateSimilarity(reference, perfume("twin", brand = "other"))
        assertThat(twin.matchPercentage).isWithin(0.01).of(115.0 * 100 / 120)
        // Con el mismo perfumista llega a 120 puntos: 100 %
        val sameNose = calculator.calculateSimilarity(
            reference.copy(perfumists = listOf("François Demachy")),
            perfume("twin", perfumists = listOf("François Demachy"))
        )
        assertThat(sameNose.matchPercentage).isWithin(0.01).of(100.0)
    }

    @Test
    fun `a perfume with every reference note and many more is not identical`() {
        val superset = perfume(
            "superset",
            top = listOf("bergamota", "pimienta", "limon", "mandarina", "pomelo"),
            heart = listOf("lavanda", "geranio", "rosa", "jazmin", "iris"),
            base = listOf("ambroxan", "cedro", "vainilla", "almizcle", "pachuli")
        )
        val identical = calculator.calculateSimilarity(reference, perfume("twin")).matchPercentage
        assertThat(calculator.calculateSimilarity(reference, superset).matchPercentage).isLessThan(identical)
    }

    @Test
    fun `scores stay between 0 and 100 and the threshold is 33`() {
        val unrelated = perfume("x", top = listOf("coco"), heart = listOf("tuberosa"), base = listOf("benjui"),
            family = "gourmand", subfamilies = listOf("sweet"))
        val score = calculator.calculateSimilarity(reference, unrelated).matchPercentage
        assertThat(score).isAtLeast(0.0)
        assertThat(SimilarityCalculator.MINIMUM_MATCH_THRESHOLD).isEqualTo(33.0)
        assertThat(calculator.calculateSimilarities(reference, listOf(unrelated))).isEmpty()
    }

    @Test
    fun `the reference itself is excluded by id or key`() {
        val sameKeyOtherId = reference.copy(id = "other_id")
        val results = calculator.calculateSimilarities(reference, listOf(reference, sameKeyOtherId, perfume("twin")))
        assertThat(results.map { it.perfume.key }).containsExactly("twin")
    }

    @Test
    fun `same notes only when the whole pyramid matches`() {
        assertThat(calculator.calculateSimilarity(reference, perfume("clone", brand = "lattafa")).sameNotes).isTrue()
        // Mismas notas en otras capas: no es la misma pirámide
        val reordered = perfume("reordered", top = listOf("ambroxan", "cedro"), base = listOf("bergamota", "pimienta"))
        assertThat(calculator.calculateSimilarity(reference, reordered).sameNotes).isFalse()
        // Sin pirámide en la referencia, nunca
        val empty = perfume("empty", top = emptyList(), heart = emptyList(), base = emptyList())
        assertThat(calculator.hasSameNotes(empty, empty.copy(key = "other"))).isFalse()
        // Mayúsculas no importan
        assertThat(calculator.hasSameNotes(reference, perfume("upper", top = listOf("BERGAMOTA", "Pimienta")))).isTrue()
    }
}
