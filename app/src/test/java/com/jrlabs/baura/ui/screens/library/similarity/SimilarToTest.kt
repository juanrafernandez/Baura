package com.jrlabs.baura.ui.screens.library.similarity

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.model.SimilarityOpinion
import org.junit.Test

class SimilarToTest {

    @Test
    fun `the other perfume of a vote is on either side`() {
        val opinion = SimilarityOpinion(perfumeAdded = "dior_sauvage", similarTo = "creed_aventus", similarityPercent = 70)
        assertThat(SimilarToViewModel.otherKey(opinion, "dior_sauvage")).isEqualTo("creed_aventus")
        assertThat(SimilarToViewModel.otherKey(opinion, "creed_aventus")).isEqualTo("dior_sauvage")
    }

    @Test
    fun `the selector search matches every word in any order, without accents`() {
        assertThat(matchesWords("chanel bleu", "Bleu de Chanel Chanel")).isTrue()
        assertThat(matchesWords("CHLOE", "Chloé Chloé")).isTrue()
        assertThat(matchesWords("lhomme nuit", "La Nuit de L'Homme Yves Saint Laurent")).isTrue()
        assertThat(matchesWords("chanel noir", "Bleu de Chanel Chanel")).isFalse()
        // Antes era una subcadena de la frase entera: "bleu chanel" no encontraba "Bleu de Chanel"
        assertThat(matchesWords("bleu chanel", "Bleu de Chanel Chanel")).isTrue()
    }
}
