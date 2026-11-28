package com.jrlabs.baura.config

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * La app no debe llevar secretos de servidor (P0.2): las imágenes vienen del bucket público
 * perfbeta-images y las sube el harness con el Admin SDK. Cloudinary se eliminó como en iOS.
 */
class NoServerSecretsTest {

    private fun isOnClasspath(name: String) = runCatching { Class.forName(name) }.isSuccess

    @Test
    fun `the Cloudinary SDK is not bundled`() {
        assertThat(isOnClasspath("com.cloudinary.android.MediaManager")).isFalse()
    }

    @Test
    fun `there is no Secrets object in the app`() {
        assertThat(isOnClasspath("com.jrlabs.baura.config.Secrets")).isFalse()
        assertThat(isOnClasspath("com.jrlabs.baura.data.remote.CloudinaryService")).isFalse()
    }
}
