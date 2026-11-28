package com.jrlabs.baura.data.remote

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.ui.screens.settings.AccountManagementViewModel
import com.jrlabs.baura.ui.screens.settings.ReauthMethod
import org.junit.Test

class AccountDeletionPolicyTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `login within five minutes is recent`() {
        assertThat(AccountDeletionPolicy.isRecentLogin(now - 4 * 60_000, now)).isTrue()
    }

    @Test
    fun `login five minutes ago or older needs reauthentication`() {
        assertThat(AccountDeletionPolicy.isRecentLogin(now - 5 * 60_000, now)).isFalse()
        assertThat(AccountDeletionPolicy.isRecentLogin(now - 60 * 60_000, now)).isFalse()
    }

    @Test
    fun `the firebase pseudo provider is ignored`() {
        assertThat(AccountDeletionPolicy.primaryProvider(listOf("firebase", "google.com"))).isEqualTo("google.com")
        assertThat(AccountDeletionPolicy.primaryProvider(listOf("firebase", "password"))).isEqualTo("password")
        assertThat(AccountDeletionPolicy.primaryProvider(listOf("firebase"))).isNull()
    }

    @Test
    fun `google users reauthenticate with Google, everyone else with the password`() {
        assertThat(AccountManagementViewModel.reauthMethodFor("google.com")).isEqualTo(ReauthMethod.GOOGLE)
        assertThat(AccountManagementViewModel.reauthMethodFor("password")).isEqualTo(ReauthMethod.PASSWORD)
        assertThat(AccountManagementViewModel.reauthMethodFor(null)).isEqualTo(ReauthMethod.PASSWORD)
    }

    @Test
    fun `collections are deleted in batches below the Firestore limit of 500`() {
        val batches = AccountDeletionPolicy.batches((1..901).toList())
        assertThat(batches.map { it.size }).containsExactly(400, 400, 101).inOrder()
    }

    @Test
    fun `user subcollections match iOS`() {
        assertThat(AccountDeletionPolicy.USER_SUBCOLLECTIONS)
            .containsExactly("tried_perfumes", "wishlist", "profiles")
    }
}
