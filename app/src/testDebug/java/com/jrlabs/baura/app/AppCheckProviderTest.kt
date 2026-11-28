package com.jrlabs.baura.app

import com.google.common.truth.Truth.assertThat
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import org.junit.Test

class AppCheckProviderTest {

    @Test
    fun `debug builds use the App Check debug provider`() {
        assertThat(AppCheckProvider.NAME).isEqualTo("debug")
        assertThat(AppCheckProvider.factory()).isInstanceOf(DebugAppCheckProviderFactory::class.java)
    }

    @Test
    fun `Play Integrity is not bundled in debug builds`() {
        val playIntegrity = runCatching {
            Class.forName("com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory")
        }
        assertThat(playIntegrity.isSuccess).isFalse()
    }
}
