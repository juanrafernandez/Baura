package com.jrlabs.baura.domain.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryExclusivityTest {

    @Test
    fun `removes the wishlist entry by id and by key`() {
        assertThat(LibraryExclusivity.wishlistEntriesToRemove("yGqcAQ8C8aCvFcRXkxjW", "dior_sauvage_elixir"))
            .containsExactly("yGqcAQ8C8aCvFcRXkxjW", "dior_sauvage_elixir")
    }

    @Test
    fun `id and key equal give a single entry`() {
        assertThat(LibraryExclusivity.wishlistEntriesToRemove("dior_sauvage_elixir", "dior_sauvage_elixir"))
            .containsExactly("dior_sauvage_elixir")
    }

    @Test
    fun `blank values are ignored`() {
        assertThat(LibraryExclusivity.wishlistEntriesToRemove("", "dior_sauvage_elixir"))
            .containsExactly("dior_sauvage_elixir")
        assertThat(LibraryExclusivity.wishlistEntriesToRemove("", "")).isEmpty()
    }
}
