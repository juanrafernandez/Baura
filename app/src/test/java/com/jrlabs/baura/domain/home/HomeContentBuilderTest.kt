package com.jrlabs.baura.domain.home

import com.google.common.truth.Truth.assertThat
import com.google.firebase.Timestamp
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.WishlistItem
import org.junit.Test
import java.time.LocalDate

class HomeContentBuilderTest {

    private val today = LocalDate.of(2026, 11, 29)

    private val catalog = listOf("a1", "a2", "a3", "w1", "n1").map {
        PerfumeMetadata(id = it, key = it, name = it, gender = "unisex", year = 2026, imageURL = "https://x/$it.jpg")
    }
    private val byId = catalog.associateBy { it.id }
    private val lookup = { id: String -> byId[id] }

    private fun profile(dismissed: List<String>? = null) = UnifiedProfile(
        id = "p1", name = "Diario", genderPreference = "unisex", dismissedPerfumeIds = dismissed,
        recommendedPerfumes = listOf("a1" to 90.0, "a2" to 80.0, "a3" to 70.0)
            .map { RecommendedPerfume(perfumeId = it.first, matchPercentage = it.second) }
    )

    private fun build(
        profiles: List<UnifiedProfile> = listOf(profile()),
        tried: List<String> = emptyList(),
        wishlist: List<String> = emptyList(),
        pinned: DailyPerfumeStore.PinnedPick? = null
    ) = HomeContentBuilder.build(
        personalProfiles = profiles,
        tried = tried.map { TriedPerfume(id = it, perfumeId = it) },
        wishlist = wishlist.mapIndexed { i, id -> WishlistItem(perfumeId = id, addedAt = Timestamp(i.toLong(), 0)) },
        catalog = catalog,
        lookup = lookup,
        pinned = pinned,
        today = today
    )

    @Test
    fun `the pinned perfume stays for the day while it is still valid`() {
        val pinned = DailyPerfumeStore.PinnedPick("p1", "a3")
        assertThat(build(pinned = pinned).dailyPerfume?.key).isEqualTo("a3")
    }

    @Test
    fun `a pinned perfume that was dismissed or tried gives way to the rotation`() {
        val pinned = DailyPerfumeStore.PinnedPick("p1", "a3")
        assertThat(build(profiles = listOf(profile(dismissed = listOf("a3"))), pinned = pinned).dailyPerfume?.key)
            .isNotEqualTo("a3")
        assertThat(build(tried = listOf("a3"), pinned = pinned).dailyPerfume?.key).isNotEqualTo("a3")
    }

    @Test
    fun `tried perfumes are never the daily perfume`() {
        val content = build(tried = listOf("a1", "a2"))
        assertThat(content.dailyPerfume?.key).isEqualTo("a3")
        assertThat(build(tried = listOf("a1", "a2", "a3")).dailyPick).isNull()
    }

    @Test
    fun `the second row does not repeat the daily perfume, tried or wishlist perfumes`() {
        val daily = build().dailyPerfume!!.key
        val content = build(wishlist = listOf(daily, "w1"), pinned = DailyPerfumeStore.PinnedPick("p1", daily))
        assertThat(content.isDailyInWishlist).isTrue()
        assertThat(content.wishlistHighlight?.key).isEqualTo("w1")
        // La novedad no es el del día ni uno de la lista ni uno probado
        assertThat(content.noveltyHighlight?.key).isNotIn(listOf(daily, "w1"))
        assertThat(build(tried = listOf("n1", "a1", "a2", "a3")).noveltyHighlight?.key).isEqualTo("w1")
    }

    @Test
    fun `the match is shown only when a profile already computed it`() {
        val content = build(wishlist = listOf("w1"))
        assertThat(content.wishlistMatch).isNull()
        val withA2 = build(wishlist = listOf("a2"), pinned = DailyPerfumeStore.PinnedPick("p1", "a1"))
        assertThat(withA2.wishlistMatch).isEqualTo(HomeHighlights.KnownMatch(80.0, "Diario"))
    }

    @Test
    fun `without profiles there is no daily perfume but there is a novelty`() {
        val content = build(profiles = emptyList())
        assertThat(content.dailyPick).isNull()
        assertThat(content.noveltyHighlight).isNotNull()
    }
}
