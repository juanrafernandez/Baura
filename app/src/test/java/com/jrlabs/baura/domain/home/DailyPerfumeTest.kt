package com.jrlabs.baura.domain.home

import com.google.common.truth.Truth.assertThat
import com.google.firebase.Timestamp
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.WishlistItem
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Port de PerfBetaTests/DailyPerfumePickerTests.swift (picker, store y segunda fila) */
class DailyPerfumePickerTest {

    private fun day(month: Int, day: Int) = LocalDate.of(2026, month, day)
    private val start = day(11, 8)

    private fun profile(
        name: String,
        order: Int,
        perfumes: List<Pair<String, Double>>,
        dismissed: List<String>? = null
    ) = UnifiedProfile(
        id = name,
        name = name,
        primaryFamily = "woody",
        recommendedPerfumes = perfumes.map { RecommendedPerfume(perfumeId = it.first, matchPercentage = it.second) },
        dismissedPerfumeIds = dismissed,
        order = order
    )

    @Test
    fun `no profiles returns null`() {
        assertThat(DailyPerfumePicker.pick(emptyList(), start)).isNull()
    }

    @Test
    fun `profiles without recommendations return null`() {
        assertThat(DailyPerfumePicker.pick(listOf(profile("A", 0, emptyList())), start)).isNull()
    }

    @Test
    fun `the same day gives the same perfume`() {
        val profiles = listOf(profile("A", 0, listOf("a1" to 90.0, "a2" to 80.0, "a3" to 70.0)))
        assertThat(DailyPerfumePicker.pick(profiles, start)).isEqualTo(DailyPerfumePicker.pick(profiles, start))
    }

    @Test
    fun `a single profile walks every recommendation by affinity and wraps`() {
        // Orden guardado distinto del orden por afinidad
        val profiles = listOf(profile("A", 0, listOf("a2" to 80.0, "a1" to 90.0, "a3" to 70.0)))
        val ids = (0L until 4L).map { DailyPerfumePicker.pick(profiles, start.plusDays(it))!!.recommendation.perfumeId }

        assertThat(ids.take(3).toSet()).containsExactly("a1", "a2", "a3")
        assertThat(ids[3]).isEqualTo(ids[0])
        val order = listOf("a1", "a2", "a3")
        assertThat(ids[1]).isEqualTo(order[(order.indexOf(ids[0]) + 1) % 3])
    }

    @Test
    fun `profiles alternate each day`() {
        val profiles = listOf(profile("B", 1, listOf("b1" to 90.0)), profile("A", 0, listOf("a1" to 90.0)))
        val names = (0L until 4L).map { DailyPerfumePicker.pick(profiles, start.plusDays(it))!!.profile.name }
        assertThat(names[0]).isNotEqualTo(names[1])
        assertThat(names[2]).isEqualTo(names[0])
        assertThat(names[3]).isEqualTo(names[1])
    }

    @Test
    fun `dismissed and unavailable are skipped`() {
        val profiles = listOf(profile("A", 0, listOf("a1" to 90.0, "a2" to 80.0, "a3" to 70.0), dismissed = listOf("a1")))
        val ids = (0L until 6L).map {
            DailyPerfumePicker.pick(profiles, start.plusDays(it)) { r -> r.perfumeId != "a3" }!!.recommendation.perfumeId
        }.toSet()
        assertThat(ids).containsExactly("a2")
    }

    @Test
    fun `a profile without candidates is skipped`() {
        val profiles = listOf(profile("A", 0, listOf("a1" to 90.0)), profile("B", 1, listOf("b1" to 90.0)))
        val names = (0L until 4L).map {
            DailyPerfumePicker.pick(profiles, start.plusDays(it)) { r -> r.perfumeId != "a1" }!!.profile.name
        }.toSet()
        assertThat(names).containsExactly("B")
    }

