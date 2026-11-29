package com.jrlabs.baura.data.model

import com.google.common.truth.Truth.assertThat
import com.google.firebase.firestore.util.CustomClassMapper
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Test
import java.util.Locale

/** Port de PerfumeRatingTests (PerfBetaTests/DailyPerfumePickerTests.swift) y lectura de los campos publicados */
class PerfumeRatingTest {

    private val spanish = Locale("es", "ES")

    @Test
    fun `rating text shows the votes only when there are any`() {
        assertThat(PerfumeRating.text(9.5, 1, spanish)).isEqualTo("9,5 (1)")
        assertThat(PerfumeRating.text(10.0, null, spanish)).isEqualTo("10,0")
        assertThat(PerfumeRating.text(10.0, 0, spanish)).isEqualTo("10,0")
        assertThat(PerfumeRating.text(null, 3, spanish)).isNull()
        assertThat(PerfumeRating.text(8.25, 12, Locale.US)).isEqualTo("8.3 (12)")
    }

    @Test
    fun `current rating is the live rating, else popularity`() {
        assertThat(Perfume(popularity = 7.0, ratingAverage = 8.4).currentRating).isEqualTo(8.4)
        assertThat(Perfume(popularity = 7.0).currentRating).isEqualTo(7.0)
        assertThat(Perfume().currentRating).isNull()
        assertThat(PerfumeMetadata(popularity = 7.0, ratingAverage = 8.4).currentRating).isEqualTo(8.4)
    }

    @Test
    fun `vote counts add every value`() {
        val perfume = Perfume(durationVotes = mapOf("long" to 3, "moderate" to 1), presenceVotes = null)
        assertThat(perfume.durationVoteCount).isEqualTo(4)
        assertThat(perfume.presenceVoteCount).isEqualTo(0)
    }

    @Test
    fun `community fields go from the index to the full perfume and back`() {
        val metadata = PerfumeMetadata(
            id = "dior_sauvage", key = "dior_sauvage", popularity = 9.0, ratingAverage = 8.6, ratingCount = 12,
            durationVotes = mapOf("long" to 5), presenceVotes = mapOf("notable" to 2, "powerful" to 1)
        )
        val perfume = metadata.toPerfume()
        assertThat(perfume.ratingAverage).isEqualTo(8.6)
        assertThat(perfume.ratingCount).isEqualTo(12)
        assertThat(perfume.presenceVoteCount).isEqualTo(3)
        val back = PerfumeMetadata.fromPerfume(perfume)
        assertThat(back.ratingCount).isEqualTo(12)
        assertThat(back.durationVotes).containsExactly("long", 5)
    }

    @Test
    fun `community fields survive the disk cache`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }
        val serializer = ListSerializer(PerfumeMetadata.serializer())
        val original = listOf(PerfumeMetadata(id = "a", key = "a", ratingAverage = 8.6, ratingCount = 2, durationVotes = mapOf("long" to 2)))
        val restored = json.decodeFromString(serializer, json.encodeToString(serializer, original)).single()
        assertThat(restored.ratingAverage).isEqualTo(8.6)
        assertThat(restored.ratingCount).isEqualTo(2)
        assertThat(restored.durationVotes).containsExactly("long", 2)
    }

    /** Firestore entrega los números como Long: los mapas de votos tienen que llegar como Int */
    @Test
    fun `published fields are read from a Firestore document`() {
        val document = mapOf(
            "name" to "Sauvage", "key" to "dior_sauvage", "popularity" to 9.0,
            "ratingAverage" to 8.6, "ratingCount" to 12L,
            "durationVotes" to mapOf("long" to 5L, "very_long" to 1L),
            "presenceVotes" to mapOf("notable" to 2L)
        )
        val metadata = CustomClassMapper.convertToCustomClass(document, PerfumeMetadata::class.java, null)
        assertThat(metadata.ratingCount).isEqualTo(12)
        assertThat(metadata.durationVotes).containsExactly("long", 5, "very_long", 1)
        val perfume = CustomClassMapper.convertToCustomClass(document, Perfume::class.java, null)
        assertThat(perfume.durationVoteCount).isEqualTo(6)
        assertThat(perfume.ratingText).isNotNull()
    }
}
