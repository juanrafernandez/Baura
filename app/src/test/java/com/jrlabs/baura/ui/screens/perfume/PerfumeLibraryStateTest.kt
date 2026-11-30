package com.jrlabs.baura.ui.screens.perfume

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.WishlistItem
import org.junit.Test

class PerfumeLibraryStateTest {

    private val perfume = Perfume(id = "doc_id", key = "dior_sauvage", name = "Sauvage")

    @Test
    fun `tried is found by key, and by id for old records`() {
        assertThat(PerfumeLibraryState.of(perfume, listOf(TriedPerfume(perfumeId = "dior_sauvage")), emptyList()).isTried).isTrue()
        assertThat(PerfumeLibraryState.of(perfume, listOf(TriedPerfume(perfumeId = "doc_id")), emptyList()).isTried).isTrue()
        assertThat(PerfumeLibraryState.of(perfume, listOf(TriedPerfume(perfumeId = "other")), emptyList()).isTried).isFalse()
    }

    @Test
    fun `the wishlist keeps every matching id so marking as tried removes all of them`() {
        val wishlist = listOf(WishlistItem(perfumeId = "doc_id"), WishlistItem(perfumeId = "dior_sauvage"), WishlistItem(perfumeId = "x"))
        val state = PerfumeLibraryState.of(perfume, emptyList(), wishlist)
        assertThat(state.isInWishlist).isTrue()
        assertThat(state.wishlistIds).containsExactly("doc_id", "dior_sauvage")
    }

    @Test
    fun `empty lists mean neither tried nor wished, once loaded`() {
        val state = PerfumeLibraryState.of(perfume, emptyList(), emptyList())
        assertThat(state.isTried).isFalse()
        assertThat(state.isInWishlist).isFalse()
        assertThat(state.isLoaded).isTrue()
        assertThat(PerfumeLibraryState().isLoaded).isFalse()
    }
}