    @Test
    fun `day index counts from 2024-01-01 and is never negative`() {
        assertThat(DailyPerfumePicker.dayIndex(LocalDate.of(2024, 1, 1))).isEqualTo(0)
        assertThat(DailyPerfumePicker.dayIndex(LocalDate.of(2024, 1, 31))).isEqualTo(30)
        assertThat(DailyPerfumePicker.dayIndex(LocalDate.of(2023, 6, 1))).isEqualTo(0)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DailyPerfumeStoreTest {

    private val store = DailyPerfumeStore(
        RuntimeEnvironment.getApplication().getSharedPreferences("DailyPerfumeStoreTest", 0).also { it.edit().clear().commit() }
    )

    private fun day(d: Int) = LocalDate.of(2026, 11, d)

    @Test
    fun `exhausted after the daily reactions`() {
        repeat(DailyPerfumeStore.PER_DAY - 1) { store.addReaction("u1", day(8)) }
        assertThat(store.isExhausted("u1", day(8))).isFalse()
        store.addReaction("u1", day(8))
        assertThat(store.isExhausted("u1", day(8))).isTrue()
    }

    @Test
    fun `resets the next day and undo never goes negative`() {
        store.addReaction("u1", day(8))
        assertThat(store.reactions("u1", day(9))).isEqualTo(0)
        store.removeReaction("u1", day(9))
        assertThat(store.reactions("u1", day(9))).isEqualTo(0)
    }

    @Test
    fun `the pinned pick lasts only that day`() {
        val pick = DailyPerfumeStore.PinnedPick(profileId = "p1", perfumeId = "dior_sauvage")
        store.pin(pick, "u1", day(8))
        assertThat(store.pinnedPick("u1", day(8))).isEqualTo(pick)
        assertThat(store.pinnedPick("u1", day(9))).isNull()
        assertThat(store.pinnedPick("u2", day(8))).isNull()
    }

    @Test
    fun `separated by user and cleared on sign out`() {
        store.pin(DailyPerfumeStore.PinnedPick("p1", "x"), "u1", day(8))
        store.addReaction("u1", day(8))
        assertThat(store.reactions("u2", day(8))).isEqualTo(0)
        store.hasConfirmedDismiss = true
        store.clearAll()
        assertThat(store.reactions("u1", day(8))).isEqualTo(0)
        assertThat(store.pinnedPick("u1", day(8))).isNull()
        // El aviso de "No es para mí" no se repite tras cerrar sesión, como @AppStorage en iOS
        assertThat(store.hasConfirmedDismiss).isTrue()
    }
}

class HomeHighlightsTest {

    private fun day(d: Int) = LocalDate.of(2026, 11, d)

    private fun perfume(
        key: String,
        year: Int?,
        gender: String = "unisex",
        popularity: Double = 5.0,
        imageURL: String? = "https://example.com/p.jpg"
    ) = PerfumeMetadata(id = key, name = key, brand = "b", key = key, gender = gender, family = "woody",
        popularity = popularity, year = year, imageURL = imageURL)

    private fun wish(id: String, addedSeconds: Long) = WishlistItem(perfumeId = id, addedAt = Timestamp(addedSeconds, 0))

    @Test
    fun `wishlist rotates daily in the order added`() {
        val items = listOf(wish("b", 2), wish("a", 1))
        val today = HomeHighlights.wishlistPick(items, today = day(8))?.perfumeId
        val tomorrow = HomeHighlights.wishlistPick(items, today = day(9))?.perfumeId
        assertThat(today).isNotEqualTo(tomorrow)
        assertThat(setOf(today, tomorrow)).containsExactly("a", "b")
        assertThat(HomeHighlights.wishlistPick(emptyList(), today = day(8))).isNull()
    }

    @Test
    fun `novelty only recent years and profile genders`() {
        val catalog = listOf(
            perfume("old", 2020),
            perfume("no_year", null),
            perfume("future", 2027),
            perfume("female_2026", 2026, gender = "female"),
            perfume("male_2025", 2025, gender = "male")
        )
        assertThat(HomeHighlights.novelty(catalog, setOf("male", "unisex"), emptySet(), day(8))?.key).isEqualTo("male_2025")
        assertThat(HomeHighlights.novelty(catalog, null, emptySet(), day(8))?.key).isAnyOf("female_2026", "male_2025")
    }

    @Test
    fun `novelty excludes oils and mists`() {
        val catalog = listOf(
            perfume("Tempting Tonka Perfume Oil", 2026),
            perfume("Rose Body Mist", 2026),
            perfume("Brume de Parfum", 2026),
            perfume("Iris Silver Mist", 2026),
            perfume("Tempting Tonka", 2026)
        )
        assertThat(HomeHighlights.novelty(catalog, null, emptySet(), day(8))?.key).isEqualTo("Tempting Tonka")
        assertThat(HomeHighlights.isExcludedFormat("Tempting Tonka Perfume Oil")).isTrue()
        assertThat(HomeHighlights.isExcludedFormat("Oud Mystique")).isFalse()
    }

    @Test
    fun `novelty needs a photo and ignores popularity`() {
        val catalog = listOf(perfume("sin_foto", 2026, imageURL = null), perfume("con_foto", 2026, popularity = 0.0))
        assertThat(HomeHighlights.novelty(catalog, null, emptySet(), day(8))?.key).isEqualTo("con_foto")

        // Cambiar la nota no cambia la novedad del día
        val many = (0 until 20).map { perfume("p$it", 2026, popularity = (it % 10).toDouble()) }
        val rated = many.map { perfume(it.key, 2026, popularity = 10 - (it.popularity ?: 0.0)) }
        assertThat(HomeHighlights.novelty(many, null, emptySet(), day(8))?.key)
            .isEqualTo(HomeHighlights.novelty(rated, null, emptySet(), day(8))?.key)
    }

    @Test
    fun `the wishlist card does not repeat the daily perfume`() {
        val items = listOf(wish("diario", 1), wish("otro", 2))
        for (d in 1..6) {
            assertThat(HomeHighlights.wishlistPick(items, setOf("diario"), day(d))?.perfumeId).isEqualTo("otro")
        }
        // Si solo está el del día, no hay tarjeta de la lista
        assertThat(HomeHighlights.wishlistPick(listOf(items[0]), setOf("diario"), day(8))).isNull()
    }

    @Test
    fun `novelty skips excluded and keeps the rest stable`() {
        val catalog = listOf(perfume("x", 2026), perfume("y", 2026))
        val today = HomeHighlights.novelty(catalog, null, emptySet(), day(8))!!
        val other = catalog.first { it.key != today.key }
        assertThat(HomeHighlights.novelty(catalog, null, setOf(today.key), day(8))?.key).isEqualTo(other.key)
        assertThat(HomeHighlights.novelty(catalog, null, setOf("x", "y"), day(8))).isNull()
    }

    @Test
    fun `genders from profiles and known match`() {
        val profile = UnifiedProfile(
            id = "p", name = "p", primaryFamily = "woody",
            recommendedPerfumes = listOf(RecommendedPerfume(perfumeId = "k1", matchPercentage = 72.0)),
            genderFilter = listOf("masculine")
        )
        assertThat(HomeHighlights.genders(listOf(profile))).containsExactly("male", "unisex")
        assertThat(HomeHighlights.genders(emptyList())).isNull()
        assertThat(HomeHighlights.knownMatch("id1", "k1", listOf(profile))).isEqualTo(HomeHighlights.KnownMatch(72.0, "p"))
        assertThat(HomeHighlights.knownMatch("other", "other", listOf(profile))).isNull()
    }

    @Test
    fun `the stable hash is FNV-1a 64 like iOS`() {
        // Valores de referencia de FNV-1a de 64 bits
        assertThat(HomeHighlights.stableHash("")).isEqualTo(14_695_981_039_346_656_037uL)
        assertThat(HomeHighlights.stableHash("a")).isEqualTo(0xaf63dc4c8601ec8cuL)
    }

    @Test
    fun `words ignore accents, apostrophes and punctuation`() {
        assertThat(HomeHighlights.words("L'Homme Brûlé — Eau")).containsExactly("lhomme", "brule", "eau")
    }
}
