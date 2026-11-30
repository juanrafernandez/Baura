package com.jrlabs.baura.ui.screens.library.similarity

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.SimilarityHelper
import com.jrlabs.baura.ui.screens.library.EnrichedTriedPerfume
import org.junit.Test

class SimilaritySuggestionsTest {

    private fun tried(key: String, brand: String, family: String) = EnrichedTriedPerfume(
        perfumeId = key, perfumeName = key, perfumeBrand = brand, perfumeImageURL = null,
        family = family, perfumeGender = "male", personalRating = 0.0, globalRating = null
    )

    private val added = PerfumeMetadata(id = "spectrum", key = "spectrum", brand = "maison_alhambra", family = "citrus", gender = "female")

    @Test
    fun `same brand matches the brand key against the brand name`() {
        val suggestions = generateSuggestions(
            added,
            listOf(tried("yeah", "Maison Alhambra", "woody"), tried("aventus", "Creed", "woody")),
            sameFamilyLabel = "Misma familia",
            sameBrandLabel = "Misma marca"
        )
        // Antes "maison_alhambra" no se encontraba en "maison alhambra" y no se sugería
        assertThat(suggestions.map { it.perfume.perfumeId }).containsExactly("yeah")
        assertThat(suggestions.single().reason).isEqualTo("Misma marca")
    }

    @Test
    fun `same family comes first and uses the translated label`() {
        val suggestions = generateSuggestions(
            added,
            listOf(tried("x", "Other", "citrus"), tried("y", "Maison Alhambra", "woody")),
            sameFamilyLabel = "Same family",
            sameBrandLabel = "Same brand"
        )
        assertThat(suggestions.map { it.perfume.perfumeId }).containsExactly("x", "y").inOrder()
        assertThat(suggestions.first().reason).isEqualTo("Same family")
    }

    @Test
    fun `percent descriptions come from string resources`() {
        assertThat(SimilarityHelper.getDescriptionRes(10)).isEqualTo(R.string.sim_desc_slight)
        assertThat(SimilarityHelper.getDescriptionRes(40)).isEqualTo(R.string.sim_desc_some)
        assertThat(SimilarityHelper.getDescriptionRes(75)).isEqualTo(R.string.sim_desc_quite)
        assertThat(SimilarityHelper.getDescriptionRes(90)).isEqualTo(R.string.sim_desc_very)
        assertThat(SimilarityHelper.getDescriptionRes(100)).isEqualTo(R.string.sim_desc_identical)
    }
}
